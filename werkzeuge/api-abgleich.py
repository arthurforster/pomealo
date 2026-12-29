#!/usr/bin/env python3
"""Vergleicht, was die App von Mealie benutzt, mit der Schnittstellenbeschreibung eines Mealie-Servers.

    python3 werkzeuge/api-abgleich.py https://mein-mealie.example     prüfen
    python3 werkzeuge/api-abgleich.py openapi.json --merken           geprüften Stand als neuen Vergleich speichern

Die Aufrufe liest das Programm direkt aus dem Kotlin-Code, es gibt also keine Liste zu pflegen.
Rückgabewert 1 heißt: Etwas, das die App benutzt, fehlt oder hat sich geändert.
"""
import argparse
import json
import re
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "app/src/main/kotlin"
SNAPSHOT = Path(__file__).with_name("mealie-api.json")

METHODS = ("get", "post", "put", "patch", "delete")
# Funktionen aus MealieApi.kt, die eine feste Methode haben, und solche, die sie als ersten Text bekommen.
FIXED = {"get": "GET", "one": "GET", "all": "GET", "download": "GET", "sse": "POST", "open": "POST"}
NAMED = ("send", "multipart", "call", "callLong", "upload")


# ---- Aufrufe aus dem Kotlin-Code ----------------------------------------------------------------

def template(path):
    """Macht aus recipes/$slug/image den Pfad /api/recipes/{}/image."""
    path = re.sub(r"\$\w+", "{}", path.split("?")[0])
    return "/api/" + path.strip("/")


def literal(code, start):
    """Liest den Text ab dem Anführungszeichen bei start. Aus ${…} wird {}, auch wenn darin wieder Texte stehen."""
    out, i = "", start + 1
    while i < len(code) and code[i] != '"':
        if code.startswith("${", i):
            _, i = arguments(code, i + 2)
            out += "{}"
        elif code[i] == "\\":
            out += code[i:i + 2]
            i += 1
        else:
            out += code[i]
        i += 1
    return out, i + 1


def arguments(code, start):
    """Zerlegt die Argumente eines Aufrufs; start zeigt hinter die öffnende Klammer."""
    parts, depth, begin, i = [], 0, start, start
    while i < len(code):
        ch = code[i]
        if ch == '"':
            _, i = literal(code, i)
            continue
        if ch in "([{":
            depth += 1
        elif ch in ")]}":
            if depth == 0:
                parts.append(code[begin:i])
                return parts, i
            depth -= 1
        elif ch == "," and depth == 0:
            parts.append(code[begin:i])
            begin = i + 1
        i += 1
    return parts, i


def texts(argument, before=""):
    """Alle Texte eines Arguments, bei if/else also beide Zweige. Eine Variable wird im Code davor gesucht."""
    argument = argument.strip()
    if re.fullmatch(r"\w+", argument):
        argument = variable(argument, before)
    if not argument.startswith(('"', "if")):
        return []
    argument = re.sub(r"^if\s*\([^)]*\)", "", argument)
    found, i = [], 0
    while (i := argument.find('"', i)) >= 0:
        text, i = literal(argument, i)
        # "ordner/" + name hat am Ende noch einen veränderlichen Teil.
        found.append(text + "{}" if re.match(r"\s*\+", argument[i:]) else text)
    return found


def variable(name, before):
    """Der Text, den „val name = "…"“ zuletzt vor dieser Stelle bekommen hat."""
    found = list(re.finditer(rf'val {name} = (".*)', before))
    return found[-1][1] if found else ""


def resolve(path, before):
    """Ersetzt eine Variable am Anfang, damit aus $path/test der ganze Pfad wird."""
    m = re.match(r"\$(\w+)", path)
    value = texts(variable(m[1], before)) if m else []
    return value[0] + path[m.end():] if value else path


