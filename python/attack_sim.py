"""
Attack Simulation Framework.

Tests robustness of the spatial LSB steganography against common attacks:
  1. JPEG recompression (quality 90, 75, 50)
  2. Gaussian noise injection (sigma 1, 3, 5, 10)
  3. Cropping attack (zeroing 5%, 10%, 20% border)
  4. Median filter (3x3, 5x5)
  5. Gaussian blur (sigma 0.5, 1.0, 2.0)

For each attack, attempts extraction and reports success/failure.
Expected: spatial LSB is fragile to noise/filter attacks (known limitation).
          DCT/QIM is more robust to mild noise but fails JPEG (expected).

Usage:
    python attack_sim.py stego.png
"""
import sys, os, cv2, numpy as np, tempfile
if hasattr(sys.stdout, 'reconfigure'): sys.stdout.reconfigure(encoding='utf-8')
sys.path.insert(0, os.path.dirname(__file__))


# ── Attack functions ───────────────────────────────────────────────────────────

def jpeg_recompression(img: np.ndarray, quality: int) -> np.ndarray:
    """Save image as JPEG at given quality and reload (lossy compression)."""
    with tempfile.NamedTemporaryFile(suffix='.jpg', delete=False) as f:
        tmp = f.name
    try:
        cv2.imwrite(tmp, img, [cv2.IMWRITE_JPEG_QUALITY, quality])
        return cv2.imread(tmp)
    finally:
        os.remove(tmp)


def gaussian_noise(img: np.ndarray, sigma: float) -> np.ndarray:
    """Add Gaussian noise N(0, sigma) to all channels."""
    noise = np.random.normal(0, sigma, img.shape).astype(np.float32)
    return np.clip(img.astype(np.float32) + noise, 0, 255).astype(np.uint8)


def crop_attack(img: np.ndarray, fraction: float) -> np.ndarray:
    """Zero-out a border fraction of the image (simulates cropping damage)."""
    result = img.copy()
    h, w   = img.shape[:2]
    cy, cx = int(h * fraction), int(w * fraction)
    result[:cy, :] = 0       # top
    result[-cy:, :] = 0      # bottom
    result[:, :cx] = 0       # left
    result[:, -cx:] = 0      # right
    return result


def median_filter(img: np.ndarray, ksize: int) -> np.ndarray:
    """Apply median filter of size ksize x ksize."""
    return cv2.medianBlur(img, ksize)


def gaussian_blur(img: np.ndarray, sigma: float) -> np.ndarray:
    """Apply Gaussian blur with given sigma."""
    ksize = int(6 * sigma + 1) | 1   # ensure odd kernel size
    return cv2.GaussianBlur(img, (ksize, ksize), sigma)


# ── Extraction tester ──────────────────────────────────────────────────────────

def _try_extract(img: np.ndarray) -> str:
    """Try to extract from an in-memory attacked image. Returns status string."""
    from steganography import extract as sp_extract
    from payload_frame import unpack
    from kem import CT_SIZE
    from crypto_ops import GCM_IV_SIZE, GCM_TAG_SIZE

    with tempfile.NamedTemporaryFile(suffix='.png', delete=False) as f:
        tmp = f.name
    try:
        cv2.imwrite(tmp, img)
        raw = sp_extract(tmp)
        # Try to parse as payload_frame
        try:
            c_kem, ct, iv, tag = unpack(raw)
            return f"EXTRACTED  ({len(raw)} B, frame OK)"
        except ValueError:
            # Try legacy format (c_kem + ciphertext + iv + tag without header)
            if len(raw) >= CT_SIZE + GCM_IV_SIZE + GCM_TAG_SIZE:
                return f"EXTRACTED  ({len(raw)} B, no frame header — legacy)"
            return f"CORRUPT    ({len(raw)} B, bad parse)"
    except Exception as e:
        return f"FAILED     ({e})"
    finally:
        os.remove(tmp)


# ── Main simulation ────────────────────────────────────────────────────────────

def run_attacks(stego_path: str) -> dict:
    """Run all attacks on *stego_path* and print a summary table."""
    img = cv2.imread(stego_path)
    if img is None:
        raise FileNotFoundError(f"Stego image not found: {stego_path}")

    print(f"\n{'='*62}")
    print(f"  ATTACK SIMULATION -- {os.path.basename(stego_path)}")
    print(f"{'='*62}")
    print(f"  {'Attack':<35}  {'Result'}")
    print(f"  {'-'*35}  {'-'*24}")

    results = {}

    attacks = [
        ("JPEG recompression Q=90",  lambda i: jpeg_recompression(i, 90)),
        ("JPEG recompression Q=75",  lambda i: jpeg_recompression(i, 75)),
        ("JPEG recompression Q=50",  lambda i: jpeg_recompression(i, 50)),
        ("Gaussian noise sigma=1",   lambda i: gaussian_noise(i, 1.0)),
        ("Gaussian noise sigma=3",   lambda i: gaussian_noise(i, 3.0)),
        ("Gaussian noise sigma=5",   lambda i: gaussian_noise(i, 5.0)),
        ("Gaussian noise sigma=10",  lambda i: gaussian_noise(i, 10.0)),
        ("Crop border 5%",           lambda i: crop_attack(i, 0.05)),
        ("Crop border 10%",          lambda i: crop_attack(i, 0.10)),
        ("Crop border 20%",          lambda i: crop_attack(i, 0.20)),
        ("Median filter 3x3",        lambda i: median_filter(i, 3)),
        ("Median filter 5x5",        lambda i: median_filter(i, 5)),
        ("Gaussian blur sigma=0.5",  lambda i: gaussian_blur(i, 0.5)),
        ("Gaussian blur sigma=1.0",  lambda i: gaussian_blur(i, 1.0)),
        ("Gaussian blur sigma=2.0",  lambda i: gaussian_blur(i, 2.0)),
    ]

    for name, attack_fn in attacks:
        attacked = attack_fn(img)
        status   = _try_extract(attacked)
        results[name] = status
        marker = "✓" if status.startswith("EXTRACTED") else "✗"
        print(f"  {name:<35}  {marker} {status}")

    print(f"{'='*62}\n")
    return results


if __name__ == '__main__':
    stego = sys.argv[1] if len(sys.argv) > 1 else 'stego.png'
    run_attacks(stego)
