#!/usr/bin/env python3
"""Writes assets/practice/numbers.txt: the items of "Numeri al volo" that have a recording.

The drill can make up any number, but a recording must exist beforehand. So this file holds a fixed set,
and the app draws from it when the recorded voices are on the phone. One item a line:

    kind|levels|value|what is said

levels are the first letters of NumberLevel (E, M, H). NumbersTest holds every line to what the app would
say for that value. Run again after a change here, then render the voices.
"""
import random
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/practice/numbers.txt"
UNITS = ("zero uno due tre quattro cinque sei sette otto nove dieci undici dodici tredici quattordici quindici "
         "sedici diciassette diciotto diciannove").split()
TENS = "- - venti trenta quaranta cinquanta sessanta settanta ottanta novanta".split()
MONTHS = "gennaio febbraio marzo aprile maggio giugno luglio agosto settembre ottobre novembre dicembre".split()
DAYS = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
CENTS = [5, 10, 20, 25, 30, 40, 50, 60, 70, 75, 80, 90, 95, 99]


def upto99(n):
    if n < 20:
        return UNITS[n]
    ten, unit = TENS[n // 10], n % 10
    if unit == 0:
        return ten
    if unit in (1, 8):
        return ten[:-1] + UNITS[unit]
    return ten + ("tré" if unit == 3 else UNITS[unit])


def upto999(n):
    head = {0: "", 1: "cento"}.get(n // 100, UNITS[n // 100] + "cento")
    if n % 100 == 0:
        return head
    tail = upto99(n % 100)
    return (head[:-1] if head and tail.startswith("ott") else head) + tail


def short(w):
    return w[:-1] if w.endswith("uno") and w != "uno" and not w.endswith("centouno") else w


def words(n):
    if n == 0:
        return "zero"
    parts = []
    if n >= 1_000_000:
        m = n // 1_000_000
        parts.append("un milione" if m == 1 else short(upto999(m)) + " milioni")
    n %= 1_000_000
    if n:
        t = n // 1000
        head = "" if t == 0 else "mille" if t == 1 else short(upto999(t)) + "mila"
        parts.append(head + (upto999(n % 1000) if n % 1000 else ""))
    return " ".join(parts)


def hour(h):
    return "l'una" if h == 1 else "le " + words(h)


def main():
    rnd = random.Random(1861)
    lines = []

    def add(kind, levels, value, said):
        lines.append(f"{kind}|{levels}|{value}|{said}")

    big = set()
    while len(big) < 90:
        big.add(rnd.choice([rnd.randrange(1000, 100_000), rnd.randrange(100, 1000) * 1000 + rnd.choice([0, rnd.randrange(1000)]),
                            rnd.randrange(1, 10) * 1_000_000 + rnd.randrange(0, 10) * 100_000]))
    for n in range(101):
        add("NUMBER", "EM" if 11 <= n < 100 else "E", n, words(n))
    for n in sorted(rnd.sample(range(101, 2001), 90)):
        add("NUMBER", "M", n, words(n))
    for n in sorted(big):
        add("NUMBER", "H", n, words(n))

    prices = {}
    for levels, top, count in (("EM", 21, 110), ("M", 100, 80), ("H", 2000, 60)):
        while count:
            p = (rnd.randrange(1, top), 0 if rnd.randrange(4) == 0 else rnd.choice(CENTS))
            if p not in prices:
                prices[p] = levels
                count -= 1
    for (e, c), levels in sorted(prices.items()):
        euros = "un euro" if e == 1 else words(e) + " euro"
        add("PRICE", levels, f"{e}.{c:02d}", euros + (f" e {words(c)}" if c else ""))

    for h in range(1, 13):
        for m in range(0, 60, 5):
            levels = "EMH" if m % 15 == 0 else "MH"
            if m > 30:
                base, tail = h % 12 + 1, " meno " + ("un quarto" if m == 45 else words(60 - m))
            else:
                base, tail = h, {0: "", 15: " e un quarto", 30: " e mezza"}.get(m, " e " + words(m))
            add("TIME", levels, f"{h}:{m:02d}", hour(base) + tail)
            if base == 12 and m % 15 == 0:
                add("TIME", levels, f"{h}:{m:02d}", "mezzogiorno" + tail)
    for h, m in sorted(rnd.sample([(h, m) for h in range(13, 24) for m in range(5, 60, 5)], 70)):
        add("TIME", "MH", f"{h}:{m:02d}", f"alle {words(h)} e {words(m)}")

    dates = {(1, m) for m in range(12)}
    while len(dates) < 90:
        m = rnd.randrange(12)
        dates.add((rnd.randrange(1, DAYS[m] + 1), m))
    for d, m in sorted(dates, key=lambda x: (x[1], x[0])):
        add("DATE", "MH", f"{d}/{m + 1}", ("l'" if d in (8, 11) else "il ") + ("primo" if d == 1 else words(d)) + " " + MONTHS[m])
    for y in sorted(rnd.sample(range(1800, 2041), 80)):
        add("YEAR", "H", y, "nel " + words(y))
    for _ in range(60):
        prefix, a, b, last = f"3{rnd.randrange(20, 100)}", rnd.randrange(10, 100), rnd.randrange(10, 100), rnd.randrange(100, 1000)
        add("PHONE", "H", f"{prefix} {a} {b} {last}", " ".join(words(int(d)) for d in prefix) + f", {words(a)}, {words(b)}, {words(last)}")

    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(len(lines), "items")


if __name__ == "__main__":
    main()
