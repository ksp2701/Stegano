"""
Sender pipeline CLI — upgraded with HKDF + structured payload framing.

Subcommands
-----------
  keygen  --output-dir <dir>
  encode  --pk <pk_file> --cover <image> --output <stego_image> --message <text>
           [--dct]  use DCT/QIM transform-domain embedding instead of spatial LSB

Pipeline (encode):
  1. Kyber512 encapsulate  →  raw shared secret K_raw, C_kem
  2. HKDF-SHA256           →  K_AES = HKDF(K_raw)
  3. SHA-256 bind          →  payload P = M || H
  4. AES-256-GCM encrypt   →  C, IV, T
  5. payload_frame.pack    →  structured binary frame B
  6. Steganographic embed  →  stego image (spatial LSB or DCT/QIM)
"""
import sys
import os
import argparse

if hasattr(sys.stdout, 'reconfigure'):
    sys.stdout.reconfigure(encoding='utf-8')


def cmd_keygen(args):
    from kem import keygen, save_public_key, save_secret_key

    os.makedirs(args.output_dir, exist_ok=True)
    pk_path = os.path.join(args.output_dir, 'public.key')
    sk_path = os.path.join(args.output_dir, 'secret.key')

    print('INFO:Generating CRYSTALS-Kyber512 key pair...')
    pk, sk = keygen()
    save_public_key(pk, pk_path)
    save_secret_key(sk, sk_path)
    print(f'INFO:Public key written -> {os.path.abspath(pk_path)}')
    print(f'INFO:Secret key written -> {os.path.abspath(sk_path)}')
    print(f'DATA:pk_path={os.path.abspath(pk_path)}')
    print(f'DATA:sk_path={os.path.abspath(sk_path)}')
    print('STATUS:success')


def cmd_encode(args):
    from kem import encapsulate, load_public_key
    from kdf import derive_aes_key
    from crypto_ops import bind_integrity, encrypt, GCM_IV_SIZE, GCM_TAG_SIZE
    from payload_frame import pack, frame_info
    use_dct = getattr(args, 'dct', False)
    if use_dct:
        from steganography_dct import embed_dct as embed_fn
    else:
        from steganography import embed as embed_fn

    # Step 1 — Kyber512 encapsulate
    print('INFO:Loading public key...')
    pk = load_public_key(args.pk)
    print(f'INFO:Public key loaded ({len(pk)} bytes)')

    print('INFO:Performing Kyber512 encapsulation...')
    raw_secret, c_kem = encapsulate(pk)
    print(f'INFO:Raw shared secret ({len(raw_secret)} bytes)')
    print(f'INFO:KEM ciphertext C_kem ({len(c_kem)} bytes)')

    # Step 2 — HKDF key derivation
    print('INFO:Deriving AES key via HKDF-SHA256...')
    k_aes = derive_aes_key(raw_secret)
    print(f'INFO:K_AES derived ({len(k_aes)} bytes) — K_AES = HKDF(K_raw)')

    # Step 3 — SHA-256 integrity binding
    message = args.message.encode('utf-8')
    print(f'INFO:Message length: {len(message)} bytes')
    print('INFO:Applying SHA-256 integrity binding  P = M || H...')
    payload = bind_integrity(message)

    # Step 4 — AES-256-GCM encrypt
    print('INFO:Encrypting payload with AES-256-GCM...')
    ciphertext, iv, tag = encrypt(k_aes, payload)
    print(f'INFO:C={len(ciphertext)}B  IV={len(iv)}B  Tag={len(tag)}B')

    # Step 5 — Structured binary framing
    print('INFO:Packing structured binary frame  B = PQSG|VER|KEM_LEN|C_kem|IV|...|TAG')
    frame = pack(c_kem, ciphertext, iv, tag)
    info  = frame_info(frame)
    print(f'INFO:Frame ready: {info["total_bytes"]} bytes  '
          f'(magic={info["magic"]}  version={info["version"]}  '
          f'kem={info["kem_len"]}B  cipher={info["cipher_len"]}B)')

    # Step 6 — Steganographic embed
    mode = 'DCT/QIM' if use_dct else 'Adaptive Spatial LSB'
    print(f'INFO:Embedding via {mode} steganography...')
    embed_fn(args.cover, frame, args.output)
    print(f'INFO:Stego image saved -> {args.output}')

    print(f'DATA:stego_path={os.path.abspath(args.output)}')
    print(f'DATA:frame_size={len(frame)}')
    print(f'DATA:method={"dct" if use_dct else "spatial"}')
    print('STATUS:success')


def main():
    parser = argparse.ArgumentParser(description='PQ-Steg Sender (HKDF + payload_frame)')
    sub = parser.add_subparsers(dest='command')

    kg = sub.add_parser('keygen')
    kg.add_argument('--output-dir', required=True)

    enc = sub.add_parser('encode')
    enc.add_argument('--pk',      required=True)
    enc.add_argument('--cover',   required=True)
    enc.add_argument('--output',  required=True)
    enc.add_argument('--message', required=True)
    enc.add_argument('--dct',     action='store_true',
                     help='Use DCT/QIM transform-domain embedding')

    args = parser.parse_args()
    try:
        if   args.command == 'keygen': cmd_keygen(args)
        elif args.command == 'encode': cmd_encode(args)
        else: parser.print_help(); sys.exit(1)
    except Exception as exc:
        print(f'ERROR:{exc}')
        sys.exit(1)


if __name__ == '__main__':
    main()
