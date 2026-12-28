#!/usr/bin/env python3
"""Query a uiautomator XML dump.

Usage:
  ui_find.py DUMP --texts            print every text and content description, joined by " | "
  ui_find.py DUMP text NEEDLE        exact text match
  ui_find.py DUMP desc NEEDLE        exact content-description match
  ui_find.py DUMP contains NEEDLE    substring match on text or content-description

A match prints the centre of its bounds as "x y" and exits 0. No match exits 1.
"""
import re
import sys
import xml.etree.ElementTree as ET

BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def main() -> int:
    dump, mode = sys.argv[1], sys.argv[2]
    nodes = list(ET.parse(dump).getroot().iter("node"))
    if mode == "--texts":
        values = []
        for node in nodes:
            for value in (node.get("text"), node.get("content-desc")):
                if value:
                    values.append(value)
        print(" | ".join(values))
        return 0
    # The app renders buttons in capitals (AppCompat allCaps), so matching ignores case.
    needle = sys.argv[3].casefold()
    for node in nodes:
        text = (node.get("text") or "").casefold()
        desc = (node.get("content-desc") or "").casefold()
        if mode == "text":
            hit = text == needle
        elif mode == "desc":
            hit = desc == needle
        elif mode == "contains":
            hit = needle in text or needle in desc
        else:
            raise SystemExit(f"unknown mode: {mode}")
        if not hit:
            continue
        bounds = BOUNDS.search(node.get("bounds") or "")
        if bounds is None:
            continue
        x1, y1, x2, y2 = (int(v) for v in bounds.groups())
        if x2 <= x1 or y2 <= y1:
            continue
        print((x1 + x2) // 2, (y1 + y2) // 2)
        return 0
    return 1


if __name__ == "__main__":
    sys.exit(main())
