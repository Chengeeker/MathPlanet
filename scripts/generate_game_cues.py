#!/usr/bin/env python3
"""Render the short, original game effects. No samples, network or third-party packages."""
import math
import random
import struct
import wave
from pathlib import Path

RAW = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
RATE = 48000


def sound(name, *layers):
    """Mix envelopes locally. All times below are in milliseconds."""
    rng = random.Random("maths/" + name)
    buf = [0.] * RATE
    end = 0
    for delay, duration, frequency, finish, gain, voice in layers:
        count = round(duration * RATE / 1000)
        offset = round(delay * RATE / 1000)
        end = max(end, offset + count)
        phase = low = air = 0.
        for n in range(count):
            t = n / count
            hz = frequency * (finish / frequency) ** t
            phase += math.tau * hz / RATE
            attack = min(1., t * (7 if voice in ("flute", "air") else 52))
            env = attack * math.sin(math.pi * .5 * (1 - t)) ** 2
            v = math.sin(phase)
            if voice == "block":
                v += .52 * math.sin(2.73 * phase) + .18 * math.sin(4.19 * phase)
                env *= math.exp(-3 * t)
            elif voice == "bell":
                v += .35 * math.sin(2.003 * phase) + .19 * math.sin(3.78 * phase)
                env *= math.exp(-2.1 * t)
            elif voice == "reed":
                v += .24 * math.sin(2 * phase) + .13 * math.sin(3 * phase)
            elif voice in ("air", "sand"):
                # Two one-pole filters make a moving band for sails, paper and footsteps.
                r = rng.uniform(-1, 1)
                low += min(.93, math.tau * hz / RATE) * (r - low)
                air += min(.54, math.tau * hz * .27 / RATE) * (low - air)
                v = 3 * (low - air)
                if voice == "sand":
                    env *= math.exp(-4 * t)
            buf[offset + n] += gain * env * v
    out = buf[:end]
    scale = min(23000 / max(map(abs, out)), 4300 / math.sqrt(sum(v * v for v in out) / end))
    samples = [round(x * scale) for x in out]
    with wave.open(str(RAW / ("cue_" + name + ".wav")), "wb") as track:
        track.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
        track.writeframes(struct.pack("<%dh" % end, *samples))


def tone(start, length, hz, amp=1., voice="bell", to=None):
    return start, length, hz, to or hz, amp, voice


def sweep(start, length, hz, to, amp=1., voice="air"):
    return tone(start, length, hz, amp, voice, to)


def knocks(times, hz=330, length=105):
    return [tone(t, length, hz * (1 + .08 * (i % 2)), 1 - i * .14, "block", hz * .91)
            for i, t in enumerate(times)]


def notes(times, pitches, length=165, voice="bell"):
    return [tone(t, length, f, .83, voice) for t, f in zip(times, pitches, strict=True)]


