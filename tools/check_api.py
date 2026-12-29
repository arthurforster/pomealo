#!/usr/bin/env python3
"""Compares what the app uses of Mealie with the API description of a Mealie server.

    python3 tools/check_api.py https://my-mealie.example      check
    python3 tools/check_api.py openapi.json --save 3.34.0     store the checked state as the new reference

The calls are read straight from the Kotlin code, so there is no list to maintain.
Exit code 1 means: something the app uses is missing or has changed.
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
# Functions of the *Api.kt files that have a fixed method, and those that get it as their first argument.
FIXED = {"get": "GET", "one": "GET", "all": "GET", "download": "GET", "sse": "POST", "open": "POST"}
NAMED = ("send", "multipart", "call", "callLong", "upload")


# ---- Calls in the Kotlin code -------------------------------------------------------------------

def template(path):
    """Turns recipes/$slug/image into the path /api/recipes/{}/image."""
    path = re.sub(r"\$\w+", "{}", path.split("?")[0])
    return "/api/" + path.strip("/")


def literal(code, start):
    """Reads the string whose opening quote is at start. ${…} becomes {}, even with more strings inside."""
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
    """Splits the arguments of a call; start is right after the opening parenthesis."""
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
    """All strings of an argument, for if/else those of both branches. A variable is looked up in the code before."""
    argument = argument.strip()
    if re.fullmatch(r"\w+", argument):
        argument = variable(argument, before)
    if not argument.startswith(('"', "if")):
        return []
    argument = re.sub(r"^if\s*\([^)]*\)", "", argument)
    found, i = [], 0
    while (i := argument.find('"', i)) >= 0:
        text, i = literal(argument, i)
        # "folder/" + name still has a variable part at the end.
        found.append(text + "{}" if re.match(r"\s*\+", argument[i:]) else text)
    return found


def variable(name, before):
    """The string that the last 'val name = "…"' before this place holds."""
    found = list(re.finditer(rf'val {name} = (".*)', before))
    return found[-1][1] if found else ""


def resolve(path, before):
    """Replaces a variable at the beginning, so that $path/test becomes the whole path."""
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
            # Lists and JSON have a get("…"), too; as network calls these only occur in the *Api.kt files.
            if name in ("get", "url", "sse") and not file.name.endswith("Api.kt"):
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
    """Fixed paths that appear as strings, for example in lists. Catches what can't be read as a call."""
    code = " ".join(f.read_text(encoding="utf-8") for f in SOURCE.rglob("*.kt"))
    return {"/api/" + t for t in re.findall(r'"([a-z][a-z\-]*(?:/[a-z\-]+)+)"', code)}


def app_words():
    return set(re.findall(r"\w+", " ".join(f.read_text(encoding="utf-8") for f in SOURCE.rglob("*.kt"))))


# ---- API description ----------------------------------------------------------------------------

def load(source):
    if not re.match(r"https?://", source):
        return json.loads(Path(source).read_text(encoding="utf-8"))
    url = source if source.endswith(".json") else source.rstrip("/") + "/openapi.json"
    with urllib.request.urlopen(url, timeout=30) as r:
        return json.load(r)


def kind(schema):
    """Short form of a type, such as string?, [RecipeTag] or date-time."""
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
    return schema.get("format") or schema.get("type") or "any"


def body(content):
    for media in content.values():
        return kind(media.get("schema", {}))
    return "empty"


