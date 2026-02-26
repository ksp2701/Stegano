"""
Cryptographic operations:
  - SHA-256 integrity binding  (P = M || H)
  - AES-256-GCM authenticated encryption/decryption
"""
import os
import hashlib
from Crypto.Cipher import AES

# ── Constants ──────────────────────────────────────────────────────────────────
AES_KEY_SIZE = 32   # 256-bit
GCM_IV_SIZE  = 12   # 96-bit nonce (NIST recommendation)
GCM_TAG_SIZE = 16   # 128-bit authentication tag
HASH_SIZE    = 32   # SHA-256 output

# ── SHA-256 integrity ──────────────────────────────────────────────────────────

def compute_sha256(data: bytes) -> bytes:
    """Return the SHA-256 digest of *data*."""
    return hashlib.sha256(data).digest()


def bind_integrity(message: bytes) -> bytes:
    """Construct integrity-bound payload P = M || SHA256(M)."""
    return message + compute_sha256(message)


def verify_and_extract(payload: bytes) -> bytes:
    """Verify SHA-256 integrity and return the original message.

    Raises ValueError on hash mismatch.
    """
    if len(payload) < HASH_SIZE:
        raise ValueError("Payload too short for integrity verification.")
    message       = payload[:-HASH_SIZE]
    appended_hash = payload[-HASH_SIZE:]
    computed_hash = compute_sha256(message)
    if computed_hash != appended_hash:
        raise ValueError(
            "SHA-256 integrity check FAILED: hash mismatch — message rejected."
        )
    return message

# ── AES-256-GCM ────────────────────────────────────────────────────────────────

def encrypt(key: bytes, plaintext: bytes) -> tuple:
    """Encrypt *plaintext* with AES-256-GCM using *key*.

    Returns:
        (ciphertext: bytes, iv: bytes[12], tag: bytes[16])
    """
    if len(key) != AES_KEY_SIZE:
        raise ValueError(f"AES key must be {AES_KEY_SIZE} bytes (got {len(key)}).")
    iv = os.urandom(GCM_IV_SIZE)
    cipher = AES.new(key, AES.MODE_GCM, nonce=iv)
    ciphertext, tag = cipher.encrypt_and_digest(plaintext)
    return ciphertext, iv, tag


def decrypt(key: bytes, ciphertext: bytes, iv: bytes, tag: bytes) -> bytes:
    """Decrypt *ciphertext* and verify GCM authentication tag.

    Raises ValueError if the tag is invalid (data tampered / wrong key).
    """
    if len(key) != AES_KEY_SIZE:
        raise ValueError(f"AES key must be {AES_KEY_SIZE} bytes (got {len(key)}).")
    cipher = AES.new(key, AES.MODE_GCM, nonce=iv)
    try:
        plaintext = cipher.decrypt_and_verify(ciphertext, tag)
    except ValueError:
        raise ValueError(
            "AES-GCM authentication FAILED: ciphertext may be tampered or key is wrong."
        )
    return plaintext
