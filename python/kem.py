"""
CRYSTALS-Kyber512 Key Encapsulation Mechanism (KEM) wrapper.
Uses the `kyber-py` pure-Python library.

Key sizes (Kyber512):
  Public key  : 800  bytes
  Secret key  : 1632 bytes
  KEM ciphertext: 768 bytes
  Shared secret : 32  bytes
"""
import base64
from kyber_py.kyber import Kyber512

# ── Size constants ─────────────────────────────────────────────────────────────
PK_SIZE = 800
SK_SIZE = 1632
CT_SIZE = 768
SS_SIZE = 32

_VARIANT = Kyber512

# ── Core operations ────────────────────────────────────────────────────────────

def keygen() -> tuple:
    """Generate a Kyber512 key pair.

    Returns:
        (public_key: bytes, secret_key: bytes)
    """
    pk, sk = _VARIANT.keygen()
    return pk, sk


def encapsulate(public_key: bytes) -> tuple:
    """Encapsulate a shared secret using the receiver's public key.

    Args:
        public_key: 800-byte Kyber512 public key.

    Returns:
        (shared_secret: bytes[32], kem_ciphertext: bytes[768])
    """
    key, kem_ciphertext = _VARIANT.encaps(public_key)
    shared_secret = key
    return shared_secret, kem_ciphertext


def decapsulate(secret_key: bytes, kem_ciphertext: bytes) -> bytes:
    """Recover the shared secret from the KEM ciphertext.

    Args:
        secret_key    : 1632-byte Kyber512 secret key.
        kem_ciphertext: 768-byte KEM ciphertext from encapsulate().

    Returns:
        shared_secret: bytes[32]
    """
    shared_secret = _VARIANT.decaps(secret_key, kem_ciphertext)
    return shared_secret

# ── Key I/O helpers ────────────────────────────────────────────────────────────

def _pem_encode(data: bytes, label: str) -> bytes:
    header = f"-----BEGIN {label}-----\n".encode()
    footer = f"-----END {label}-----\n".encode()
    return header + base64.encodebytes(data) + footer


def _pem_decode(content: bytes) -> bytes:
    lines = content.splitlines()
    b64 = b"".join(
        line for line in lines if not line.startswith(b"-----")
    )
    return base64.b64decode(b64)


def save_public_key(pk: bytes, filepath: str) -> None:
    with open(filepath, "wb") as f:
        f.write(_pem_encode(pk, "KYBER512 PUBLIC KEY"))


def load_public_key(filepath: str) -> bytes:
    with open(filepath, "rb") as f:
        return _pem_decode(f.read())


def save_secret_key(sk: bytes, filepath: str) -> None:
    with open(filepath, "wb") as f:
        f.write(_pem_encode(sk, "KYBER512 SECRET KEY"))


def load_secret_key(filepath: str) -> bytes:
    with open(filepath, "rb") as f:
        return _pem_decode(f.read())
