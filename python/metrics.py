"""
Steganographic Metrics Engine.

Computes standard image quality and steganographic evaluation metrics:
  - MSE   (Mean Squared Error)
  - PSNR  (Peak Signal-to-Noise Ratio)
  - SSIM  (Structural Similarity Index)
  - BPP   (Bits Per Pixel embedding rate)
  - Histogram deviation per channel
  - Shannon entropy per channel
  - Embedding capacity (max payload in bytes for a given image)

Usage:
    from metrics import evaluate
    report = evaluate('cover.png', 'stego.png', payload_bytes=851)
    print(report)
"""
import numpy as np
import cv2
from skimage.metrics import structural_similarity as _ssim


# ── Core metrics ───────────────────────────────────────────────────────────────

def mse(original: np.ndarray, stego: np.ndarray) -> float:
    """Mean Squared Error: MSE = (1/N) Σ (I - I')²"""
    return float(np.mean(
        (original.astype(np.float64) - stego.astype(np.float64)) ** 2
    ))


def psnr(original: np.ndarray, stego: np.ndarray, max_val: int = 255) -> float:
    """Peak Signal-to-Noise Ratio: PSNR = 10 log₁₀(MAX² / MSE)"""
    err = mse(original, stego)
    if err == 0.0:
        return float('inf')
    return 10.0 * np.log10(max_val ** 2 / err)


def ssim(original: np.ndarray, stego: np.ndarray) -> float:
    """Structural Similarity Index (channel-aware)."""
    return float(_ssim(original, stego, channel_axis=2, data_range=255))


def bpp(payload_bytes: int, image: np.ndarray) -> float:
    """Bits Per Pixel: total embedded bits / total image pixels."""
    h, w = image.shape[:2]
    return (payload_bytes * 8) / (h * w)


def histogram_deviation(original: np.ndarray, stego: np.ndarray) -> dict:
    """
    Per-channel L1 histogram deviation.

    Returns dict with keys 'B', 'G', 'R', 'total'.
    """
    labels  = ['B', 'G', 'R']
    result  = {}
    total   = 0.0
    for ch, label in enumerate(labels):
        h1 = cv2.calcHist([original], [ch], None, [256], [0, 256]).flatten()
        h2 = cv2.calcHist([stego],    [ch], None, [256], [0, 256]).flatten()
        dev = float(np.sum(np.abs(h1 - h2)))
        result[label] = dev
        total += dev
    result['total'] = total
    return result


def shannon_entropy(image: np.ndarray) -> dict:
    """
    Per-channel Shannon entropy: H = -Σ pᵢ log₂(pᵢ)

    Returns dict with keys 'B', 'G', 'R', 'mean'.
    """
    labels = ['B', 'G', 'R']
    result = {}
    for ch, label in enumerate(labels):
        hist = cv2.calcHist([image], [ch], None, [256], [0, 256]).flatten()
        hist = hist / hist.sum()     # normalise → probabilities
        # Avoid log(0)
        mask = hist > 0
        H = -float(np.sum(hist[mask] * np.log2(hist[mask])))
        result[label] = H
    result['mean'] = float(np.mean([result[l] for l in labels]))
    return result


def block_variance_map(image: np.ndarray, block_size: int = 8) -> np.ndarray:
    """
    Compute spatial variance per 8×8 block on the blue channel.
    Returns a 2-D array of variance values (one per block).
    """
    blue = image[:, :, 0].astype(np.float64)
    h, w = blue.shape
    bh, bw = h // block_size, w // block_size
    var_map = np.zeros((bh, bw))
    for bi in range(bh):
        for bj in range(bw):
            block = blue[bi*block_size:(bi+1)*block_size,
                         bj*block_size:(bj+1)*block_size]
            var_map[bi, bj] = float(np.var(block))
    return var_map


def embedding_capacity(image: np.ndarray,
                        low_thresh: float = 30.0,
                        high_thresh: float = 80.0,
                        bits_per_pix: int = 2) -> int:
    """
    Estimate maximum embeddable payload (bytes) for the given image,
    mirroring the adaptive Blue-channel strategy in steganography.py.
    """
    blue = image[:, :, 0].astype(np.float64)
    h, w = blue.shape
    total_bits = 0
    for bi in range(h // 8):
        for bj in range(w // 8):
            var = float(np.var(blue[bi*8:(bi+1)*8, bj*8:(bj+1)*8]))
            if var > high_thresh:
                total_bits += 4 * bits_per_pix   # primary + secondary
            elif var > low_thresh:
                total_bits += 2 * bits_per_pix   # primary only
    # Subtract 32-bit length header
    return max(0, (total_bits - 32) // 8)


# ── Full evaluation report ─────────────────────────────────────────────────────

def evaluate(cover_path: str, stego_path: str, payload_bytes: int) -> dict:
    """
    Load cover and stego images and compute all metrics.

    Returns a dict with fields:
        mse, psnr_db, ssim, bpp, hist_dev, entropy_cover,
        entropy_stego, capacity_bytes
    """
    cover = cv2.imread(cover_path)
    stego = cv2.imread(stego_path)
    if cover is None:
        raise FileNotFoundError(f"Cover image not found: {cover_path}")
    if stego is None:
        raise FileNotFoundError(f"Stego image not found: {stego_path}")
    if cover.shape != stego.shape:
        raise ValueError("Cover and stego images must have the same dimensions.")

    return {
        'mse'            : round(mse(cover, stego), 6),
        'psnr_db'        : round(psnr(cover, stego), 4),
        'ssim'           : round(ssim(cover, stego), 6),
        'bpp'            : round(bpp(payload_bytes, cover), 6),
        'hist_dev'       : histogram_deviation(cover, stego),
        'entropy_cover'  : shannon_entropy(cover),
        'entropy_stego'  : shannon_entropy(stego),
        'capacity_bytes' : embedding_capacity(cover),
    }


def print_report(report: dict) -> None:
    """Pretty-print an evaluation report to stdout."""
    print("=" * 52)
    print("  STEGANOGRAPHIC METRICS REPORT")
    print("=" * 52)
    print(f"  MSE                  : {report['mse']:.6f}")
    print(f"  PSNR                 : {report['psnr_db']:.4f} dB")
    print(f"  SSIM                 : {report['ssim']:.6f}")
    print(f"  BPP (embedding rate) : {report['bpp']:.6f} bits/pixel")
    print(f"  Image capacity       : {report['capacity_bytes']} bytes")
    hd = report['hist_dev']
    print(f"  Histogram deviation  : B={hd['B']:.0f}  G={hd['G']:.0f}  "
          f"R={hd['R']:.0f}  total={hd['total']:.0f}")
    ec = report['entropy_cover']
    es = report['entropy_stego']
    print(f"  Entropy (cover|stego): "
          f"B={ec['B']:.4f}|{es['B']:.4f}  "
          f"G={ec['G']:.4f}|{es['G']:.4f}  "
          f"R={ec['R']:.4f}|{es['R']:.4f}")
    print("=" * 52)
