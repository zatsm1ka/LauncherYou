"""Собирает готовые значки из набора Lawnicons (Apache License 2.0) в один сжатый файл.

    python3 tools/signs/make.py ПУТЬ_К_LAWNICONS      (нужен pip install svgelements)

Строки файла: «имя \\t линии», потом пустая строка и «пакет[/экран] \\t номер значка».
Линии: f - заливка (e - через одну), s12 - обводка толщиной 12, дальше путь в десятых долях от поля 192 на 192.
"""
import collections
import gzip
import pathlib
import re
import sys

from svgelements import SVG, Arc, Close, CubicBezier, Line, Move, Path, QuadraticBezier, Shape

here = pathlib.Path(__file__).parent
src = pathlib.Path(sys.argv[1])
WHOLE = ("com.google.", "com.android.", "com.miui.", "com.xiaomi.", "com.mi.", "com.sec.", "com.samsung.", "com.transsion.", "com.huawei.", "com.oplus.", "com.coloros.", "com.heytap.",
         "com.vivo.", "com.realme.", "com.oneplus.", "com.motorola.", "ru.", "ua.", "com.ua.", "com.yandex.", "by.", "kz.", "com.microsoft.", "com.facebook.", "com.adobe.")
popular = set(" ".join(x for x in (here / "popular.txt").read_text().splitlines() if not x.startswith("#")).split())

items = re.findall(r'<item\s+component="ComponentInfo\{([^/}]+)/([^}]+)\}"\s+drawable="([^"]+)"', (src / "app/assets/appfilter.xml").read_text(encoding="utf-8"))
packs = collections.defaultdict(list)
for pack, screen, name in items:
    if (pack in popular or pack.startswith(WHOLE)) and re.fullmatch(r"[\w.]+", pack) and re.fullmatch(r"[\w.$]+", screen):
        packs[pack].append((screen, name))


def num(v):
    return round(v * 10)


def data(path):
    out, x, y, sx, sy = [], 0, 0, 0, 0

    def put(cmd, *pts):
        nonlocal x, y
        flat = [str(v) for px, py in pts for v in (px - x, py - y)]
        out.append(cmd + "".join(v if i == 0 or v[0] == "-" else " " + v for i, v in enumerate(flat)))
        x, y = pts[-1]

    def pt(p):
        return num(p.x), num(p.y)

    for s in path:
        if isinstance(s, Move):
            put("m", pt(s.end)) if out else put("m", pt(s.end))
            sx, sy = x, y
        elif isinstance(s, Close):
            out.append("z")
            x, y = sx, sy
        elif isinstance(s, Line):
            put("l", pt(s.end))
        elif isinstance(s, CubicBezier):
            put("c", pt(s.control1), pt(s.control2), pt(s.end))
        elif isinstance(s, QuadraticBezier):
            put("q", pt(s.control), pt(s.end))
        elif isinstance(s, Arc):
            for c in s.as_cubic_curves():
                put("c", pt(c.control1), pt(c.control2), pt(c.end))
        else:
            raise ValueError(type(s))
    return "".join(out)


def sign(name):
    text = (src / "svgs" / (name + ".svg")).read_text(encoding="utf-8")
    if "clip-path" in text or "<mask" in text or "matrix" in text and "stroke" in text:
        return None
    out = []
    for e in SVG.parse(str(src / "svgs" / (name + ".svg")), reify=True).elements():
        if not isinstance(e, Shape):
            continue
        d = data(Path(e))
        if not d:
            continue
        if e.fill is not None and e.fill.value is not None and e.fill.alpha:
            out.append(("e" if e.values.get("fill-rule") == "evenodd" else "f") + d)
        if e.stroke is not None and e.stroke.value is not None and e.stroke.alpha:
            cap, join = e.values.get("stroke-linecap", "butt"), e.values.get("stroke-linejoin", "miter")
            out.append("s%s%s%d:%s" % (cap[0], join[0], num(e.stroke_width), d))
    return "|".join(out) or None


# у сборок из интернета тот же пакет, что у настоящего приложения: здесь всегда берётся значок настоящего
ONE = {"org.telegram.messenger": "telegram", "org.telegram.messenger.web": "telegram", "com.zhiliaoapp.musically": "tiktok", "com.ss.android.ugc.aweme": "tiktok", "com.spotify.music": "spotify",
       "com.google.android.youtube": "youtube", "com.openai.chatgpt": "chatgpt", "ch.protonmail.android": "proton_mail", "ch.protonvpn.android": "proton_vpn", "com.apple.android.music": "apple_music"}
# в наборе у календарей число дня, а картинки здесь не меняются каждый день: берётся значок без числа
for pack in re.findall(r'<calendar\s+component="ComponentInfo\{([\w.]+)/', (src / "app/assets/appfilter.xml").read_text(encoding="utf-8")):
    ONE.setdefault(pack, "google_calendar" if pack.startswith("com.google.") else "simple_calendar")
for pack, name in ONE.items():
    packs[pack] = [("", name)]

signs, number, lines, bad = [], {}, [], []
for pack in sorted(packs):
    seen = collections.Counter(n for _, n in packs[pack])
    main = seen.most_common(1)[0][0]
    for key, name in [(pack, main)] + [(pack + "/" + s, n) for s, n in packs[pack] if n != main]:
        if name not in number:
            try:
                d = sign(name)
            except (OSError, ValueError, AttributeError) as x:
                d = None
                print(name, x)
            if d is None:
                bad.append(name)
                number[name] = -1
                continue
            number[name] = len(signs)
            signs.append(d)
        if number[name] >= 0:
            lines.append("%s\t%d" % (key, number[name]))
text = "\n".join(signs) + "\n\n" + "\n".join(lines) + "\n"
to = here.parent.parent / "app/src/main/res/raw/signs"
to.parent.mkdir(parents=True, exist_ok=True)
to.write_bytes(gzip.compress(text.encode(), 9, mtime=0))
print(len(signs), "signs", len(packs), "apps", len(text), "->", to.stat().st_size, "skipped", len(bad), bad[:20])
print("not in the set:", len(popular - set(packs)))
