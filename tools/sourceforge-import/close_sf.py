#!/usr/bin/env python3
"""Close the SourceForge tickets that moved to GitHub, each with a pointer to its issue (#188).

Rommel (2026-12-12, dashboard answer on PR #305): the open tickets were already copied to GitHub
issues, so on SourceForge each one gets a comment with its GitHub issue and is closed. The forums
and news stay on SourceForge for history, read-only (see "Read-only steps" below).

The ticket -> issue map is ``github-issues.json`` (written by import_sf.py when it created the
issues). For each entry this script:

1. reads the ticket from the public SourceForge REST API;
2. skips it if it is already closed and already carries the pointer comment;
3. otherwise posts the pointer comment (unless one is already there) and sets the status to
   ``closed``.

Usage:
    python3 tools/sourceforge-import/close_sf.py                 # dry run: print what would change
    SF_BEARER_TOKEN=... python3 tools/sourceforge-import/close_sf.py --apply

``--apply`` needs a SourceForge OAuth bearer token of a project admin, made at
https://sourceforge.net/auth/oauth/ and passed only in the environment. The script never prints,
stores or logs it. Running it is Rommel's step: it changes the live SourceForge project.

Read-only steps (SourceForge admin, by hand; Allura permissions, check the labels on the page):
- Admin -> Tools -> Bugs / Feature Requests / Support Requests -> Permissions: remove every role
  from "post", "create" and "unmoderated_post", so no one can open tickets or comment.
- Admin -> Tools -> Discussion -> Permissions: the same for "post" and "unmoderated_post";
  existing threads stay readable.
- News (blog) already takes posts only from admins; leave it as it is.
- Optionally pin a forum post and set the project summary to point at https://unbbayes.org.
"""
import argparse
import json
import os
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

SF = "https://sourceforge.net"
PROJECT = "unbbayes"
API = f"{SF}/rest/p/{PROJECT}"
REPO = "UnBBayes/unbbayes"
USER_AGENT = "unbbayes-sourceforge-close/1.0 (+https://github.com/UnBBayes/unbbayes)"
MAP_FILE = Path(__file__).resolve().parent / "github-issues.json"
CLOSED = "closed"


def issue_url(number):
    return f"https://github.com/{REPO}/issues/{number}"


def pointer_text(number):
    """The comment each SourceForge ticket gets: where it lives now, and that SF is read-only."""
    return (f"This ticket moved to GitHub: {issue_url(number)}\n\n"
            "UnBBayes left SourceForge, and its trackers are read-only now. Please follow and "
            "comment on the GitHub issue. Project home: https://unbbayes.org")


def has_pointer(posts, number):
    """True if any post already links this ticket's GitHub issue (so a rerun adds no duplicate)."""
    url = issue_url(number)
    return any(url in (p.get("text") or "") for p in posts)


def plan(ticket, posts, number):
    """The actions one ticket needs: a subset of ["comment", "close"], in that order."""
    actions = []
    if not has_pointer(posts, number):
        actions.append("comment")
    if ticket.get("status") != CLOSED:
        actions.append("close")
    return actions


class Client:
    """Minimal SourceForge (Allura) REST client. Reads are anonymous; writes need the token."""

    def __init__(self, token=None, delay=0.5):
        self.token = token
        self.delay = delay

    def _request(self, url, data=None):
        headers = {"User-Agent": USER_AGENT}
        body = None
        if data is not None:
            if not self.token:
                raise RuntimeError("writing to SourceForge needs SF_BEARER_TOKEN")
            headers["Authorization"] = f"Bearer {self.token}"
            body = urllib.parse.urlencode(data).encode()
        req = urllib.request.Request(url, data=body, headers=headers)
        with urllib.request.urlopen(req, timeout=60) as resp:
            raw = resp.read().decode("utf-8")
        time.sleep(self.delay)
        return json.loads(raw) if raw.strip() else {}

    def ticket(self, mount, num):
        return self._request(f"{API}/{mount}/{num}")["ticket"]

    def posts(self, mount, thread_id):
        # One page with every post (the default page holds 25), so the pointer check sees them all.
        data = self._request(f"{API}/{mount}/_discuss/thread/{thread_id}/?limit=500")
        return data.get("thread", {}).get("posts", [])

    def comment(self, mount, thread_id, text):
        self._request(f"{API}/{mount}/_discuss/thread/{thread_id}/new", {"text": text})

    def close(self, mount, num):
        self._request(f"{API}/{mount}/{num}/save", {"ticket_form.status": CLOSED})


def run(client, mapping, apply, out=print):
    """Walk the map; print one line per ticket; return a count of each action taken or planned."""
    counts = {"comment": 0, "close": 0, "done": 0}
    for key, number in sorted(mapping.items(), key=lambda kv: (kv[0].split("/")[0], int(kv[0].split("/")[1]))):
        mount, num = key.split("/")
        ticket = client.ticket(mount, num)
        thread_id = ticket["discussion_thread"]["_id"]
        actions = plan(ticket, client.posts(mount, thread_id), number)
        if not actions:
            counts["done"] += 1
            out(f"{key}: already closed with a pointer to #{number}")
            continue
        verb = "" if apply else "would "
        out(f"{key} -> #{number}: {verb}{' and '.join(actions)}")
        for action in actions:
            counts[action] += 1
            if apply and action == "comment":
                client.comment(mount, thread_id, pointer_text(number))
            elif apply and action == "close":
                client.close(mount, num)
    return counts


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--apply", action="store_true", help="change SourceForge (default: dry run)")
    ap.add_argument("--map", type=Path, default=MAP_FILE, help="ticket -> GitHub issue map")
    args = ap.parse_args(argv)
    token = os.environ.get("SF_BEARER_TOKEN")
    if args.apply and not token:
        sys.exit("--apply needs SF_BEARER_TOKEN in the environment")
    mapping = json.loads(args.map.read_text(encoding="utf-8"))
    counts = run(Client(token if args.apply else None), mapping, args.apply)
    mode = "applied" if args.apply else "dry run"
    print(f"{mode}: {counts['comment']} comments, {counts['close']} closes, "
          f"{counts['done']} already done, {len(mapping)} tickets")


if __name__ == "__main__":
    main()
