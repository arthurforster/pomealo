#!/usr/bin/env python3
"""Prüft die Übersetzungen der App gegen die englische Basis in res/values.

    python3 werkzeuge/texte-pruefen.py              alle Sprachen und den Kotlin-Code
    python3 werkzeuge/texte-pruefen.py pl pt-rBR    nur diese Ordner (values-pl, values-pt-rBR)
    python3 werkzeuge/texte-pruefen.py --hinweise   zusätzlich: unübersetzt wirkende, sehr lange und unbenutzte Texte

Rückgabewert 1 heißt: Etwas fehlt oder passt nicht zusammen. Hinweise ändern den Rückgabewert nicht.
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
CODE = ROOT / "app/src/main/kotlin"
TIME_WORDS = CODE / "app/mealie/client/data/TimeWords.kt"
# Hier stehen Namen von Zeichnungen, keine Texte.
ICONS = CODE / "app/mealie/client/ui/theme/Icons.kt"

# Mehrzahlformen nach CLDR, soweit sie bei ganzen Zahlen vorkommen. „other“ verlangt Android immer.
PLURALS = {
    "other": "id ja ko ms th vi zh",
    "one other": "af bg bn ca da de el en es et eu fa fi fr gl hi hu is it mk nb nl pt sv sw ta te tr ur",
    "zero one other": "lv",
    "one two other": "he",
    "one few other": "bs cs hr lt ro sk sr",
    "one two few other": "sl",
    "one few many other": "be pl ru uk",
    "zero one two few many other": "ar",
}
FORMS = {lang: set(forms.split()) for forms, langs in PLURALS.items() for lang in langs.split()}
# Gibt es, aber nur für Brüche oder glatte Millionen: erlaubt, nicht nötig.
OPTIONAL = {lang: {"many"} for lang in "ca cs es fr it lt pt sk".split()}
# Hier steht „one“ auch für andere Zahlen als 1 (etwa 21 oder 0), die Zahl darf also nicht wegfallen.
ONE_IS_MORE = set("be bn bs fa fr hi hr is lt lv mk pt ru sl sr uk".split())
OLD_NAMES = {"iw": "he", "in": "id", "no": "nb", "nn": "nb"}

NAMES = ("Pomealo", "Mealie", "Ko-fi")
PLACEHOLDER = re.compile(r"%(?:(\d+)\$)?([sdf%])")

# Feste Texte im Code, die in jeder Sprache gleich sind: Eigennamen und was Mealie, HTTP oder Android genau so erwarten.
FIXED = {
    "Mealie", "Pomealo", "Proxy", "rating >= 4 AND …", "openid email profile", "has image", "Invalid group token", "Invalid token",
    "Authorization", "Accept", "Hant", "Disabled", "Ready",
}


def language(folder):
    """Sprache eines Ordners: values-pt-rBR wird pt, values-b+zh+Hant wird zh."""
    if folder == "values":
        return "en"
    tag = folder.removeprefix("values-").removeprefix("b+")
    lang = re.split(r"[-+]", tag)[0]
    return OLD_NAMES.get(lang, lang)


def unescape(text):
    text = text.strip()
    if len(text) > 1 and text[0] == text[-1] == '"':
        text = text[1:-1]
    return re.sub(r"\\(.)", lambda m: {"n": "\n", "t": "\t"}.get(m[1], m[1]), text)


def read(folder):
    """Alle Texte eines Ordners: Schlüssel → (Datei, übersetzbar, {Form: roher Text}). Einfache Texte haben die Form ''."""
    found, errors = {}, []
    for file in sorted((RES / folder).glob("strings*.xml")):
        try:
            root = ET.parse(file).getroot()
        except ET.ParseError as e:
            errors.append(f"{file.name}: kein gültiges XML ({e})")
            continue
        for node in root:
            key = node.get("name")
            if node.tag == "string":
                forms = {"": "".join(node.itertext())}
            elif node.tag == "plurals":
                forms = {i.get("quantity"): "".join(i.itertext()) for i in node}
            else:
                continue
            if key in found:
                errors.append(f"{file.name}: {key} steht auch in {found[key][0]}")
            found[key] = (file.name, node.get("translatable") != "false", forms)
    return found, errors


def placeholders(text):
    return sorted({(int(n) if n else None, kind) for n, kind in PLACEHOLDER.findall(text) if kind != "%"}, key=str)


def flaws(text):
    """Fehler, die Android erst beim Bauen oder auf dem Handy bemerkt."""
    quoted = len(text.strip()) > 1 and text.strip()[0] == text.strip()[-1] == '"'
    if not text.strip():
        yield "ist leer"
    if not quoted and re.search(r"(?<!\\)'", text):
        yield "gerader Apostroph ohne \\ davor"
    if not quoted and re.search(r'(?<!\\)"', text):
        yield "gerades Anführungszeichen ohne \\ davor"
    if not quoted and text.strip()[:1] in ("@", "?"):
        yield "beginnt mit @ oder ? ohne \\ davor"
    used = PLACEHOLDER.findall(text)
    if any(kind != "%" for _, kind in used):
        if any(kind != "%" and not n for n, kind in used):
            yield "Platzhalter ohne Nummer"
        if "%" in PLACEHOLDER.sub("", text):
            yield "einzelnes %, richtig ist %%"


def compare(folder, base):
    """Fehler und Hinweise einer Sprache gegenüber der Basis."""
    lang = language(folder)
    texts, errors = read(folder)
    hints = []
    if lang not in FORMS:
        errors.append(f"Für „{lang}“ fehlen die Mehrzahlregeln in {Path(__file__).name}.")
    for key, (file, translatable, forms) in base.items():
        if not translatable:
            if key in texts and folder != "values":
                errors.append(f"{texts[key][0]}: {key} wird nicht übersetzt und gehört nur in values")
            continue
        if key not in texts:
            errors.append(f"{file}: {key} fehlt")
            continue
        where, _, own = texts[key]
        if where != file:
            errors.append(f"{where}: {key} gehört in {file}")
        if ("" in forms) != ("" in own):
            errors.append(f"{where}: {key} ist einmal <string> und einmal <plurals>")
            continue
        plural = "" not in forms
        if plural and lang in FORMS:
            missing = FORMS[lang] - own.keys()
            extra = own.keys() - FORMS[lang] - OPTIONAL.get(lang, set())
            if missing:
                errors.append(f"{where}: {key} fehlt die Form {', '.join(sorted(missing))}")
            if extra:
                errors.append(f"{where}: {key} hat die Form {', '.join(sorted(extra))}, die es in dieser Sprache nicht gibt")
        english = forms.get("", forms.get("other", ""))
        wanted = placeholders(english)
        for form, text in own.items():
            name = f"{key} ({form})" if form else key
            errors += [f"{where}: {name} {flaw}" for flaw in flaws(text)]
            has = placeholders(text)
            # Bei genau einem oder zwei Dingen darf das Wort die Zahl ersetzen („eine Minute“).
            spare = form in ("zero", "two") or form == "one" and lang not in ONE_IS_MORE
            if has != wanted and not (spare and has == [p for p in wanted if p[0] != 1]):
                show = lambda l: " ".join(f"%{n}${k}" if n else f"%{k}" for n, k in l) or "keine"
                errors.append(f"{where}: {name} hat andere Platzhalter: {show(has)} statt {show(wanted)}")
            for brand in NAMES:
                if brand in english and brand not in text:
                    errors.append(f"{where}: {name} nennt {brand} nicht")
            if folder != "values":
                plain, source = unescape(text), unescape(english)
                if plain == source and re.search(r"[a-z]{4}", PLACEHOLDER.sub("", source)):
                    hints.append(f"{where}: {name} lautet wie im Englischen: {plain!r}")
                if len(source) > 6 and len(plain) > 1.7 * len(source) + 4:
                    hints.append(f"{where}: {name} ist viel länger als im Englischen: {plain!r} statt {source!r}")
                if plain.count("\n") != source.count("\n"):
                    hints.append(f"{where}: {name} hat andere Zeilenumbrüche als im Englischen")
    errors += [f"{texts[k][0]}: {k} gibt es im Englischen nicht" for k in texts if k not in base]
    if "language_tag" in texts:
        tag = unescape(texts["language_tag"][2][""])
        if OLD_NAMES.get(tag.split("-")[0], tag.split("-")[0]) != lang:
            errors.append(f"language_tag ist „{tag}“, der Ordner heißt aber {folder}")
    if not re.search(rf'"{lang}" to\s+words\(', TIME_WORDS.read_text()):
        errors.append(f"In {TIME_WORDS.name} fehlen die Zeitwörter für „{lang}“")
    return errors, hints


# ---- Feste Texte im Kotlin-Code -----------------------------------------------------------------

def literals(source):
    """Alle Zeichenketten samt Position. Kommentare zählen nicht, Texte innerhalb von ${…} stehen einzeln."""
    out, n = [], len(source)

    def string(i):
        start, raw = i, source.startswith('"""', i)
        i += 3 if raw else 1
        text = ""
        while i < n:
            if raw and source.startswith('"""', i):
                i += 3
                while i < n and source[i] == '"':
                    i += 1
                break
            if not raw and source[i] == '"':
                i += 1
                break
            if not raw and source[i] == "\\":
                text += " "
                i += 2
            elif source.startswith("${", i):
                i = code(i + 2, True) + 1
                text += "\0"
            elif source[i] == "$" and (m := re.match(r"\$\w+", source[i:i + 60])):
                i += m.end()
                text += "\0"
            else:
                text += source[i]
                i += 1
        out.append((start, text))
        return i

    def code(i, inner=False):
        depth = 0
        while i < n:
            if source.startswith("//", i):
                i = source.find("\n", i)
                if i < 0:
                    return n
            elif source.startswith("/*", i):
                i = source.find("*/", i) + 2
            elif source[i] == '"':
                i = string(i)
            elif source[i] == "'":
                i += 1
                while source[i] != "'":
                    i += 2 if source[i] == "\\" else 1
                i += 1
            else:
                if source[i] == "{":
                    depth += 1
                elif source[i] == "}":
                    if inner and depth == 0:
                        return i
                    depth -= 1
                i += 1
        return i

    code(0)
    return sorted(out)


