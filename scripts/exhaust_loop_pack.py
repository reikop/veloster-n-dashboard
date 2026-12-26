#!/usr/bin/env python3
"""Bakes the 차분한 순정+ loop pack (apps/dashboard/assets/engineexhaust) for ExhaustEngine. No recording and no one else's
sound goes in: firing pulses -> a stock pipe / three-chamber muffler (transfer matrices) -> tailpipe -> voicing for a small
speaker -> soft saturation -> 11.025 kHz loops, off-load and on-load, plus two soft upshift thumps through the same pipe.
Every loop is whole engine cycles from crank phase 0 and periodic by construction (all filters are circular FFTs): no seam.
The numbers are the PC sketch the owner picked by ear on 2026-12-22 ("시안 그대로"): changing one changes the sound.

    python scripts/exhaust_loop_pack.py apps/dashboard/assets/engineexhaust      # numpy; about 20 s
"""
import hashlib
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from numpy.fft import irfft, rfft, rfftfreq

SR, OUT, ID = 44100, 11025, "calm"
GAIN = 2.0   # headroom in the files: ExhaustEngine.GAIN plays them back x GAIN into its soft clip
RPM = [700 * 1.13 ** i for i in range(20)]
# the pipes: kind, length m, diameter m, extra. Plane waves, hot gas 520 -> 420 m/s along the line; a Helmholtz neck near 95 Hz
PIPE = [('pipe', .45, .045), ('abs', .13, .10, 14), ('pipe', 1.7, .050), ('pipe', .32, .13), ('pipe', 1.1, .048), ('pipe', .16, .21),
        ('helm', 95, .35), ('pipe', .12, .05), ('pipe', .22, .21), ('pipe', .42, .045)]
CYL, JITTER, NOISE, RESONANCE, DRIVE = [1, .97, .99, .96], .035, (.05, .11), .55, .7
BRIGHT = ((520, 900), (850, 2100))                     # low-pass corner (Hz) off / on, at idle .. redline
ORDERS, ORDER_DB = [2, 4, 6, 8, 10, 12, 16, 24], [-2, 1, 0, -2, -5, -8, -12, -18]
EQ = [(105, -3, 1.5), (240, 3, 1), (420, 2, 1.2), (2600, -4, 1)]
LEVEL = ((-10, -11, -9), (-9, -3.5, 0))                # loudness (dB) at 800, 3000, 6300 rpm, off / on
SHARE = .30                                            # no order carries more of the A-weighted power (the bare 2nd is the drone)


def hp(c, o): return lambda f: 1 / np.sqrt(1 + (c / np.maximum(f, 1e-3)) ** (2 * o))
def lp(c, o): return lambda f: 1 / np.sqrt(1 + (f / c) ** (2 * o))
def peq(f, c, db, q): return db / (1 + ((f / c - c / np.maximum(f, 1)) * q) ** 2)
def kw(f): return hp(38, 1)(f) ** 2 * (1 + .585 * f ** 4 / (f ** 4 + 1500. ** 4))    # about BS.1770


def aw(f):
    f2 = f * f
    return 1.2589 * (12194 ** 2 * f2 * f2) / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194 ** 2))


def pipe(f):
    """|radiated pressure| per unit of blowdown flow."""
    f = np.maximum(f, 8); w = 2 * np.pi * f; n = len(PIPE)
    M = [np.ones_like(w) + 0j, np.zeros_like(w) + 0j, np.zeros_like(w) + 0j, np.ones_like(w) + 0j]
    for i, e in enumerate(PIPE):
        c = 520 - 100 * i / n; rho = 1.2 * (343 / c) ** 2
        if e[0] == 'helm':
            Z = rho * c / (np.pi * .055 ** 2 / 4); x = f / e[1]; T = (1, 0, 1 / (Z * (.10 + 1j * (x - 1 / x) * 1.2)), 1)
        else:
            S = np.pi * e[2] ** 2 / 4; al = .05 * np.sqrt(f / 100) * (.05 / e[2]) + .10
            if e[0] == 'abs':
                S = np.pi * .06 ** 2 / 4; al = al + e[3] / 8.686 / e[1] * np.minimum(1.6, (f / 1000) ** .9)
            k = w / c - 1j * al; Z = rho * c / S; C, s = np.cos(k * e[1]), np.sin(k * e[1]); T = (C, 1j * Z * s, 1j * s / Z, C)
        M = [M[0] * T[0] + M[1] * T[2], M[0] * T[1] + M[1] * T[3], M[2] * T[0] + M[3] * T[2], M[2] * T[1] + M[3] * T[3]]
    a = PIPE[-1][2] / 2; c = 420; rho = 1.2 * (343 / c) ** 2; ka = np.minimum(w * a / c, 1.5)
    Zr = rho * c / (np.pi * a * a) * (ka * ka / 4 + 1j * .6133 * ka); Zs = 1.3 * rho * c / (np.pi * .05 ** 2 / 4)   # the engine side swallows most of what comes back
    return np.abs(1 / (M[2] * Zr + M[3] + (M[0] * Zr + M[1]) / Zs)) * w