def condensed(spec):
    """Only what matters for the comparison: calls with their parameters and types, plus all data types."""
    calls = {}
    for path, item in spec["paths"].items():
        for method in METHODS:
            if method not in item:
                continue
            op = item[method]
            ok = next((r for code, r in sorted(op.get("responses", {}).items()) if code.startswith("2")), {})
            calls[f"{method.upper()} {path}"] = {
                "query": {
                    p["name"]: ("!" if p.get("required") else "") + kind(p.get("schema", {}))
                    for p in item.get("parameters", []) + op.get("parameters", []) if p["in"] == "query"
                },
                "sends": body(op.get("requestBody", {}).get("content", {})),
                "returns": body(ok.get("content", {})),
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
    """Matching calls of the description. {} matches any segment, but fixed paths win."""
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


# ---- Comparison ---------------------------------------------------------------------------------

def compare(calls, types, old, used, vocabulary):
    problems, hints, news = [], [], []

    def fields(where, before, after, sends):
        for f, t in before.items():
            known = f in vocabulary
            if f not in after:
                (problems if known else hints).append(f"{where}: '{f}' is gone")
            elif after[f].lstrip("!") != t.lstrip("!"):
                (problems if known else hints).append(f"{where}: '{f}' was {t.lstrip('!')}, is now {after[f].lstrip('!')}")
            elif sends and after[f].startswith("!") and not t.startswith("!"):
                problems.append(f"{where}: '{f}' is now required")
        for f, t in after.items():
            if f not in before:
                if sends and t.startswith("!"):
                    problems.append(f"{where}: '{f}' is new and required")
                else:
                    news.append(f"{where}: new field '{f}' ({t.lstrip('!')})")

    sent, received = set(), set()
    for key in used:
        before, after = old["calls"].get(key), calls.get(key)
        if not before or not after:
            continue
        fields(key, before["query"], after["query"], True)
        for part in ("sends", "returns"):
            if before[part] != after[part]:
                hints.append(f"{key}: {part} {after[part]} instead of {before[part]}")
        sent |= set(words(after["sends"]))
        received |= set(words(after["returns"]))
    sent, received = reachable(sent, types), reachable(received, types)
    for name in sorted(sent | received):
        if name in old["types"]:
            fields(name, old["types"][name], types[name], name in sent)
    news += [f"new call {k}" for k in calls if k not in old["all"]]
    return problems, hints, news


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("source", help="address of a Mealie server or a saved openapi.json")
    ap.add_argument("--save", metavar="VERSION", help="store this state as the checked Mealie version")
    ap.add_argument("--calls", action="store_true", help="show every call found in the app")
    a = ap.parse_args()

    calls, types = condensed(load(a.source))
    found, open_ends = used_calls()
    if not found:
        sys.exit("No calls found in the code. Has the folder moved?")
    used, problems = set(), []
    for call, where in sorted(found.items()):
        hit = matches(call, calls)
        used.update(hit)
        if a.calls:
            print(f"{call[0]:6} {call[1]}  →  {', '.join(hit) or 'MISSING'}")
        if not hit:
            problems.append(f"{call[0]} {call[1]} is gone, used in {', '.join(where)}")

    hints, news = [], []
    if SNAPSHOT.exists():
        old = json.loads(SNAPSHOT.read_text(encoding="utf-8"))
        gone = {k.split(" ", 1)[1] for k in old["all"]} - {k.split(" ", 1)[1] for k in calls}
        problems += [f"{p} is gone but appears in the code" for p in sorted(path_texts() & gone)]
        more, hints, news = compare(calls, types, old, used, app_words())
        problems += more
        print(f"Compared with Mealie {old['version']}, checked {len(found)} calls of the app.")
    if open_ends and a.calls:
        print("\nOnly checked through the fixed paths in the code:\n" + "\n".join(f"  - {o}" for o in open_ends))
    for title, lines in (("May break the app", problems), ("Changed, but not used by the app", hints), ("New in Mealie", news)):
        if lines:
            print(f"\n{title} ({len(lines)})")
            print("\n".join(f"  - {line}" for line in lines))
    if not (problems or hints or news):
        print("Nothing has changed.")

    if a.save:
        if problems:
            print("\nNot saved: fix the problems above first or delete the old reference.")
            return 1
        keep = reachable({w for k in used for part in ("sends", "returns") for w in words(calls[k][part])}, types)
        SNAPSHOT.write_text(json.dumps({
            "version": a.save,
            "calls": {k: calls[k] for k in sorted(used)},
            "types": {k: types[k] for k in sorted(keep)},
            "all": sorted(calls),
        }, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"\nMealie {a.save} is the reference now.")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