if __name__ == "__main__":
    # Wooden chess pieces, brass coins, and an ascending merge.
    sound("coin", *notes([0, 68], [988, 1480]), tone(4, 80, 494, .55, "block"))
    sound("place", *knocks([0, 45], 375, 92), sweep(0, 68, 3200, 880, .32, "sand"))
    sound("promote", *notes([0, 62, 129, 193], [440, 554, 659, 880], 220), *knocks([0], 241))
    sound("refresh", *[sweep(t, 62, 1100, 4700, 1., "sand") for t in (0, 39, 79)],
          tone(89, 83, 510, .26, "block"))
    sound("clash", *knocks([0], 178, 123), tone(13, 86, 466, .6, "block"),
          sweep(0, 80, 2600, 620, .65, "sand"))
    # Creature vocalisations, paws, magic, shield and capture.
    sound("chirp", sweep(0, 110, 490, 775, 1., "reed"), sweep(86, 137, 720, 985, .67, "flute"))
    sound("swipe", sweep(0, 147, 900, 5150), sweep(46, 104, 670, 180, .36, "flute"))
    sound("parry", tone(0, 185, 605), tone(7, 121, 915, .43), *knocks([0], 255))
    sound("pet_magic", sweep(0, 208, 340, 810, .72, "reed"), *notes([70, 123], [880, 1175]))
    sound("pet_hit", tone(0, 92, 294, .86, "block", 155), sweep(0, 70, 2170, 550, .49, "sand"))
    sound("friend", sweep(0, 147, 970, 410, .63, "flute"), *notes([91, 167], [659, 988], 206))
    sound("evolve", *notes([0, 55, 110, 180, 233], [392, 494, 587, 784, 988], 233),
          sweep(12, 235, 300, 900, .38, "flute"))
    # A bundled resource, carpentry, marching, a short horn and cannon.
    sound("harvest", *knocks([0, 54], 344), tone(92, 167, 740, .83))
    sound("build", *knocks([0, 71, 157], 247), tone(164, 133, 622, .52))
    sound("march", *knocks([0, 89], 160, 141), sweep(85, 90, 2600, 650, .51, "sand"))
    sound("sail", *notes([0, 89], [330, 494], 231, "reed"), sweep(0, 350, 760, 3100, .22))
    sound("volley", sweep(0, 175, 210, 68, .9, "reed"), sweep(0, 120, 2200, 310, .85, "sand"))
    sound("splash", *[sweep(t, 84, 320 + t * 3, 600 + t * 6, .33, "flute") for t in (0, 33, 89)],
          sweep(0, 204, 3100, 540))
    # Card battle. Liquid, armour, spell, bowstring, stone tower.
    sound("drop", sweep(0, 100, 370, 920, .91, "flute"), sweep(91, 127, 570, 1245, .75, "flute"))
    sound("deploy", *knocks([0, 80], 213, 150), tone(22, 179, 770, .45))
    sound("spell", sweep(0, 237, 950, 2450), sweep(0, 204, 827, 254, .9, "reed"),
          tone(118, 185, 144, .83, "block"))
    sound("bow", sweep(0, 103, 880, 235, .78, "reed"), sweep(14, 142, 3900, 610, .54))
    sound("wall", *knocks([0, 62], 117, 186), sweep(0, 157, 1440, 285, .87, "sand"))
    sound("steel", *knocks([0], 290, 106), tone(0, 130, 840, .49),
          sweep(0, 95, 2800, 540, .69, "sand"))
    # Paper cards, board footsteps, cash drawer, coins moving between players.
    sound("deal", *[sweep(t, 88, 4300, 1140) for t in (0, 60, 120)], tone(143, 130, 710, .58))
    sound("card", sweep(0, 77, 1500, 5270), tone(33, 70, 426, .46, "block"))
    sound("step", *knocks([0], 486, 76), sweep(0, 70, 2000, 660, .44, "sand"))
    sound("till", *knocks([0, 47], 280), *notes([64, 85], [784, 1047], 275))
    sound("rent", *notes([0, 57, 110], [1175, 988, 784]), *knocks([145], 280))
    sound("store", *knocks([0, 53], 260), *notes([68, 140], [660, 880], 185, "reed"))
    # Lantern defence. Glass crystals and different projectile materials.
    sound("crystal", *notes([0, 55, 122], [523, 784, 1047], 211))
    sound("tower", *knocks([0, 41, 88], 205, 140), tone(93, 115, 587, .67))
    sound("upgrade", *notes([0, 70, 137], [587, 740, 1175], 205), sweep(0, 122, 700, 2300, .38))
    sound("wave", *notes([0, 91, 192], [330, 392, 494], 144, "reed"), *knocks([0, 180], 130))
    sound("bolt", sweep(0, 83, 612, 175, 1., "flute"), sweep(0, 80, 1770, 580, .35, "sand"))
    sound("ice", *notes([0, 37], [1175, 1568], 125), sweep(0, 120, 2810, 1510, .33))
    sound("burst", sweep(0, 164, 257, 86, .91, "reed"), sweep(0, 167, 1810, 328, .8, "sand"))
    sound("lamp", *notes([0, 125], [392, 294], 192, "flute"), tone(0, 176, 523, .34))
    sound("clear", *knocks([0, 41], 294, 88), sweep(0, 129, 2300, 500, .58, "sand"),
          tone(73, 150, 988, .64))
