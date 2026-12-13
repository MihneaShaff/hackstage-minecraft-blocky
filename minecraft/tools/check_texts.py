#!/usr/bin/env python3
"""Fails when a text a player can see breaks the words of the resort (docs/TEXTS.md).

Looks at string literals (Java, Python, JavaScript), values (YAML, JSON, bbmodel), text (HTML) and file comments are skipped.
  python3 tools/check_texts.py            check the repo, exit 1 on findings
  python3 tools/check_texts.py <path>...  only these files or folders (also a server's plugins/ folder)
"""
import io
import json
import os
import re
import subprocess
import sys
import tokenize
import unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WHERE = ["plugins", "resourcepack", "web", "models", "layouts", "screens", "datapacks", "tools"]
KINDS = (".java", ".yml", ".yaml", ".json", ".mcmeta", ".lang", ".html", ".js", ".css", ".svg", ".py", ".bbmodel", ".properties", ".txt")

WORDS = [
    ("nibiru", re.compile(r"(?i)(?<!nebu)nibiru")),
    ("festival", re.compile(r"(?i)festival")),
    ("beach please", re.compile(r"(?i)beach,?\s*please")),
]
# Typographic marks that have a plain twin. Symbols (star, coin, arrows, bullets, box drawing) are drawn by the font and may stay.
TYPO = {"‘", "’", "‚", "“", "”", "„", "–", "—", "…", " ", "−"}

# Names that only code reads. Taken out of a text before the words are looked for.
NAMES = [
    (r"https?://\S*|\bro[./]nibiru[\w./-]*", "links and packages"),
    (r"\bnibiru:[\w./-]*", "namespaced keys of the pack, the biome and PDC"),
    (r"\bNibiru(?:Core|Events|UI|Ui|Props|Whack|Shop|Food|Skate|Courier|Circus|Plaza)\w*", "plugin names in files, logs and errors"),
    (r"\bnibiru(?:[._][\w*.<>-]+|-[a-z][\w.-]*)", "permissions, tags, model ids, jar, file and thread names"),
    (r"^\[nibiru\] |^nibiruCoreApiVersion", "generator log prefix and a Gradle property"),
    (r"(?:[\w.-]+/)+nibiru\b[\w./-]*", "paths"),
    (r"\bfestival(?:\.yml\b|/\w+)|\bveg_palm_festival\b", "the content file of NibiruUI and model files"),
]
NAMES = [(re.compile(p), why) for p, why in NAMES]
# ... but not inside a message: a player must not read the name of a plugin.
PLUGIN = re.compile(r"<(?:red|green|gray|white|yellow|gold|aqua|b|dark_gray|light_purple)>[^<]*\bNibiru(?:Core|Events|UI|Props|Whack|Plaza)\b(?!/)")

# path pattern, text pattern, why. A text a player can see never belongs here: rewrite it.
ALLOW = [
    (r"/src/test/", r"", "test sources never reach a player"),
    (r"^tools/(check_texts|render_|validate_)|preview\.py$|^plugins/nibiru-ui/tools/render", r"", "developer tools, no art comes out of them"),
    (r"\.java$|\.py$", r"^nibiru$", "the namespace of keys, the old command alias, a colour and a firework shape"),
    (r"\.py$", r"[−—–]", "notes and table marks in the models' README files"),
    (r"^models/vegetation/|nibiru-props/src/main/resources/(layout|models)\.yml$", r"palm_festival", "id of a palm model, used by placed props"),
    (r"^models/furniture/make\.py$", r"^Festival$", "group heading in the models' README"),
    (r"/font/[\w]+\.json$", r"", "the character table of a font texture, not a text"),
    (r"/(events/util/Text|events/stage/SiteTitle|events/texts/TextRules)\.java$|/ui/Text\.java$|make_widths\.py$", r"",
     "the code that replaces these letters and words"),
    (r"/cinematic/Hud\.java$", r"^[–—’”„]$", "replaced with plain signs before drawing"),
]


def java(text):
    out, i, line, n = [], 0, 1, len(text)
    while i < n:
        c = text[i]
        if c == "\n":
            line += 1
        elif text.startswith("//", i):
            i = text.find("\n", i)
            if i < 0:
                break
            continue
        elif text.startswith("/*", i):
            j = text.find("*/", i + 2)
            j = n if j < 0 else j + 2
            line += text.count("\n", i, j)
            i = j
            continue
        elif text.startswith('"""', i):
            j = text.find('"""', i + 3)
            for k, part in enumerate(text[i + 3:j].split("\n")):
                out.append((line + k, part))
            line += text.count("\n", i, j)
            i = j + 3
            continue
        elif c in "\"'`":
            j = i + 1
            while j < n and text[j] != c and (c == "`" or text[j] != "\n"):
                j += 2 if text[j] == "\\" else 1
            out += [(line + k, unescape(part)) for k, part in enumerate(text[i + 1:j].split("\n"))]
            line += text.count("\n", i, j)
            i = j + 1
            continue
        i += 1
    return out


