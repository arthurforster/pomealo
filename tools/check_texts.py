#!/usr/bin/env python3
"""Checks the app's translations against the English base in res/values.

    python3 tools/check_texts.py              all languages and the Kotlin code
    python3 tools/check_texts.py pl pt-rBR    only these folders (values-pl, values-pt-rBR)
    python3 tools/check_texts.py --hints      also texts that seem untranslated, are very long or unused

Exit code 1 means: something is missing or does not fit together. Hints do not change the exit code.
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
# Holds names of drawings, not texts.
ICONS = CODE / "app/mealie/client/ui/theme/Icons.kt"

# Plural forms from CLDR as far as whole numbers use them. Android always demands "other".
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
# Exists, but only for fractions or round millions: allowed, not needed.
OPTIONAL = {lang: {"many"} for lang in "ca cs es fr it lt pt sk".split()}
# Here "one" also stands for numbers other than 1 (such as 21 or 0), so the number must not be left out.
ONE_IS_MORE = set("be bn bs fa fr hi hr is lt lv mk pt ru sl sr uk".split())
OLD_NAMES = {"iw": "he", "in": "id", "no": "nb", "nn": "nb"}

NAMES = ("Pomealo", "Mealie", "Ko-fi")
PLACEHOLDER = re.compile(r"%(?:(\d+)\$)?([sdf%])")

# Fixed texts in the code that are the same in every language: names and what Mealie, HTTP or Android expect like that.
FIXED = {
    "Mealie", "Pomealo", "Proxy", "rating >= 4 AND …", "openid email profile", "has image", "Invalid group token", "Invalid token",
    "Authorization", "Accept", "Hant", "Disabled", "Ready",
}


def language(folder):
    """Language of a folder: values-pt-rBR becomes pt, values-b+zh+Hant becomes zh."""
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
    """All texts of a folder: key → (file, translatable, {form: raw text}). Simple texts have the form ''."""
    found, errors = {}, []
    for file in sorted((RES / folder).glob("strings*.xml")):
        try:
            root = ET.parse(file).getroot()
        except ET.ParseError as e:
            errors.append(f"{file.name}: not valid XML ({e})")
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
                errors.append(f"{file.name}: {key} is also in {found[key][0]}")
            found[key] = (file.name, node.get("translatable") != "false", forms)
    return found, errors


def placeholders(text):
    return sorted({(int(n) if n else None, kind) for n, kind in PLACEHOLDER.findall(text) if kind != "%"}, key=str)


def flaws(text):
    """Mistakes that Android only notices when building or on the phone."""
    quoted = len(text.strip()) > 1 and text.strip()[0] == text.strip()[-1] == '"'
    if not text.strip():
        yield "is empty"
    if not quoted and re.search(r"(?<!\\)'", text):
        yield "has a straight apostrophe without \\ before it"
    if not quoted and re.search(r'(?<!\\)"', text):
        yield "has a straight quote without \\ before it"
    if not quoted and text.strip()[:1] in ("@", "?"):
        yield "starts with @ or ? without \\ before it"
    used = PLACEHOLDER.findall(text)
    if any(kind != "%" for _, kind in used):
        if any(kind != "%" and not n for n, kind in used):
            yield "has a placeholder without a number"
        if "%" in PLACEHOLDER.sub("", text):
            yield "has a single %, should be %%"


def compare(folder, base):
    """Errors and hints of a language compared with the base."""
    lang = language(folder)
    texts, errors = read(folder)
    hints = []
    if lang not in FORMS:
        errors.append(f"The plural rules for '{lang}' are missing in {Path(__file__).name}.")
    for key, (file, translatable, forms) in base.items():
        if not translatable:
            if key in texts and folder != "values":
                errors.append(f"{texts[key][0]}: {key} is not translated and belongs in values only")
            continue
        if key not in texts:
            errors.append(f"{file}: {key} is missing")
            continue
        where, _, own = texts[key]
        if where != file:
            errors.append(f"{where}: {key} belongs in {file}")
        if ("" in forms) != ("" in own):
            errors.append(f"{where}: {key} is a <string> in one place and a <plurals> in the other")
            continue
        plural = "" not in forms
        if plural and lang in FORMS:
            missing = FORMS[lang] - own.keys()
            extra = own.keys() - FORMS[lang] - OPTIONAL.get(lang, set())
            if missing:
                errors.append(f"{where}: {key} lacks the form {', '.join(sorted(missing))}")
            if extra:
                errors.append(f"{where}: {key} has the form {', '.join(sorted(extra))}, which this language does not have")
        english = forms.get("", forms.get("other", ""))
        wanted = placeholders(english)
        for form, text in own.items():
            name = f"{key} ({form})" if form else key
            errors += [f"{where}: {name} {flaw}" for flaw in flaws(text)]
            has = placeholders(text)
            # For exactly one or two things the word may replace the number ("one minute").
            spare = form in ("zero", "two") or form == "one" and lang not in ONE_IS_MORE
            if has != wanted and not (spare and has == [p for p in wanted if p[0] != 1]):
                show = lambda l: " ".join(f"%{n}${k}" if n else f"%{k}" for n, k in l) or "none"
                errors.append(f"{where}: {name} has other placeholders: {show(has)} instead of {show(wanted)}")
            for brand in NAMES:
                if brand in english and brand not in text:
                    errors.append(f"{where}: {name} does not mention {brand}")
            if folder != "values":
                plain, source = unescape(text), unescape(english)
                if plain == source and re.search(r"[a-z]{4}", PLACEHOLDER.sub("", source)):
                    hints.append(f"{where}: {name} is the same as in English: {plain!r}")
                if len(source) > 6 and len(plain) > 1.7 * len(source) + 4:
                    hints.append(f"{where}: {name} is much longer than in English: {plain!r} instead of {source!r}")
                if plain.count("\n") != source.count("\n"):
                    hints.append(f"{where}: {name} has other line breaks than in English")
    errors += [f"{texts[k][0]}: {k} does not exist in English" for k in texts if k not in base]
    if "language_tag" in texts:
        tag = unescape(texts["language_tag"][2][""])
        if OLD_NAMES.get(tag.split("-")[0], tag.split("-")[0]) != lang:
            errors.append(f"language_tag is '{tag}', but the folder is {folder}")
    if not re.search(rf'"{lang}" to\s+words\(', TIME_WORDS.read_text()):
        errors.append(f"{TIME_WORDS.name} lacks the time words for '{lang}'")
    return errors, hints


# ---- Fixed texts in the Kotlin code -------------------------------------------------------------

def literals(source):
    """All strings with their position. Comments don't count, strings inside ${…} are listed separately."""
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
    """Whether a text looks like something to be read, not like a key, an address or a pattern."""
    # Patterns, the log, and failures that only occur while developing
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
    args.add_argument("language", nargs="*", help="folder without values-, such as pl or pt-rBR")
    args.add_argument("--hints", action="store_true", help="also show what is merely noticeable")
    args = args.parse_args()

    base, broken = read("values")
    folders = [f"values-{s}" for s in args.language] or sorted(p.name for p in RES.glob("values-*") if list(p.glob("strings*.xml")))
    bad = 0

    def report(title, errors, hints=()):
        nonlocal bad
        bad += len(errors)
        print(f"{title}: {f'{len(errors)} errors' if errors else 'fine'}")
        for e in errors:
            print(f"  {e}")
        if args.hints:
            for h in hints:
                print(f"  Hint: {h}")

    errors, _ = compare("values", base)
    report(f"values (English, {len(base)} texts)", broken + [e for e in errors if e not in broken], [f"{k} is not used anywhere" for k in unused(base)])
    for folder in folders:
        if not (RES / folder).is_dir():
            report(folder, ["The folder does not exist"])
            continue
        report(folder, *compare(folder, base))
    if not args.language:
        report("Kotlin code", [f"{where}: fixed text '{text[:90]}'" for where, text in fixed_texts()])
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
