#!/usr/bin/env python3
"""Print "x1 y1 x2 y2" of the app's accessibility overlay from `dumpsys window windows`."""
import re
import sys

package = sys.argv[1]
blocks = re.split(r"\n(?=\s*Window #\d+ )", sys.stdin.read())
for block in blocks:
    if "ACCESSIBILITY_OVERLAY" not in block or package not in block:
        continue
    frame = re.search(r"\bframe=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block) or re.search(
        r"mFrame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block
    )
    if frame:
        print(*frame.groups())
        sys.exit(0)
sys.exit(1)
