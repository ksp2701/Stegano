"""
Performance Benchmarking Module.

Measures per-operation timing for all stages of the PQ-Steg pipeline:
  - Kyber512 keygen / encapsulate / decapsulate
  - HKDF key derivation
  - SHA-256 integrity binding
  - AES-256-GCM encrypt / decrypt
  - Steganographic embed / extract (spatial + DCT)
  - Full sender and receiver pipeline

Usage:
    python benchmark.py
"""
import sys, os, time, statistics, numpy as np, cv2
sys.path.insert(0, os.path.dirname(__file__))

N_RUNS = 5   # repeat each operation this many times


def _timer(fn, *args, **kwargs):
    """Run fn(*args, **kwargs) N_RUNS times; return (result, mean_ms, stdev_ms)."""
    times = []
    result = None
    for _ in range(N_RUNS):
        t0 = time.perf_counter()
        result = fn(*args, **kwargs)
        times.append((time.perf_counter() - t0) * 1000)
    return result, statistics.mean(times), statistics.stdev(times) if N_RUNS > 1 else 0.0


def run_benchmarks(cover_path: str = None) -> dict:
    from kem import keygen, encapsulate, decapsulate
    from kdf import derive_aes_key
    from crypto_ops import bind_integrity, encrypt, decrypt, compute_sha256
    from steganography import embed as sp_embed, extract as sp_extract
    from steganography_dct import embed_dct, extract_dct

    results = {}
    sample_msg = b'Benchmark test message for PQ-Steg performance measurement.' * 4

    # ── Kyber512 ──────────────────────────────────────────────────────────────
    (pk, sk), t_mean, t_std = _timer(keygen)
    results['kyber_keygen_ms'] = (round(t_mean, 3), round(t_std, 3))
    print(f"  Kyber512 keygen       : {t_mean:.3f} ms  ± {t_std:.3f}")

    (ss, ct), t_mean, t_std = _timer(encapsulate, pk)
    results['kyber_encaps_ms'] = (round(t_mean, 3), round(t_std, 3))
    print(f"  Kyber512 encapsulate  : {t_mean:.3f} ms  ± {t_std:.3f}")

    _, t_mean, t_std = _timer(decapsulate, sk, ct)
    results['kyber_decaps_ms'] = (round(t_mean, 3), round(t_std, 3))
    print(f"  Kyber512 decapsulate  : {t_mean:.3f} ms  ± {t_std:.3f}")

    # ── HKDF ─────────────────────────────────────────────────────────────────
    k_aes, t_mean, t_std = _timer(derive_aes_key, ss)
    results['hkdf_ms'] = (round(t_mean, 3), round(t_std, 3))
    print(f"  HKDF-SHA256 derive    : {t_mean:.3f} ms  ± {t_std:.3f}")

    # ── SHA-256 ───────────────────────────────────────────────────────────────
    _, t_mean, t_std = _timer(compute_sha256, sample_msg)
    results['sha256_ms'] = (round(t_mean, 3), round(t_std, 3))
    print(f"  SHA-256 hash          : {t_mean:.3f} ms  ± {t_std:.3f}")

    # ── AES-256-GCM ───────────────────────────────────────────────────────────
    payload = bind_integrity(sample_msg)
    (ciphertext, iv, tag), t_mean, t_std = _timer(encrypt, k_aes, payload)
    results['aes_encrypt_ms'] = (round(t_mean, 3), round(t_std, 3))
    print(f"  AES-256-GCM encrypt   : {t_mean:.3f} ms  ± {t_std:.3f}")

    _, t_mean, t_std = _timer(decrypt, k_aes, ciphertext, iv, tag)
    results['aes_decrypt_ms'] = (round(t_mean, 3), round(t_std, 3))
    print(f"  AES-256-GCM decrypt   : {t_mean:.3f} ms  ± {t_std:.3f}")

    # ── Steganography ─────────────────────────────────────────────────────────
    if cover_path and os.path.exists(cover_path):
        from payload_frame import pack
        frame = pack(ct, ciphertext, iv, tag)
        stego_sp  = cover_path.replace('.png', '_bench_sp.png')
        stego_dct = cover_path.replace('.png', '_bench_dct.png')

        _, t_mean, t_std = _timer(sp_embed, cover_path, frame, stego_sp)
        results['spatial_embed_ms'] = (round(t_mean, 3), round(t_std, 3))
        print(f"  Spatial embed         : {t_mean:.3f} ms  ± {t_std:.3f}")

        _, t_mean, t_std = _timer(sp_extract, stego_sp)
        results['spatial_extract_ms'] = (round(t_mean, 3), round(t_std, 3))
        print(f"  Spatial extract       : {t_mean:.3f} ms  ± {t_std:.3f}")

        _, t_mean, t_std = _timer(embed_dct, cover_path, frame, stego_dct)
        results['dct_embed_ms'] = (round(t_mean, 3), round(t_std, 3))
        print(f"  DCT/QIM embed         : {t_mean:.3f} ms  ± {t_std:.3f}")

        _, t_mean, t_std = _timer(extract_dct, stego_dct)
        results['dct_extract_ms'] = (round(t_mean, 3), round(t_std, 3))
        print(f"  DCT/QIM extract       : {t_mean:.3f} ms  ± {t_std:.3f}")

        # Cleanup
        for f in [stego_sp, stego_dct]:
            try: os.remove(f)
            except: pass

    return results


if __name__ == '__main__':
    # Auto-create a test image if none given
    cover = sys.argv[1] if len(sys.argv) > 1 else '_bench_cover.png'
    if not os.path.exists(cover):
        img = np.random.randint(30, 220, (512, 512, 3), dtype='uint8')
        cv2.imwrite(cover, img)

    print(f"\n{'='*52}")
    print(f"  PQ-STEG PERFORMANCE BENCHMARK  (n={N_RUNS} runs)")
    print(f"{'='*52}")
    run_benchmarks(cover)
    print(f"{'='*52}\n")

    if cover == '_bench_cover.png':
        try: os.remove(cover)
        except: pass
