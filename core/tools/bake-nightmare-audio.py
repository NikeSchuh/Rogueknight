"""Generate T129's original PCM one-shots. No recordings or dependencies."""
from __future__ import annotations

import math
from pathlib import Path
import random
import struct
import wave

RATE = 22050
TAU = 2 * math.pi
OUT = Path(__file__).resolve().parents[1] / 'src/main/resources/cinematics/nightmare'


def smooth(unit: float) -> float:
    x = max(0.0, min(1.0, unit))
    return x * x * (3 - 2 * x)


def breath() -> list[float]:
    """Shape soft forward exhalation, then reverse the resulting signal."""
    count = RATE
    rng = random.Random(12958)
    smooth_noise = rumble = 0.0
    history = [(0.0, 0.0)] * 3
    # Resonance bands approximate an airy, unvoiced mouth opening.
    formants = [(660, .84, .57), (1375, .76, .28), (2410, .66, .15)]
    coeffs = [
        (2 * decay * math.cos(TAU * pitch / RATE), -(decay ** 2), 1 - decay, weight)
        for pitch, decay, weight in formants
    ]
    forward = []
    for frame in range(count):
        t = frame / RATE
        raw = rng.uniform(-1, 1)
        smooth_noise += .56 * (raw - smooth_noise)
        rumble += .035 * (smooth_noise - rumble)
        exciter = smooth_noise - rumble
        voiced = 0.0
        for i, (a, b, injection, weight) in enumerate(coeffs):
            last, older = history[i]
            resonant = exciter * injection + a * last + b * older
            history[i] = resonant, last
            voiced += weight * resonant
        exhale = smooth(t / .035) * math.exp(-t * 4.7) * smooth(((count - frame - 1) / RATE) / .16)
        flutter = .88 + .08 * math.sin(TAU * 6.1 * t) + .04 * math.sin(TAU * 11.6 * t)
        forward.append(exhale * flutter * (.76 * voiced + .24 * exciter))
    return forward[::-1]


def toll(length: float, cut: bool) -> list[float]:
    """Strike one dark bell. The second version gates the ringing at the edit."""
    # The low body, minor-third ring and inharmonic strike describe a single bell.
    modes = [
        (123.55, .28, .2, .70),
        (247.00, 1.00, 0.0, .52),
        (294.28, .45, .5, .60),
        (493.64, .25, .6, .36),
        (594.00, .33, .3, .25),
        (735.88, .22, .1, .17),
        (1037.46, .10, .6, .095),
        (1523.18, .07, .8, .055),
        (1831.58, .04, 1.2, .04),
    ]
    rng = random.Random(129474 if cut else 129326)
    count = round(RATE * length)
    result = []
    for frame in range(count):
        t = frame / RATE
        metal = sum(weight * math.exp(-t / sustain) * math.sin(TAU * pitch * t + phase)
                    for pitch, weight, phase, sustain in modes)
        # A soft mallet contact gives an exact onset without burying the ring in noise.
        contact = .1 * rng.uniform(-1, 1) * math.exp(-t / .011)
        attack = smooth(t / .004)
        release = smooth(((count - frame - 1) / RATE) / (.008 if cut else .24))
        result.append((metal + contact) * attack * release)
    return result


def pcm(name: str, samples: list[float], peak: float) -> None:
    scale = peak * 32767 / max(map(abs, samples))
    quantized = [round(s * scale) for s in samples]
    with wave.open(str(OUT / name), 'wb') as sound:
        sound.setparams((1, 2, RATE, 0, 'NONE', 'not compressed'))
        sound.writeframes(struct.pack(f'<{len(quantized)}h', *quantized))


if __name__ == '__main__':
    OUT.mkdir(parents=True, exist_ok=True)
    pcm('dream-breath-reversed.wav', breath(), .33)
    pcm('dream-bell-first.wav', toll(1.62, False), .62)
    pcm('dream-bell-cut.wav', toll(1.15, True), .62)