def readable(text, before):
    """Ob ein Text nach etwas aussieht, das jemand lesen soll, und nicht nach Schlüssel, Adresse oder Muster."""
    # Muster, das Protokoll und Abbrüche, die nur beim Entwickeln auftreten
    if re.search(r"\b(Regex|error)\($|\bLog\.\w\(.*$", before):
        return False
    words = [w for w in re.split(r"[\s\0]+", text) if w]
    if re.search(r"[äöüßÄÖÜ]", text):
        return True
    if re.search(r"[:/<>{}=\[\]_]|\.\w", text):
        return False
    prose = [w for w in words if re.fullmatch(r"[„(]?[A-Za-z][a-z]+[.,!?…“)]*", w)]
    if len(prose) >= 2:
        return True
    return len(words) >= 1 and re.fullmatch(r"[A-Z][a-z]{2,}[.!?…]*", text.strip()) is not None


def fixed_texts():
    found = []
    for file in sorted(CODE.rglob("*.kt")):
        if file in (TIME_WORDS, ICONS):
            continue
        source = file.read_text()
        for at, text in literals(source):
            line = source[source.rfind("\n", 0, at) + 1:source.find("\n", at)]
            before = source[source.rfind("\n", 0, at) + 1:at]
            if text.strip() in FIXED or line.lstrip().startswith("@") or not readable(text, before):
                continue
            found.append((f"{file.relative_to(CODE / 'app/mealie/client')}:{source.count(chr(10), 0, at) + 1}", text.replace("\0", "…")))
    return found


