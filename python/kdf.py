"""
HKDF Key Derivation Function.

Derives a proper AES-256 key from the raw Kyber shared secret using
HKDF-SHA256 (RFC 5869). This provides:
  - Domain separation (context binding via `info`)
  - Key stretching / whitening
  - Protection if Kyber output has any bias

Usage:
    from kdf import derive_aes_key
    key = derive_aes_key(kyber_shared_secret)
"""
from cryptography.hazmat.primitives.kdf.hkdf import HKDF
from cryptography.hazmat.primitives import hashes

# Fixed domain-separation salt (public constant, not secret)
_SALT = b'pq-steg-v1-kyber512-aes256-gcm-salt-2026'

# Context binding string
_INFO = b'pq-steg-v1-aes256-gcm-encryption-key'

AES_KEY_LEN = 32   # 256-bit output


def derive_aes_key(
    shared_secret: bytes,
    salt: bytes = _SALT,
    info: bytes = _INFO,
) -> bytes:
    """
    Derive a 256-bit AES key from the raw Kyber shared secret via HKDF-SHA256.

    K_AES = HKDF-SHA256(IKM=K_shared, salt=SALT, info=INFO, L=32)

    Args:
        shared_secret : 32-byte raw Kyber512 shared secret.
        salt          : HKDF salt (defaults to fixed domain-separation constant).
        info          : HKDF context/info string (defaults to fixed label).

    Returns:
        32-byte AES-256 key.
    """
    if len(shared_secret) != 32:
        raise ValueError(
            f"Expected 32-byte Kyber shared secret, got {len(shared_secret)} bytes."
        )
    hkdf = HKDF(
        algorithm=hashes.SHA256(),
        length=AES_KEY_LEN,
        salt=salt,
        info=info,
    )
    return hkdf.derive(shared_secret)
