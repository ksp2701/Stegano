"""
True Transform-Domain Steganography — DCT with Quantization Index Modulation (QIM).

Method
------
For each 8x8 block in the Blue channel:
  1. Compute 2-D DCT: F(u,v) = Σ Σ f(x,y) cos[(2x+1)uπ/16] cos[(2y+1)vπ/16]
  2. Select mid-frequency coefficients (positions defined by MID_FREQ_COORDS).
  3. Embed bit b via QIM:
       G0(x) = Q · round(x / Q)          — nearest even-multiple grid
       G1(x) = Q · round(x/Q - 0.5) + Q/2 — nearest odd-half-multiple grid
       F'(u,v) = G_b(F(u,v))
  4. Iterative correction: after IDCT → uint8 rounding → re-DCT,
     verify extracted bit matches; if not, shift by Q and retry (≤ 3 iterations).
  5. Apply IDCT, clip to [0,255], store as uint8.

Why QIM?
  LSB modification of DCT coefficients doesn't survive the float→uint8→DCT
  round-trip. QIM operates at the QUANTIZATION level (step Q), so even after
  uint8 rounding (error ≤ ±8 in coefficient space with Q=64), the class
  membership is preserved.

Note: This module embeds in images saved as BMP or PNG (lossless).
      JPEG recompression WILL destroy QIM bits (expected — use as JPEG-incompatible
      variant for research evaluation).
"""
import struct
import numpy as np
import cv2
from scipy.fftpack import dct as _dct, idct as _idct

# ── Constants ──────────────────────────────────────────────────────────────────
Q = 64        # Quantization step — must satisfy Q/4 > uint8-rounding DCT error

# Mid-frequency coefficient positions in 8x8 DCT block
# Chosen from the middle of the zigzag scan (not DC, not very high-freq)
MID_FREQ_COORDS = [(3, 3), (3, 4), (4, 3), (4, 4), (2, 4), (4, 2)]

LOW_THRESH  = 30.0    # Block variance threshold to skip embedding
HIGH_THRESH = 80.0    # Block variance threshold for extra coefficients

EXTRA_COORDS = [(3, 5), (5, 3)]   # Used only for high-variance blocks

# ── 2-D DCT helpers ────────────────────────────────────────────────────────────

def dct2(block: np.ndarray) -> np.ndarray:
    """2-D ortho-normalised DCT-II (scipy separable)."""
    return _dct(_dct(block.T, norm='ortho').T, norm='ortho')


def idct2(block: np.ndarray) -> np.ndarray:
    """2-D ortho-normalised IDCT-II (scipy separable)."""
    return _idct(_idct(block.T, norm='ortho').T, norm='ortho')

# ── QIM helpers ────────────────────────────────────────────────────────────────

def _qim_embed(coef: float, bit: int, q: int = Q) -> float:
    """Embed *bit* into *coef* by QIM."""
    if bit == 0:
        return float(q * np.round(coef / q))
    else:
        return float(q * np.round(coef / q - 0.5) + q / 2)


def _qim_extract(coef: float, q: int = Q) -> int:
    """Extract bit from QIM-modified coefficient."""
    g0 = q * np.round(coef / q)
    g1 = q * np.round(coef / q - 0.5) + q / 2
    return 0 if abs(coef - g0) <= abs(coef - g1) else 1

# ── Bit helpers ────────────────────────────────────────────────────────────────

def _bytes_to_bits(data: bytes) -> list:
    bits = []
    for byte in data:
        for i in range(7, -1, -1):
            bits.append((byte >> i) & 1)
    return bits


def _bits_to_bytes(bits: list) -> bytes:
    if len(bits) % 8:
        raise ValueError("Bit count not a multiple of 8.")
    result = []
    for i in range(0, len(bits), 8):
        byte = sum(bits[i + j] << (7 - j) for j in range(8))
        result.append(byte)
    return bytes(result)

# ── Embed ──────────────────────────────────────────────────────────────────────

