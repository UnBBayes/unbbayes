#!/usr/bin/env python3 -I
"""Builds a scoring input (the item's context fields plus a script) for either harness.

Usage: python3 -I make_input.py ITEM_ID SCRIPT_FILE > input.json
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))


def build(item_id, script):
    items = json.load(open(os.path.join(HERE, "items_structured.json"), encoding="utf-8"))
    d = dict(items[item_id])
    d["id"] = item_id
    d["script"] = script
    return d


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    json.dump(build(sys.argv[1], open(sys.argv[2], encoding="utf-8").read()), sys.stdout, indent=1)
    print()
