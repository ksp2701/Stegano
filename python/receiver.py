"""
Receiver pipeline CLI — upgraded with HKDF + structured payload framing.

Subcommand
----------
  decode  --sk <sk_file> --stego <stego_image>  [--dct]

Pipeline:
  1. Steganographic extract  →  raw frame bytes
  2. payload_frame.unpack    →  C_kem, ciphertext, IV, tag
  3. Kyber512 decapsulate    →  raw shared secret K_raw
  4. HKDF-SHA256             →  K_AES = HKDF(K_raw)
  5. AES-256-GCM decrypt     →  payload P  (verifies tag)
  6. SHA-256 verify          →  message M  (verifies H)
"""
import sys
import argparse

if hasattr(sys.stdout, 'reconfigure'):
    sys.stdout.reconfigure(encoding='utf-8')


def cmd_decode(args):
    from kem import decapsulate, load_secret_key
    from kdf import derive_aes_key
    from crypto_ops import decrypt, verify_and_extract, GCM_IV_SIZE, GCM_TAG_SIZE
    from payload_frame import unpack, frame_info

    use_dct = getattr(args, 'dct', False)
    if use_dct:
        from steganography_dct import extract_dct as extract_fn
    else:
        from steganography import extract as extract_fn

    # Step 1 — Extract frame from stego image
    mode = 'DCT/QIM' if use_dct else 'Adaptive Spatial LSB'
    print(f'INFO:Extracting frame via {mode}...')
    raw_frame = extract_fn(args.stego)
    print(f'INFO:Extracted frame: {len(raw_frame)} bytes')

    # Step 2 — Parse structured frame
    print('INFO:Parsing structured binary frame...')
    try:
        c_kem, ciphertext, iv, tag = unpack(raw_frame)
        info = frame_info(raw_frame)
        print(f'INFO:Frame: magic={info["magic"]}  version={info["version"]}  '
              f'kem={info["kem_len"]}B  cipher={info["cipher_len"]}B')
    except ValueError as e:
        raise ValueError(f'Frame parse error: {e}')

    print(f'INFO:C_kem={len(c_kem)}B  C={len(ciphertext)}B  IV={len(iv)}B  T={len(tag)}B')

    # Step 3 — Kyber512 decapsulate
    print('INFO:Loading secret key...')
    sk = load_secret_key(args.sk)
    print('INFO:Performing Kyber512 decapsulation...')
    try:
        raw_secret = decapsulate(sk, c_kem)
    except Exception as exc:
        raise ValueError(f'Kyber512 decapsulation FAILED: {exc}')
    print(f'INFO:Raw shared secret recovered ({len(raw_secret)} bytes)')

    # Step 4 — HKDF key derivation (must mirror sender)
    print('INFO:Deriving AES key via HKDF-SHA256...')
    k_aes = derive_aes_key(raw_secret)
    print(f'INFO:K_AES derived ({len(k_aes)} bytes)')

    # Step 5 — AES-256-GCM decrypt + tag verify
    print('INFO:Decrypting with AES-256-GCM and verifying authentication tag...')
    payload = decrypt(k_aes, ciphertext, iv, tag)
    print('INFO:AES-GCM tag verified [OK]')

    # Step 6 — SHA-256 integrity verify
    print("INFO:Verifying SHA-256 integrity  H' == H...")
    message_bytes = verify_and_extract(payload)
    print("INFO:SHA-256 integrity confirmed [OK]  H' == H")

    message = message_bytes.decode('utf-8')
    print(f'INFO:Recovered message length: {len(message_bytes)} bytes')
    print(f'MESSAGE:{message}')
    print('STATUS:success')


def main():
    parser = argparse.ArgumentParser(description='PQ-Steg Receiver (HKDF + payload_frame)')
    sub = parser.add_subparsers(dest='command')

    dec = sub.add_parser('decode')
    dec.add_argument('--sk',    required=True)
    dec.add_argument('--stego', required=True)
    dec.add_argument('--dct',   action='store_true',
                     help='Use DCT/QIM extraction (must match encode --dct)')

    args = parser.parse_args()
    try:
        if args.command == 'decode': cmd_decode(args)
        else: parser.print_help(); sys.exit(1)
    except Exception as exc:
        print(f'ERROR:{exc}')
        sys.exit(1)


if __name__ == '__main__':
    main()