def smooth(L, f, octaves):
    g = np.geomspace(20, 20000, 1200); y = np.interp(g, f, L); n = max(1, int(octaves * 120)); k = np.hanning(2 * n + 1); k /= k.sum()
    y = np.convolve(np.pad(y, n, 'edge'), k, 'valid'); return np.interp(f, g, y, y[0], y[-1])


def minphase(mag):
    n = 2 * (len(mag) - 1); c = irfft(np.log(np.maximum(mag, mag.max() * 1e-5)), n); w = np.zeros(n); w[0] = 1; w[1:n // 2] = 2; w[n // 2] = 1
    return rfft(c * w).imag


def cap(y, k, f, share):
    Y = rfft(y); A = np.abs(Y) ** 2 * aw(np.maximum(f, 1)) ** 2; m = np.round(k * 2).astype(int); P = np.bincount(m, A); g = np.ones(len(P))
    for _ in range(40):
        Q = P * g * g; g = g * np.minimum(1, np.sqrt(share * Q.sum() / np.maximum(Q, 1e-30))) ** .7
    return irfft(Y * g[m], len(y))


def loop(job, seed=5):
    rpm, on = job
    N = 12 if rpm < 1500 else 24 if rpm < 3000 else 48   # cycles: 0.8..2 s, so nothing repeats fast enough to hear
    n4 = int(round(N * 120 * OUT / rpm)); n = n4 * 4; rpm = N * 120 * OUT / n4
    f = rfftfreq(n, 1 / SR); u = np.clip((rpm - 700) / 5800, 0, 1); rs = np.random.RandomState(seed); cyc = n / N; x = np.zeros(n)
    rise = .00030 if on else .0011; fall = min(.0045, .30 * 60 / rpm) * (1 if on else .8); L = int(min(cyc, .05 * SR)); s = np.arange(L) / SR
    p = (1 - np.exp(-s / rise)) * np.exp(-s / fall); env = np.zeros(n); slow = 0
    for k in range(4 * N):
        slow = .8 * slow + .6 * rs.randn(); a = CYL[[0, 2, 3, 1][k % 4]] * (1 + JITTER * (1.4 if rpm < 1200 else 1) * .7 * (rs.randn() * .7 + slow * .7))
        at = k * cyc / 4 + rs.randn() * .0012 * cyc * JITTER / .05 + (.0006 * SR * (1 - CYL[k % 4])); i = int(at); fr = at - i; idx = (i + np.arange(L)) % n
        np.add.at(x, idx, a * (1 - fr) * p); np.add.at(x, (idx + 1) % n, a * fr * p); np.add.at(env, idx, a * np.exp(-s / (fall * 1.3)))
    k = f * 60 / rpm   # order of every bin
    Hd = smooth(20 * np.log10(pipe(f) + 1e-12), f, .06); B = smooth(Hd, f, 1.6); dB = B * .35 + (Hd - B) * RESONANCE / (1 + (f / 1300) ** 2)
    lo, hi = BRIGHT[on]; dB = dB - 10 * np.log10(1 + (f / (lo * (hi / lo) ** u)) ** 3.2)
    for q in EQ:
        dB = dB + peq(f, *q)
    od = np.interp(np.log(np.maximum(k, .5)), np.log(ORDERS), ORDER_DB); dB = dB + od
    dB = dB - np.where(k < 3, np.interp(rpm, [700, 1500, 2500, 4500, 6500], [0, 1, 3, 4, 6]), 0)
    X = rfft(x - x.mean()) * 10 ** (dB / 20); X = X * np.exp(1j * (minphase(10 ** (dB / 20)) - 2 * np.pi * .0022 * np.minimum(k, 30) ** 2 / 2)); y = irfft(X, n)
    w = rs.randn(n); w = irfft(rfft(w) * hp(260, 1)(f) * lp(5200, 2)(f) * 10 ** ((dB - od * .6) / 20), n) * (.08 + env / env.max()) ** 1.0
    y /= y.std(); w /= w.std(); y = y + w * NOISE[on] * (.6 if rpm < 1200 else 1) * (.7 + .6 * u)
    d = DRIVE * (1.0 if on else .5) * (.7 + .5 * u); y = y / y.std(); y = np.tanh(y * d + .12 * d) / max(d, .3); y -= y.mean()   # even harmonics from the bias
    y = irfft(rfft(y) * (hp(85, 2)(f) * lp(4700, 5)(f)), n); y = cap(y, k, f, SHARE)
    z = irfft(rfft(y) * kw(f), n); y = y / z.std() * 10 ** (np.interp(rpm, [800, 3000, 6300], LEVEL[on]) / 20) * .46
    return irfft(rfft(y)[:n4 // 2 + 1], n4) / 4, rpm


def thumps(seed=9):
    """Short pulse groups through the same pipe, 3..5 ms onsets (a sharper one is heard as '탁')."""
    n = int(.34 * SR) // 4 * 4; f = rfftfreq(n, 1 / SR); t = np.arange(n) / SR; rs = np.random.RandomState(seed); o = []
    Hd = smooth(20 * np.log10(pipe(f) + 1e-12), f, .06); dB = (Hd - smooth(Hd, f, 1.6)) * RESONANCE / (1 + (f / 1300) ** 2)
    for _ in range(2):
        x = np.zeros(n); at = .004
        for j in range(3):
            a = (1, .6, .35)[j] * (1 + .2 * rs.randn()); s = t - at
            x += a * np.where(s > 0, (1 - np.exp(-np.maximum(s, 0) / .0011)) * np.exp(-np.maximum(s, 0) / .006), 0); at += .020
        w = rs.randn(n) * np.convolve(x, np.ones(60) / 60, 'same'); x = x - x.mean()
        y = irfft((rfft(x) + rfft(w) * .18 * (f > 200)) * 10 ** (dB / 20) * hp(100, 2)(f) * lp(900, 1.5)(f), n); y *= np.minimum(1, t / .003) * np.clip((.33 - t) / .06, 0, 1)
        y = np.tanh(y / np.abs(y).max() * 1.6); m = y / np.abs(y).max() * .95; o.append(irfft(rfft(m)[:n // 8 + 1], n // 4) / 4)
    return o


def main():
    dst = Path(sys.argv[1]); dst.mkdir(parents=True, exist_ok=True); lines = {}; sha = []

    def put(name, y):
        b = (np.clip(y, -1, 1) * 32767).astype('<i2').tobytes(); (dst / name).write_bytes(b); sha.append(f"{name}.sha256={hashlib.sha256(b).hexdigest()}")
    jobs = [(r, on) for on in (0, 1) for r in RPM]
    with ProcessPoolExecutor(6) as ex:
        for (_, on), (y, r) in zip(jobs, ex.map(loop, jobs)):
            load = ('off', 'on')[on]; name = f"{ID}_{round(r)}_{load}.pcm"; put(name, y / GAIN); lines.setdefault(load, []).append(f"{name}:{r:.6f}:{r:.6f}")
    for i, y in enumerate(thumps()):
        name = f"{ID}_thump{i}.pcm"; put(name, y); lines.setdefault('thump', []).append(f"{name}:1000:{i + 1}")   # rpm and band: unused, the format's
    text = "# scripts/exhaust_loop_pack.py: computed from pulses, no recording\nversion=1\nrate=11025\n" + "".join(f"{ID}.{k}={','.join(v)}\n" for k, v in lines.items()) + "\n".join(sha) + "\n"
    (dst / "bank.properties").write_text(text, encoding="ascii", newline="\n")
    print(len(sha), "files,", sum(p.stat().st_size for p in dst.iterdir()), "bytes")


if __name__ == "__main__":
    main()