def unescape(s):
    return re.sub(r"\\u+([0-9a-fA-F]{4})", lambda m: chr(int(m[1], 16)), s)


def python(text):
    out, first = [], True
    for t in tokenize.generate_tokens(io.StringIO(text).readline):
        if t.type in (tokenize.STRING, getattr(tokenize, "FSTRING_MIDDLE", -1)):
            if not (t.type == tokenize.STRING and first):  # a docstring
                s = re.sub(r"""(?i)^[rbuf]*(\"{3}|'{3}|"|')(.*)\1$""", r"\2", t.string, flags=re.S)
                out += [(t.start[0] + k, unescape(p)) for k, p in enumerate(s.split("\n"))]
            first = False
        elif t.type not in (tokenize.NL, tokenize.NEWLINE, tokenize.INDENT, tokenize.DEDENT, tokenize.COMMENT):
            first = False
        elif t.type in (tokenize.NEWLINE, tokenize.INDENT):
            first = True
    return out


def yaml(text):
    out = []
    for k, l in enumerate(text.split("\n"), 1):
        l = re.sub(r"(^|\s)#(?![0-9a-fA-F]{6}\b).*$", "", l)
        m = re.match(r"^\s*(?:- )?[\w.-]+:(?:\s+(.*))?$", l)
        l = (m[1] or "") if m else l
        if l.strip():
            out.append((k, unescape(l)))
    return out


def data(text):
    try:
        root = json.loads(text)
    except ValueError:
        return [(k, unescape(l)) for k, l in enumerate(text.split("\n"), 1)]
    out = []

    def walk(v):
        if isinstance(v, dict):
            for k, x in v.items():
                if k not in ("source", "path", "relative_path", "model_identifier"):
                    walk(x)
        elif isinstance(v, list):
            for x in v:
                walk(x)
        elif isinstance(v, str):
            out.append((0, v))
    walk(root)
    return out


def html(text):
    text = re.sub(r"(?s)<!--.*?-->|/\*.*?\*/", lambda m: "\n" * m[0].count("\n"), text)
    return list(enumerate(text.split("\n"), 1))


READ = {".java": java, ".js": java, ".py": python, ".yml": yaml, ".yaml": yaml, ".json": data, ".mcmeta": data, ".bbmodel": data}


def wrong(s):
    """What is wrong with one text, as a list of reasons."""
    out = []
    bad = sorted({c for c in s if ord(c) > 127 and (c in TYPO or unicodedata.category(c)[0] in "LM") and unicodedata.category(c) != "Co"})
    if bad:
        out.append("not plain letters: " + " ".join(f"{c} U+{ord(c):04X}" for c in bad))
    if PLUGIN.search(s):
        out.append("plugin name in a message")
    for p, _ in NAMES:
        s = p.sub(" ", s)
    return out + [w for w, p in WORDS if p.search(s)]


def files(args):
    if args:
        for a in args:
            if os.path.isfile(a):
                yield a
            for d, _, names in os.walk(a):
                yield from (os.path.join(d, f) for f in sorted(names))
        return
    listed = subprocess.run(["git", "ls-files", "-co", "--exclude-standard", "--", *WHERE], cwd=ROOT, capture_output=True, text=True).stdout
    yield from (os.path.join(ROOT, f) for f in listed.splitlines())


def main(args):
    found = seen = 0
    for path in files(args):
        rel = os.path.relpath(path, ROOT) if os.path.abspath(path).startswith(ROOT) else path
        ext = os.path.splitext(path)[1]
        if ext not in KINDS or not os.path.isfile(path):
            continue
        rules = [re.compile(t) for p, t, _ in ALLOW if re.search(p, rel)]
        with open(path, encoding="utf-8") as f:
            texts = READ.get(ext, html)(f.read())
        seen += 1
        for line, s in texts:
            why = wrong(s)
            if why and not any(r.search(s) for r in rules):
                found += 1
                print(f"{rel}:{line}: {'; '.join(why)}\n    {s.strip()[:200]}")
    print(f"{seen} files, {found} findings")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