def used_calls():
    calls, open_ends = {}, []
    names = "|".join([*FIXED, *NAMED, "url"])
    pattern = re.compile(rf"(?<![\w\"])({names})(?:<[^()]*?>)?\(")
    for file in sorted(SOURCE.rglob("*.kt")):
        code = file.read_text(encoding="utf-8")
        for m in pattern.finditer(code):
            name, before = m[1], code[:m.start()]
            # get("…") gibt es auch bei Listen und JSON; die Netzaufrufe stehen alle in MealieApi.kt.
            if name in ("get", "url", "sse") and file.name != "MealieApi.kt":
                continue
            if re.search(r"fun\s+(<[^>]*>\s*)?$", code[max(0, m.start() - 40):m.start()]):
                continue
            args, end = arguments(code, m.end())
            if name in NAMED:
                if len(args) < 2:
                    continue
                methods, paths = texts(args[0]), texts(args[1], before)
                if len(methods) == 1:
                    methods *= len(paths)
                if len(paths) == 1:
                    paths *= len(methods)
                pairs = list(zip(methods, paths))
            else:
                paths = texts(args[1] if name == "open" and len(args) > 1 else args[0], before)
                method = FIXED.get(name)
                if name == "url":
                    chain = code[end:code.find(".build()", end)]
                    method = next((k.upper() for k in METHODS[1:] if f".{k}(" in chain), "GET")
                pairs = [(method, p) for p in paths]
            for method, path in pairs:
                path = resolve(path, before)
                where = f"{file.relative_to(ROOT)}:{code.count(chr(10), 0, m.start()) + 1}"
                if path.startswith(("$", "{}")):
                    open_ends.append(f"{where} {method} {path}")
                elif method.lower() in METHODS and path:
                    calls.setdefault((method, template(path)), []).append(where)
    return calls, open_ends


def path_texts():
    """Feste Pfade, die als Text im Code stehen, etwa in Listen. Fängt ab, was sich nicht als Aufruf lesen lässt."""
    code = " ".join(f.read_text(encoding="utf-8") for f in SOURCE.rglob("*.kt"))
    return {"/api/" + t for t in re.findall(r'"([a-z][a-z\-]*(?:/[a-z\-]+)+)"', code)}


def app_words():
    return set(re.findall(r"\w+", " ".join(f.read_text(encoding="utf-8") for f in SOURCE.rglob("*.kt"))))


# ---- Schnittstellenbeschreibung -----------------------------------------------------------------

def load(source):
    if not re.match(r"https?://", source):
        return json.loads(Path(source).read_text(encoding="utf-8"))
    url = source if source.endswith(".json") else source.rstrip("/") + "/openapi.json"
    with urllib.request.urlopen(url, timeout=30) as r:
        return json.load(r)


def kind(schema):
    """Kurzform eines Typs, z. B. „string?“, „[RecipeTag]“ oder „date-time“."""
    if "$ref" in schema:
        return schema["$ref"].rsplit("/", 1)[-1]
    options = schema.get("anyOf") or schema.get("oneOf") or schema.get("allOf")
    if options:
        found = [kind(o) for o in options]
        real = sorted({k for k in found if k != "null"})
        return " | ".join(real) + ("?" if "null" in found else "")
    if schema.get("type") == "array":
        return f"[{kind(schema.get('items', {}))}]"
    if "const" in schema or "enum" in schema:
        return "=" + "/".join(map(str, schema.get("enum", [schema.get("const")])))
    return schema.get("format") or schema.get("type") or "beliebig"


def body(content):
    for media in content.values():
        return kind(media.get("schema", {}))
    return "leer"


def condensed(spec):
    """Nur das, was für den Vergleich zählt: Aufrufe mit Parametern und Typen, dazu alle Datentypen."""
    calls = {}
    for path, item in spec["paths"].items():
        for method in METHODS:
            if method not in item:
                continue
            op = item[method]
            ok = next((r for code, r in sorted(op.get("responses", {}).items()) if code.startswith("2")), {})
            calls[f"{method.upper()} {path}"] = {
                "parameter": {
                    p["name"]: ("!" if p.get("required") else "") + kind(p.get("schema", {}))
                    for p in item.get("parameters", []) + op.get("parameters", []) if p["in"] == "query"
                },
                "sendet": body(op.get("requestBody", {}).get("content", {})),
                "bekommt": body(ok.get("content", {})),
            }
    types = {
        name: {
            field: ("!" if field in s.get("required", []) else "") + kind(f)
            for field, f in s.get("properties", {}).items()
        } or {"": kind(s)}
        for name, s in spec.get("components", {}).get("schemas", {}).items()
    }
    return calls, types


def matches(call, known):
    """Passende Aufrufe der Beschreibung. {} passt auf jeden Abschnitt, feste Pfade gewinnen aber."""
    method, path = call
    parts = path.split("/")
    hits = []
    for key in known:
        m, p = key.split(" ", 1)
        other = p.split("/")
        if m != method or len(other) != len(parts):
            continue
        if all(a == "{}" or a == b or b.startswith("{") for a, b in zip(parts, other)):
            hits.append((sum(a != "{}" and a == b for a, b in zip(parts, other)),
                         sum(a == "{}" and b.startswith("{") for a, b in zip(parts, other)), key))
    if not hits:
        return []
    fixed = max(h[0] for h in hits)
    hits = [h for h in hits if h[0] == fixed]
    exact = [h for h in hits if h[1] == path.count("{}")]
    return [h[2] for h in (exact or hits)]


