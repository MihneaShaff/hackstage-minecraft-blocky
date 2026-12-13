#!/usr/bin/env python3
"""Adds the texts of this version to text-history.txt, the list of every version we shipped.

    python3 plugins/nibiru-ui/tools/text_history.py           after every change of a yml file in src/main/resources
    python3 plugins/nibiru-ui/tools/text_history.py --all     every version in the git history too

A file on a server that is in the list was never edited there, so a new jar may replace it (Content.update). The build
fails while the list misses the current texts. Lines are only ever added.
"""
import hashlib, subprocess, sys
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
LIST = RES / "text-history.txt"
FILES = ["config.yml", "festival.yml", "menus.yml", "lang/ro.yml", "lang/en.yml"]


def fingerprint(text):      # the same as Content.fingerprint
    return hashlib.sha256(text.replace("\r", "").rstrip().encode()).hexdigest()[:16]


def git(*a):
    return subprocess.run(["git", *a], cwd=RES, capture_output=True, check=True).stdout.decode()


lines = LIST.read_text().splitlines() if LIST.exists() else ["# Every version of our text files that was ever shipped, see tools/text_history.py"]
for f in FILES:
    texts = [git("show", f"{c}:./{f}") for c in git("log", "--all", "--reverse", "--format=%H", "--diff-filter=AM", "--", f).split()] if "--all" in sys.argv else []
    for text in texts + [(RES / f).read_text()]:
        line = f"{fingerprint(text)} {f}"
        if line not in lines: lines.append(line)
LIST.write_text("\n".join(lines) + "\n")
print(len(lines) - 1, "versions")