def embed_dct(cover_path: str, data: bytes, stego_path: str) -> None:
    """
    Embed *data* into cover image using DCT/QIM transform-domain steganography.

    Saves result to *stego_path* (should be PNG or BMP for losslessness).
    """
    img = cv2.imread(cover_path)
    if img is None:
        raise FileNotFoundError(f"Cover image not found: {cover_path}")

    blue = img[:, :, 0].copy().astype(np.float64)
    h, w = blue.shape

    header   = struct.pack('>I', len(data))
    all_bits = _bytes_to_bits(header + data)
    needed   = len(all_bits)
    bit_idx  = 0

    for bi in range(h // 8):
        if bit_idx >= needed:
            break
        for bj in range(w // 8):
            if bit_idx >= needed:
                break

            block    = blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8]
            variance = float(np.var(block))
            if variance <= LOW_THRESH:
                continue

            coords = list(MID_FREQ_COORDS)
            if variance > HIGH_THRESH:
                coords += EXTRA_COORDS

            dct_blk = dct2(block)

            for (u, v) in coords:
                if bit_idx >= needed:
                    break
                bit = all_bits[bit_idx]

                # ── Iterative correction loop ─────────────────────────────────
                modified = _qim_embed(dct_blk[u, v], bit)
                original_val = dct_blk[u, v]
                dct_blk[u, v] = modified

                for _attempt in range(3):
                    # Reconstruct to uint8 and re-analyse
                    trial = np.clip(idct2(dct_blk), 0, 255).astype(np.uint8)
                    re_dct = dct2(trial.astype(np.float64))
                    extracted = _qim_extract(re_dct[u, v])
                    if extracted == bit:
                        break   # Correction OK
                    # Shift by Q and retry
                    dct_blk[u, v] += Q if bit == 1 else -Q
                # ── ─────────────────────────────────────────────────────────

                bit_idx += 1

            # Write corrected block
            blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8] = np.clip(idct2(dct_blk), 0, 255)

    if bit_idx < needed:
        raise ValueError(
            f"Cover image too small for DCT embedding: "
            f"embedded {bit_idx}/{needed} bits."
        )

    img[:, :, 0] = blue.astype(np.uint8)
    cv2.imwrite(stego_path, img)

# ── Extract ───────────────────────────────────────────────────────────────────

def extract_dct(stego_path: str) -> bytes:
    """Extract payload embedded by embed_dct()."""
    img = cv2.imread(stego_path)
    if img is None:
        raise FileNotFoundError(f"Stego image not found: {stego_path}")

    blue = img[:, :, 0].astype(np.float64)
    h, w = blue.shape

    all_bits    = []
    payload_len = None
    bits_needed = 32

    for bi in range(h // 8):
        if len(all_bits) >= bits_needed:
            break
        for bj in range(w // 8):
            if len(all_bits) >= bits_needed:
                break

            block    = blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8]
            variance = float(np.var(block))
            if variance <= LOW_THRESH:
                continue

            coords = list(MID_FREQ_COORDS)
            if variance > HIGH_THRESH:
                coords += EXTRA_COORDS

            dct_blk = dct2(block)

            for (u, v) in coords:
                if len(all_bits) >= bits_needed:
                    break
                all_bits.append(_qim_extract(dct_blk[u, v]))

                if payload_len is None and len(all_bits) == 32:
                    payload_len = struct.unpack('>I', _bits_to_bytes(all_bits[:32]))[0]
                    bits_needed = 32 + payload_len * 8

    if payload_len is None:
        raise ValueError("Could not read DCT length header.")

    data_bits = all_bits[32: 32 + payload_len * 8]
    if len(data_bits) < payload_len * 8:
        raise ValueError(
            f"Incomplete DCT extraction: expected {payload_len * 8} bits, "
            f"got {len(data_bits)}."
        )
    return _bits_to_bytes(data_bits)


def dct_capacity(image_path: str) -> int:
    """Estimate maximum payload in bytes for DCT embedding."""
    img = cv2.imread(image_path)
    if img is None:
        raise FileNotFoundError(f"Image not found: {image_path}")
    blue = img[:, :, 0].astype(np.float64)
    h, w = blue.shape
    bits = 0
    for bi in range(h // 8):
        for bj in range(w // 8):
            var = float(np.var(blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8]))
            if var > HIGH_THRESH:
                bits += (len(MID_FREQ_COORDS) + len(EXTRA_COORDS))
            elif var > LOW_THRESH:
                bits += len(MID_FREQ_COORDS)
    return max(0, (bits - 32) // 8)