def unused(base):
    used = set()
    for file in list(CODE.rglob("*.kt")):
        used |= set(re.findall(r"R\.(?:string|plurals)\.(\w+)", file.read_text()))
    for file in [ROOT / "app/src/main/AndroidManifest.xml", *RES.rglob("*.xml")]:
        used |= set(re.findall(r"@string/(\w+)", file.read_text()))
    return [k for k in base if k not in used]


def main():
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("sprache", nargs="*", help="Ordner ohne values-, etwa pl oder pt-rBR")
    args.add_argument("--hinweise", action="store_true", help="auch zeigen, was nur auffällt")
    args = args.parse_args()

    base, broken = read("values")
    folders = [f"values-{s}" for s in args.sprache] or sorted(p.name for p in RES.glob("values-*") if list(p.glob("strings*.xml")))
    bad = 0

    def report(title, errors, hints=()):
        nonlocal bad
        bad += len(errors)
        print(f"{title}: {f'{len(errors)} Fehler' if errors else 'in Ordnung'}")
        for e in errors:
            print(f"  {e}")
        if args.hinweise:
            for h in hints:
                print(f"  Hinweis: {h}")

    errors, _ = compare("values", base)
    report(f"values (Englisch, {len(base)} Texte)", broken + [e for e in errors if e not in broken], [f"{k} wird nirgends benutzt" for k in unused(base)])
    for folder in folders:
        if not (RES / folder).is_dir():
            report(folder, ["Den Ordner gibt es nicht"])
            continue
        report(folder, *compare(folder, base))
    if not args.sprache:
        report("Kotlin-Code", [f"{where}: fester Text „{text[:90]}“" for where, text in fixed_texts()])
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
