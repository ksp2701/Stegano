"""
Adaptive spatial steganography — Blue channel direct embedding.

Why the Blue channel (BGR index 0)?
  - PNG saves BGR pixel values losslessly → no round-trip corruption.
  - No color-space conversion (YCrCb↔BGR introduces rounding that destroys LSBs).
  - Human vision is least sensitive to blue, so LSB changes are perceptually minimal.

Strategy
--------
* Operate directly on the Blue channel (index 0 in OpenCV BGR).
* Divide the channel into non-overlapping 8x8 blocks.
* Compute spatial variance of each block to drive adaptive bit-rate:
    - var > HIGH_THRESH  →  4 pixels used  (2 LSBs each = 8 bits/block)
    - var > LOW_THRESH   →  2 pixels used  (2 LSBs each = 4 bits/block)
    - var <= LOW_THRESH  →  skip block (too uniform — changes are visible)
* Data format stored:
    [4-byte big-endian uint32: payload length in bytes] + [payload bytes]
* Embedding pixels (indices into flattened 8x8 block, mid-spatial positions):
    PRIMARY   = [27, 28]   used when var > LOW_THRESH
    SECONDARY = [35, 36]   added when var > HIGH_THRESH
"""
import struct
import numpy as np
import cv2

# ── Tuning parameters ──────────────────────────────────────────────────────────
LOW_THRESH  = 30.0    # Minimum variance to embed  (4 bits / block)
HIGH_THRESH = 80.0    # Threshold for extra embed   (8 bits / block)

PRIMARY_PIX   = [27, 28]   # 2 pixels → 4 bits
SECONDARY_PIX = [35, 36]   # 2 more   → 4 bits
BITS_PER_PIX  = 2          # 2 LSBs per pixel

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
        byte = 0
        for j in range(8):
            byte = (byte << 1) | bits[i + j]
        result.append(byte)
    return bytes(result)


def _embed_nbits(pixel_val: int, bits: list, n: int) -> int:
    """Embed *n* bits (MSB-first from *bits*) into the n LSBs of *pixel_val*."""
    mask = (1 << n) - 1
    value = 0
    for b in bits[:n]:
        value = (value << 1) | b
    return (int(pixel_val) & ~mask) | (value & mask)


def _extract_nbits(pixel_val: int, n: int) -> list:
    """Extract *n* LSBs of *pixel_val* as a list of bits, MSB first."""
    return [(int(pixel_val) >> i) & 1 for i in range(n - 1, -1, -1)]

# ── Capacity ───────────────────────────────────────────────────────────────────

def max_payload_bytes(image_path: str) -> int:
    """Return the maximum embeddable payload in bytes."""
    img = cv2.imread(image_path)
    if img is None:
        raise FileNotFoundError(f"Image not found: {image_path}")
    blue = img[:, :, 0].astype(np.float64)  # B channel
    h, w = blue.shape
    total_bits = 0
    for bi in range(h // 8):
        for bj in range(w // 8):
            var = float(np.var(blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8]))
            if var > HIGH_THRESH:
                total_bits += (len(PRIMARY_PIX) + len(SECONDARY_PIX)) * BITS_PER_PIX
            elif var > LOW_THRESH:
                total_bits += len(PRIMARY_PIX) * BITS_PER_PIX
    return max(0, (total_bits - 32) // 8)

# ── Embed ──────────────────────────────────────────────────────────────────────

def embed(cover_image_path: str, data: bytes, stego_image_path: str) -> None:
    """Embed *data* into the Blue channel of *cover_image_path* and save PNG."""
    img = cv2.imread(cover_image_path)
    if img is None:
        raise FileNotFoundError(f"Cover image not found: {cover_image_path}")

    # Work on a copy of the Blue channel (uint8, no color-space conversion)
    blue = img[:, :, 0].copy()
    h, w = blue.shape

    header   = struct.pack(">I", len(data))
    all_bits = _bytes_to_bits(header + data)
    needed   = len(all_bits)
    bit_idx  = 0

    for bi in range(h // 8):
        if bit_idx >= needed:
            break
        for bj in range(w // 8):
            if bit_idx >= needed:
                break
            block = blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8].astype(np.float64)
            var   = float(np.var(block))

            if var <= LOW_THRESH:
                continue   # Skip too-uniform blocks

            pix_indices = list(PRIMARY_PIX)
            if var > HIGH_THRESH:
                pix_indices += SECONDARY_PIX

            flat = blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8].flatten().astype(np.int32)
            for pix in pix_indices:
                if bit_idx >= needed:
                    break
                rem = needed - bit_idx
                n   = min(BITS_PER_PIX, rem)
                flat[pix] = _embed_nbits(flat[pix], all_bits[bit_idx:], n)
                bit_idx += n

            blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8] = flat.reshape(8, 8).astype(np.uint8)

    if bit_idx < needed:
        raise ValueError(
            f"Cover image too small: embedded {bit_idx}/{needed} bits. "
            "Use a larger or more textured cover image (PNG ≥ 512×512 recommended)."
        )

    img[:, :, 0] = blue          # put modified Blue channel back
    cv2.imwrite(stego_image_path, img)   # PNG: lossless — preserves exact uint8 values

# ── Extract ───────────────────────────────────────────────────────────────────

def extract(stego_image_path: str) -> bytes:
    """Extract and return the hidden payload from *stego_image_path*."""
    img = cv2.imread(stego_image_path)
    if img is None:
        raise FileNotFoundError(f"Stego image not found: {stego_image_path}")

    blue = img[:, :, 0]   # Blue channel, uint8 — exactly as saved
    h, w = blue.shape

    all_bits    = []
    payload_len = None
    bits_needed = 32       # first: header only

    for bi in range(h // 8):
        if len(all_bits) >= bits_needed:
            break
        for bj in range(w // 8):
            if len(all_bits) >= bits_needed:
                break

            block = blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8].astype(np.float64)
            var   = float(np.var(block))

            if var <= LOW_THRESH:
                continue

            pix_indices = list(PRIMARY_PIX)
            if var > HIGH_THRESH:
                pix_indices += SECONDARY_PIX

            flat = blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8].flatten().astype(np.int32)
            for pix in pix_indices:
                if len(all_bits) >= bits_needed:
                    break
                rem = bits_needed - len(all_bits)
                n   = min(BITS_PER_PIX, rem)
                all_bits.extend(_extract_nbits(flat[pix], n))

                if payload_len is None and len(all_bits) >= 32:
                    payload_len = struct.unpack(">I", _bits_to_bytes(all_bits[:32]))[0]
                    bits_needed = 32 + payload_len * 8

    if payload_len is None:
        raise ValueError("Could not read data-length header from image.")

    data_bits = all_bits[32: 32 + payload_len * 8]
    if len(data_bits) < payload_len * 8:
        raise ValueError(
            f"Incomplete extraction: expected {payload_len * 8} bits, "
            f"got {len(data_bits)}."
        )
    return _bits_to_bytes(data_bits)
