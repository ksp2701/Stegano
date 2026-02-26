"""
Structured binary payload framing protocol.

Frame layout (big-endian throughout):

  Offset    Size    Field
  ------    ----    -----
  0         4       MAGIC         b'PQSG'
  4         1       VERSION       0x01
  5         2       KEM_LEN       uint16 — length of C_kem in bytes
  7         KEM_LEN C_KEM         Kyber ciphertext
  +0        1       IV_LEN        uint8  — always 12 for AES-GCM
  +1        IV_LEN  IV            AES-GCM nonce
  +13       4       CIPHER_LEN    uint32 — length of AES ciphertext
  +17       CIPHER  CIPHERTEXT    AES-GCM ciphertext
  end-16    16      TAG           AES-GCM authentication tag

Total fixed overhead: 4+1+2+1+1+12+4+16 = 41 bytes + KEM_LEN + CIPHER_LEN
"""
import struct

MAGIC   = b'PQSG'
VERSION = 0x01


def pack(c_kem: bytes, ciphertext: bytes, iv: bytes, tag: bytes) -> bytes:
    """Pack cryptographic components into a structured binary frame.

    Args:
        c_kem      : Kyber KEM ciphertext.
        ciphertext : AES-GCM encrypted payload.
        iv         : 12-byte AES-GCM nonce.
        tag        : 16-byte AES-GCM authentication tag.

    Returns:
        Serialised frame as bytes.
    """
    if len(iv)  != 12: raise ValueError(f"IV must be 12 bytes, got {len(iv)}")
    if len(tag) != 16: raise ValueError(f"Tag must be 16 bytes, got {len(tag)}")

    frame = bytearray()
    frame += MAGIC                                    # 4 B — magic
    frame += bytes([VERSION])                         # 1 B — version
    frame += struct.pack('>H', len(c_kem))            # 2 B — KEM_LEN
    frame += c_kem                                    # KEM ciphertext
    frame += bytes([len(iv)])                         # 1 B — IV_LEN (always 12)
    frame += iv                                       # 12 B — nonce
    frame += struct.pack('>I', len(ciphertext))       # 4 B — CIPHER_LEN
    frame += ciphertext                               # variable — AES ciphertext
    frame += tag                                      # 16 B — auth tag
    return bytes(frame)


def unpack(frame: bytes) -> tuple:
    """Parse a binary frame into its cryptographic components.

    Returns:
        (c_kem: bytes, ciphertext: bytes, iv: bytes, tag: bytes)

    Raises:
        ValueError on malformed frame, bad magic, or unsupported version.
    """
    MIN_LEN = 4 + 1 + 2 + 1 + 12 + 4 + 16
    if len(frame) < MIN_LEN:
        raise ValueError(f"Frame too short: {len(frame)} bytes.")

    # Magic
    if frame[0:4] != MAGIC:
        raise ValueError(f"Bad magic bytes: expected {MAGIC!r}, got {frame[0:4]!r}")

    # Version
    version = frame[4]
    if version != VERSION:
        raise ValueError(f"Unsupported frame version: {version}. Expected {VERSION}.")

    pos = 5

    # KEM_LEN + C_KEM
    kem_len = struct.unpack('>H', frame[pos:pos+2])[0];  pos += 2
    c_kem   = frame[pos:pos+kem_len];                    pos += kem_len

    # IV_LEN + IV
    iv_len  = frame[pos];                                pos += 1
    iv      = frame[pos:pos+iv_len];                     pos += iv_len

    # CIPHER_LEN + CIPHERTEXT
    cipher_len = struct.unpack('>I', frame[pos:pos+4])[0]; pos += 4
    ciphertext = frame[pos:pos+cipher_len];               pos += cipher_len

    # TAG (always last 16 bytes)
    tag = frame[pos:pos+16]

    return c_kem, ciphertext, iv, tag


def frame_info(frame: bytes) -> dict:
    """Return a human-readable summary of a packed frame."""
    c_kem, ciphertext, iv, tag = unpack(frame)
    return {
        'magic'       : frame[0:4].decode(),
        'version'     : frame[4],
        'kem_len'     : len(c_kem),
        'iv_len'      : len(iv),
        'cipher_len'  : len(ciphertext),
        'tag_len'     : len(tag),
        'total_bytes' : len(frame),
    }
