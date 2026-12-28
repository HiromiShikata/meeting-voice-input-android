#!/usr/bin/env python3
"""Prints the meeting field text of a UI dump as code points and what it misses from the sentence."""
import base64
import difflib
import sys
import unicodedata
import xml.etree.ElementTree as ET


def plain(value):
    return "".join(c for c in value if unicodedata.category(c)[0] not in "PZC")


with open(sys.argv[2], "rb") as source:
    expected = base64.b64decode(source.read()).decode("utf-8")
for node in ET.parse(sys.argv[1]).getroot().iter("node"):
    if (node.get("resource-id") or "").endswith("meeting_input"):
        text = node.get("text") or ""
        if text == "Meeting notes":
            text = ""
        want, got = plain(expected), plain(text)
        verdict = "EMPTY" if not text else "MATCH" if got == want else "DIFF"
        print("FIELD", verdict, "len=%d" % len(text), ascii(text))
        print("EXPECTED", ascii(expected))
        for tag, i1, i2, j1, j2 in difflib.SequenceMatcher(None, want, got, autojunk=False).get_opcodes():
            if tag != "equal":
                print("CHANGE", tag, "expected[%d:%d]=%s" % (i1, i2, ascii(want[i1:i2])), "got=%s" % ascii(got[j1:j2]))
        sys.exit(0)
print("FIELD NOT_FOUND")
