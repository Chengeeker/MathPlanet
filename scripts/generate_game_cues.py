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
            elif voice == "skin":
                # Fast tension drop with two differently damped membrane modes.
                v += .47 * math.sin(1.59 * phase) * math.exp(-4.6 * t)
                v += .31 * math.sin(2.14 * phase) * math.exp(-7.2 * t)
                env *= math.exp(-2.4 * t)
            elif voice == "tin":
                # A short metallic rim, with no long, bright sustained tone.
                v += .59 * math.sin(2.63 * phase) * math.exp(-4 * t)
                v += .26 * math.sin(4.12 * phase) * math.exp(-9 * t)
                env *= math.exp(-3.6 * t)
            elif voice == "string":
                v += .49 * math.sin(2.006 * phase) * math.exp(-5 * t)
                v += .27 * math.sin(3.021 * phase) * math.exp(-8 * t)
                v += .19 * math.sin(5.077 * phase) * math.exp(-11 * t)
                env *= math.exp(-2.6 * t)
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
    sound("swing", sweep(0, 109, 730, 3450, .92), sweep(32, 84, 490, 265, .30, "flute"),
          sweep(41, 49, 3650, 730, .45, "sand"))
    sound("clash", tone(0, 135, 186, 1., "skin", 125), tone(7, 78, 494, .45, "block"),
          sweep(0, 67, 3160, 570, .81, "sand"), tone(27, 68, 295, .34, "block"))
    sound("knockout", tone(0, 147, 267, .81, "block", 169), *knocks([57, 112], 177, 79),
          sweep(8, 203, 2630, 304, .56), tone(98, 142, 672, .26, "string", 586))
    # Creature vocalisations, paws, magic, shield and capture.
    sound("chirp", sweep(0, 110, 490, 775, 1., "reed"), sweep(86, 137, 720, 985, .67, "flute"))
    sound("swipe", sweep(0, 147, 900, 5150), sweep(46, 104, 670, 180, .36, "flute"))
    sound("parry", tone(0, 185, 605), tone(7, 121, 915, .43), *knocks([0], 255))
    sound("pet_magic", sweep(0, 208, 340, 810, .72, "reed"), *notes([70, 123], [880, 1175]))
    sound("pet_guard", tone(0, 174, 288, 1., "skin", 188), tone(2, 205, 750, .56, "tin"),
          tone(19, 109, 1102, .21, "tin"), sweep(0, 64, 2770, 981, .63, "sand"))
    # The strike is the same strength for both actors, but each element has its own material.
    sound("pet_hit", tone(0, 117, 308, .82, "block", 209), sweep(0, 74, 2280, 470, .51, "sand"),
          sweep(19, 88, 1450, 3860, .405), tone(39, 85, 546, .29, "string"))
    sound("pet_water", sweep(0, 154, 2010, 388, .8), tone(0, 105, 261, .84, "skin", 128),
          sweep(9, 88, 374, 877, .48, "flute"), sweep(46, 124, 549, 1100, .34, "flute"))
    sound("pet_fire", tone(0, 128, 221, .90, "skin", 97), sweep(0, 171, 890, 2150, .81),
          *[sweep(t, 34, 3550, 801, .60, "sand") for t in (4, 36, 57, 87, 122)])
    sound("pet_rock", tone(0, 142, 178, 1., "skin", 85), *knocks([1, 45, 82], 264, 102),
          sweep(0, 123, 2680, 501, .83, "sand"))
    sound("pet_spark", tone(0, 106, 320, .81, "block", 175), sweep(2, 75, 1478, 213, .59, "reed"),
          *[sweep(t, 37, 4780, 788, .69, "sand") for t in (0, 25, 51, 81)],
          sweep(58, 68, 360, 1323, .30, "flute"))
    sound("pet_wind", sweep(0, 125, 3310, 512, .91), sweep(6, 145, 835, 355, .45, "flute"),
          sweep(39, 142, 611, 2630, .49), tone(1, 79, 380, .73, "skin", 256))
    sound("friend", sweep(0, 147, 970, 410, .63, "flute"), *notes([91, 167], [659, 988], 206))
    sound("evolve", *notes([0, 55, 110, 180, 233], [392, 494, 587, 784, 988], 233),
          sweep(12, 235, 300, 900, .38, "flute"))
    # A bundled resource, carpentry, marching, a short horn and cannon.
    sound("harvest", *knocks([0, 54], 344), tone(92, 167, 740, .83))
    sound("build", *knocks([0, 71, 157], 247), tone(164, 133, 622, .52))
    sound("march", *knocks([0, 89], 160, 141), sweep(85, 90, 2600, 650, .51, "sand"))
    sound("sail", *notes([0, 89], [330, 494], 231, "reed"), sweep(0, 350, 760, 3100, .22))
    sound("volley", tone(0, 148, 265, .92, "string", 159), sweep(0, 146, 3420, 458, .61),
          tone(4, 129, 152, .71, "skin", 83), sweep(7, 75, 2213, 398, .52, "sand"))
    sound("splash", tone(0, 107, 204, .87, "skin", 114), *knocks([4], 385, 87),
          *[sweep(t, 86, 289 + t * 3, 559 + t * 5, .33, "flute") for t in (12, 46, 101)],
          sweep(4, 222, 2940, 512, .74))
    # Card battle. Liquid, armour, spell, bowstring, stone tower.
    sound("drop", sweep(0, 100, 370, 920, .91, "flute"), sweep(91, 127, 570, 1245, .75, "flute"))
    sound("deploy", *knocks([0, 80], 213, 150), tone(22, 179, 770, .45))
    sound("spell", sweep(0, 237, 950, 2450), sweep(0, 204, 827, 254, .9, "reed"),
          tone(118, 185, 144, .83, "block"))
    sound("bow", sweep(1, 96, 860, 332, .53, "string"), sweep(4, 139, 4100, 510, .51),
          tone(0, 104, 408, .86, "string", 381))
    sound("cannon", tone(1, 212, 164, .98, "skin", 68), tone(0, 107, 370, .48, "block", 246),
          sweep(0, 137, 3890, 346, .72, "sand"), sweep(4, 175, 1230, 254, .68))
    sound("wall", *knocks([0, 69], 126, 175), sweep(0, 196, 1880, 356, .81),
          *[sweep(i, 65, 3478, 564, .62, "sand") for i in (0, 59, 89)], tone(0, 206, 184, .78, "skin", 92))
    sound("steel", tone(0, 120, 329, .86, "block", 253), tone(0, 169, 882, .49, "tin"),
          sweep(0, 99, 3450, 676, .82, "sand"), tone(17, 86, 1461, .25, "tin"))
    sound("rout", sweep(0, 179, 1780, 324, .59), tone(1, 139, 292, .61, "tin", 178),
          tone(59, 132, 147, .87, "skin", 88), sweep(78, 93, 2435, 551, .54, "sand"))
    # Paper cards, board footsteps, cash drawer, coins moving between players.
    sound("deal", *[sweep(t, 88, 4300, 1140) for t in (0, 60, 120)], tone(143, 130, 710, .58))
    sound("card", sweep(0, 77, 1500, 5270), tone(33, 70, 426, .46, "block"))
    sound("depart", sweep(0, 111, 2260, 4580, .45), tone(2, 129, 327, .81, "string", 508),
          tone(28, 83, 734, .37, "string"))
    sound("step", *knocks([0], 340, 80), sweep(0, 61, 2150, 584, .59, "sand"),
          tone(18, 53, 522, .29, "block", 432))
    sound("land", tone(0, 144, 238, 1., "skin", 144), *knocks([9], 423, 93),
          sweep(0, 83, 2150, 555, .61, "sand"), tone(26, 103, 659, .48, "string"))
    sound("till", *knocks([0, 47], 280), *notes([64, 85], [784, 1047], 275))
    sound("rent", *notes([0, 57, 110], [1175, 988, 784]), *knocks([145], 280))
    sound("store", *knocks([0, 53], 260), *notes([68, 140], [660, 880], 185, "reed"))
    # Lantern defence. Glass crystals and different projectile materials.
    sound("crystal", *notes([0, 55, 122], [523, 784, 1047], 211))
    sound("tower", *knocks([0, 41, 88], 205, 140), tone(93, 115, 587, .67))
    sound("upgrade", *notes([0, 70, 137], [587, 740, 1175], 205), sweep(0, 122, 700, 2300, .38))
    sound("wave", *notes([0, 91, 192], [330, 392, 494], 144, "reed"), *knocks([0, 180], 130))
    # Travel and impact form one short effect, so a second tower cannot orphan the landing.
    sound("bolt", tone(0, 84, 591, .48, "string", 423), sweep(0, 76, 2750, 731, .51),
          *knocks([40], 310, 83), sweep(39, 60, 2300, 499, .68, "sand"))
    sound("ice", tone(0, 152, 1047, .76), tone(36, 141, 1568, .53), tone(43, 91, 479, .54, "block"),
          sweep(1, 119, 2710, 1501, .36))
    sound("burst", sweep(0, 93, 811, 1840, .46), tone(35, 163, 244, .92, "skin", 78),
          sweep(38, 165, 2590, 275, .93, "sand"), sweep(47, 161, 1190, 261, .68))
    sound("gust", sweep(0, 186, 645, 2930, .61), sweep(16, 173, 1570, 398, .72),
          sweep(9, 137, 469, 952, .31, "flute"), tone(41, 138, 240, .81, "skin", 112))
    sound("prism", sweep(0, 127, 1517, 305, .59, "flute"), tone(27, 127, 659, .60, "tin"),
          sweep(18, 130, 3592, 618, .43), tone(41, 137, 327, .88, "string", 164))
    sound("arc", sweep(0, 98, 754, 122, .57, "reed"), tone(29, 115, 367, .86, "tin", 208),
          *[sweep(t, 49, 4160, 410, .73, "sand") for t in (0, 27, 44, 74, 93)])
    sound("lamp", *notes([0, 125], [392, 294], 192, "flute"), tone(0, 176, 523, .34))
    sound("clear", *knocks([0, 41], 294, 88), sweep(0, 129, 2300, 500, .58, "sand"),
          tone(73, 150, 988, .64))
