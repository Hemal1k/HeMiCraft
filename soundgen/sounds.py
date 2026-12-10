"""Makes the machine loops in src/main/resources/assets/hemicraft/sounds. Needs numpy and soundfile.

Every part of a loop repeats exactly in its length, so the end joins the beginning without a click.
"""
from pathlib import Path

import numpy as np
import soundfile

RATE = 32000
OUT = Path(__file__).parent.parent / "src/main/resources/assets/hemicraft/sounds"
rng = np.random.default_rng(12)


def tone(seconds, hertz, phase=0.0):
    t = np.arange(int(RATE * seconds)) / RATE
    return np.sin(2 * np.pi * round(hertz * seconds) / seconds * t + phase)


def noise(seconds, low, high, slope=1.0):
    """Noise between two frequencies, quieter towards the high ones; periodic because it is made of whole waves."""
    size = int(RATE * seconds)
    frequency = np.fft.rfftfreq(size, 1 / RATE)
    level = np.zeros_like(frequency)
    band = (frequency >= low) & (frequency <= high)
    level[band] = (low / frequency[band]) ** slope
    wave = np.fft.irfft(level * np.exp(2j * np.pi * rng.random(frequency.size)), size)
    return wave / np.abs(wave).max()


def hits(seconds, times, length, make):
    """Short sounds at the given times; those near the end go on at the beginning."""
    wave = np.zeros(int(RATE * seconds))
    for time in times:
        t = np.arange(int(RATE * length)) / RATE
        at = (int(time * RATE) + np.arange(t.size)) % wave.size
        np.add.at(wave, at, make(t))
    return wave


def write(name, wave, peak):
    OUT.mkdir(parents=True, exist_ok=True)
    wave = wave - wave.mean()
    soundfile.write(OUT / f"{name}.ogg", (wave / np.abs(wave).max() * peak).astype(np.float32), RATE, format="OGG", subtype="VORBIS")


def thump(pitch, decay):
    return lambda t: np.sin(2 * np.pi * pitch * t * (1 + 0.8 * np.exp(-t * 40))) * np.exp(-t * decay) * np.minimum(1, t * 400)


# a transformer: mains hum with a slow swell
hum = sum(tone(4, f, i) * a for i, (f, a) in enumerate([(50, .5), (100, 1), (150, .25), (200, .45), (300, .2), (400, .1)]))
write("machine_hum", hum * (1 + .12 * tone(4, .5)) + noise(4, 200, 2500) * .25, .55)

# rollers crushing gravel over the hum of a motor
wobble = 1 + .35 * tone(4, 3) + .2 * tone(4, 7.5, 1)
crumbs = hits(4, rng.random(70) * 4, .05, lambda t: rng.normal(size=t.size) * np.exp(-t * 130) * rng.uniform(.2, .7))
crumbs = np.real(np.fft.ifft(np.fft.fft(crumbs) * (np.abs(np.fft.fftfreq(crumbs.size, 1 / RATE)) < 3000)))
write("machine_grind", noise(4, 90, 1800, .8) * wobble + tone(4, 62) * .35 + tone(4, 124) * .2 + crumbs * .7, .6)

# a burner: low roar with crackles
crackle = hits(4, rng.random(26) * 4, .03, lambda t: rng.normal(size=t.size) * np.exp(-t * 260) * rng.uniform(.1, .5))
write("machine_burn", noise(4, 45, 900, 1.1) * (1 + .25 * tone(4, 1.25) + .15 * tone(4, 2.75, 2)) + crackle, .6)

# a slow piston: push and return
beat = hits(3, np.arange(0, 3, .5), .3, thump(58, 16)) + hits(3, np.arange(.22, 3, .5), .2, thump(88, 28)) * .5
hiss = hits(3, np.arange(.25, 3, .5), .22, lambda t: rng.normal(size=t.size) * np.exp(-t * 22) * np.minimum(1, t * 60) * .05)
write("machine_piston", beat + hiss + noise(3, 60, 500) * .12, .7)

# a reactor: deep beating tones and a few counter clicks
core = tone(6, 41) + tone(6, 41.5) + .5 * tone(6, 82.5) + .25 * tone(6, 123) + noise(6, 60, 700) * .3
clicks = hits(6, rng.random(22) * 6, .006, lambda t: np.sign(np.sin(2 * np.pi * 1900 * t)) * np.exp(-t * 900) * .7)
write("machine_reactor", core + clicks, .6)
