#!/usr/bin/env python3
"""Puts TitleLine.TEXT where the title screen draws the game's version (bottom left), as one commit
in work/client. Run by .github/workflows/strip.yml after ./chromium setup; does nothing if the tree
already has it. Prints the screen's code and fails if it can't find the line."""
import re
import subprocess
import sys
from pathlib import Path

TREE = Path(sys.argv[1] if len(sys.argv) > 1 else "work/client")
FILE = TREE / "src/main/java/net/minecraft/client/gui/screens/TitleScreen.java"
HOOK = "chromium.client.TitleLine.TEXT"

text = FILE.read_text(encoding="utf-8")
if HOOK in text:
    print("title_line: already in place")
    sys.exit(0)
lines = text.split("\n")
decl = None
for i, line in enumerate(lines):
    m = re.search(r'\bString\s+(\w+)\s*=\s*"Minecraft "', line)
    if m:
        decl = (i, m.group(1))
        break
if decl is None:
    for i, line in enumerate(lines):
        if "Minecraft " in line or "getCurrentVersion" in line or "height - 10" in line:
            print(f"{i + 1}: {line}")
    sys.exit("title_line: no `String x = \"Minecraft \"...` in TitleScreen.java")
start, name = decl
use = None
for i in range(start + 1, min(start + 40, len(lines))):
    if re.search(r"\b" + re.escape(name) + r"\b", lines[i]) and "height - 10" in lines[i] and "=" not in lines[i].split(name)[0][-3:]:
        use = i
        break
if use is None:
    print("\n".join(f"{i + 1}: {l}" for i, l in enumerate(lines[start : start + 40], start)))
    sys.exit("title_line: no draw of the version string at height - 10")
indent = re.match(r"\s*", lines[use]).group(0)
lines[use] = re.sub(r"\b" + re.escape(name) + r"\b", HOOK, lines[use], count=1)
lines[use : use + 1] = [
    indent + "// Chromium start: the bottom-left line says who made this copy",
    lines[use],
    indent + "// Chromium end",
]
FILE.write_text("\n".join(lines), encoding="utf-8")
subprocess.run(["git", "-C", str(TREE), "add", str(FILE.relative_to(TREE))], check=True)
subprocess.run(
    ["git", "-C", str(TREE), "-c", "user.name=strip", "-c", "user.email=strip@localhost",
     "commit", "-q", "-m", "gui: The title screen's bottom-left line says who made this copy"],
    check=True)
print(f"title_line: drew {HOOK} in place of {name} at line {use + 2}")