def reachable(names, types):
    todo, seen = list(names), set()
    while todo:
        name = todo.pop()
        if name in types and name not in seen:
            seen.add(name)
            todo += [w for t in types[name].values() for w in re.findall(r"[\w\-]+", t)]
    return seen


def words(text):
    return re.findall(r"[\w\-]+", text)


# ---- Vergleich ----------------------------------------------------------------------------------

def compare(calls, types, old, used, vocabulary):
    problems, hints, news = [], [], []

    def fields(where, before, after, sends):
        for f, t in before.items():
            known = f in vocabulary
            if f not in after:
                (problems if known else hints).append(f"{where}: „{f}“ gibt es nicht mehr")
            elif after[f].lstrip("!") != t.lstrip("!"):
                (problems if known else hints).append(f"{where}: „{f}“ war {t.lstrip('!')}, ist jetzt {after[f].lstrip('!')}")
            elif sends and after[f].startswith("!") and not t.startswith("!"):
                problems.append(f"{where}: „{f}“ ist jetzt Pflicht")
        for f, t in after.items():
            if f not in before:
                if sends and t.startswith("!"):
                    problems.append(f"{where}: „{f}“ ist neu und Pflicht")
                else:
                    news.append(f"{where}: neues Feld „{f}“ ({t.lstrip('!')})")

    sent, received = set(), set()
    for key in used:
        before, after = old["aufrufe"].get(key), calls.get(key)
        if not before or not after:
            continue
        fields(key, before["parameter"], after["parameter"], True)
        for part in ("sendet", "bekommt"):
            if before[part] != after[part]:
                hints.append(f"{key}: {part} jetzt {after[part]} statt {before[part]}")
        sent |= set(words(after["sendet"]))
        received |= set(words(after["bekommt"]))
    sent, received = reachable(sent, types), reachable(received, types)
    for name in sorted(sent | received):
        if name in old["typen"]:
            fields(name, old["typen"][name], types[name], name in sent)
    news += [f"neuer Aufruf {k}" for k in calls if k not in old["alle"]]
    return problems, hints, news


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("quelle", help="Adresse eines Mealie-Servers oder eine gespeicherte openapi.json")
    ap.add_argument("--merken", metavar="VERSION", help="diesen Stand als geprüfte Mealie-Version speichern")
    ap.add_argument("--aufrufe", action="store_true", help="alle erkannten Aufrufe der App anzeigen")
    a = ap.parse_args()

    calls, types = condensed(load(a.quelle))
    found, open_ends = used_calls()
    if not found:
        sys.exit("Im Code wurden keine Aufrufe gefunden. Stimmt der Ordner noch?")
    used, problems = set(), []
    for call, where in sorted(found.items()):
        hit = matches(call, calls)
        used.update(hit)
        if a.aufrufe:
            print(f"{call[0]:6} {call[1]}  →  {', '.join(hit) or 'FEHLT'}")
        if not hit:
            problems.append(f"{call[0]} {call[1]} gibt es nicht mehr, benutzt in {', '.join(where)}")

    hints, news = [], []
    if SNAPSHOT.exists():
        old = json.loads(SNAPSHOT.read_text(encoding="utf-8"))
        gone = {k.split(" ", 1)[1] for k in old["alle"]} - {k.split(" ", 1)[1] for k in calls}
        problems += [f"{p} gibt es nicht mehr, steht aber im Code" for p in sorted(path_texts() & gone)]
        more, hints, news = compare(calls, types, old, used, app_words())
        problems += more
        print(f"Verglichen mit Mealie {old['version']}, {len(found)} Aufrufe der App geprüft.")
    if open_ends and a.aufrufe:
        print("\nNur über die festen Pfade im Code geprüft:\n" + "\n".join(f"  - {o}" for o in open_ends))
    for title, lines in (("Kann die App kaputt machen", problems), ("Geändert, aber von der App nicht benutzt", hints), ("Neu in Mealie", news)):
        if lines:
            print(f"\n{title} ({len(lines)})")
            print("\n".join(f"  - {line}" for line in lines))
    if not (problems or hints or news):
        print("Alles unverändert.")

    if a.merken:
        if problems:
            print("\nNicht gespeichert: Erst die Probleme oben beheben oder den alten Vergleich löschen.")
            return 1
        keep = reachable({w for k in used for part in ("sendet", "bekommt") for w in words(calls[k][part])}, types)
        SNAPSHOT.write_text(json.dumps({
            "version": a.merken,
            "aufrufe": {k: calls[k] for k in sorted(used)},
            "typen": {k: types[k] for k in sorted(keep)},
            "alle": sorted(calls),
        }, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"\nMealie {a.merken} ist jetzt der Vergleichsstand.")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
