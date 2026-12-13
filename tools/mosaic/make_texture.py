"""Generates the one shared, seamless, neutral glass texture (grey, mean ~128) used by every Mosaic piece. Usage: make_texture.py out.webp"""
import sys
import numpy as np
from PIL import Image

N = 512
rng = np.random.default_rng(20240607)


def band(sigma):
    f = np.fft.fft2(rng.standard_normal((N, N)))
    ky = np.fft.fftfreq(N)[:, None]
    kx = np.fft.fftfreq(N)[None, :]
    g = np.exp(-(kx * kx + ky * ky) * (2 * np.pi * sigma) ** 2 / 2)
    a = np.real(np.fft.ifft2(f * g))
    return (a - a.mean()) / a.std()


def streaks():
    # stretched blobs: cathedral-glass ripples
    f = np.fft.fft2(rng.standard_normal((N, N)))
    ky = np.fft.fftfreq(N)[:, None]
    kx = np.fft.fftfreq(N)[None, :]
    g = np.exp(-((kx * 2.4) ** 2 + (ky * 14) ** 2) * (2 * np.pi * 6) ** 2 / 2)
    a = np.real(np.fft.ifft2(f * g))
    return (a - a.mean()) / a.std()


t = 0.55 * band(14) + 0.35 * band(5) + 0.25 * streaks() + 0.12 * band(1.2)
t = t / t.std()
img = np.clip(128 + 34 * t, 0, 255).astype(np.uint8)
Image.fromarray(img, "L").save(sys.argv[1], "WEBP", quality=80)
