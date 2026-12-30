#!/usr/bin/env python3
"""The plug-ins of the desktop app: which ZIPs they come from, and whether all of them are in it (issues #2964, #2974).
Standard library only. build-plugins.sh and package.sh call it.

    plugins.py fetch <zips>                       downloads the published ZIP of every supported plug-in into <zips>
    plugins.py assemble <zips> <plugins> [--published]
                                                  unpacks the ZIPs of the supported plug-ins into <plugins>
    plugins.py install <plugins> <app plugins>    copies them next to the Core's own plug-ins in the app
    plugins.py check <app> <core dist zip> <plugins>
                                                  fails unless the app has exactly the Core's plug-ins and those

The supported plug-ins are the tier "supported" of tools/release/announce/plugins.tsv. The published ZIP of each one, its
release tag, version and SHA-256, is in tools/release/announce/published.tsv. A ZIP is used only if its SHA-256 is the
one in that list, and it is downloaded only from this repository's releases.

A ZIP can hold more than one plug-in: the MEBN one also holds the UBF reader and the Identity node, as folders of their
own. Someone who installs the ZIP by hand gets all of them, so the app gets all of them too. assemble writes folders.tsv
into <plugins>: one line per plug-in folder, with its id, its version and the ZIP it comes from.
"""
import fnmatch
import glob
import hashlib
import os
import re
import shutil
import sys
import urllib.request
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ANNOUNCE = os.path.join(os.path.dirname(HERE), "announce")
RELEASES = "https://github.com/UnBBayes/unbbayes/releases/download"
FOLDERS = "folders.tsv"
# the new MEBN editor has no ZIP of its own: it is a folder of MEBN's (#2967)
MEBN, EDITOR = "unbbayes.prs.mebn", "unbbayes.prs.mebn.editor"


class Problem(Exception):
    """Something that must stop the build; its text is for the person who reads the log."""


def rows(name):
    """The lines of a table in tools/release/announce, split at the tabs, without the comments."""
    with open(os.path.join(ANNOUNCE, name), encoding="utf-8") as f:
        return [line.rstrip("\r\n").split("\t") for line in f if line.strip() and not line.startswith("#")]


def supported():
    return [row[0] for row in rows("plugins.tsv") if row[1] == "supported"]


def pins():
    """The published ZIP of each supported plug-in: id -> (version, release tag, SHA-256)."""
    published = {}
    for row in rows("published.tsv"):
        if len(row) != 4 or not re.fullmatch("[0-9a-f]{64}", row[3]):
            raise Problem("published.tsv: not <artifactId> <version> <tag> <SHA-256>: %s" % " ".join(row))
        if row[0] in published:
            raise Problem("published.tsv names %s twice" % row[0])
        published[row[0]] = tuple(row[1:])
    result = {}
    for plugin in supported():
        if plugin not in published:
            raise Problem("%s is a supported plug-in, but published.tsv has no published ZIP for it" % plugin)
        if published[plugin][0].endswith("-SNAPSHOT"):
            raise Problem("published.tsv: %s %s is not a published version" % (plugin, published[plugin][0]))
        result[plugin] = published[plugin]
    return result


def sha256(path):
    with open(path, "rb") as f:
        return hashlib.sha256(f.read()).hexdigest()


def download(url, path):
    """Saves url to path, in up to three tries."""
    for attempt in (1, 2, 3):
        try:
            with urllib.request.urlopen(url, timeout=60) as answer, open(path, "wb") as f:
                shutil.copyfileobj(answer, f)
            return
        except OSError as e:
            if attempt == 3:
                raise Problem("could not download %s: %s" % (url, e))


def fetch(zips):
    """Downloads the published ZIPs. One that is already in the folder with the right SHA-256 is kept."""
    os.makedirs(zips, exist_ok=True)
    for plugin, (version, tag, sha) in pins().items():
        name = "%s-%s-dist.zip" % (plugin, version)
        path = os.path.join(zips, name)
        if not (os.path.isfile(path) and sha256(path) == sha):
            download("%s/%s/%s" % (RELEASES, tag, name), path)
        if sha256(path) != sha:
            raise Problem("%s from %s has the SHA-256 %s, published.tsv says %s" % (name, tag, sha256(path), sha))
    print("plugins.py: %d published ZIPs in %s, each with its SHA-256 checked" % (len(pins()), zips))


def identity(plugin_xml):
    """The id and version in a plugin.xml."""
    text = re.sub("<!--.*?-->", "", plugin_xml.decode("utf-8", "replace"), flags=re.S)
    tag = re.search(r"<plugin\b[^>]*>", text)
    values = [re.search(r'\b%s\s*=\s*"([^"]+)"' % key, tag.group(0)) if tag else None for key in ("id", "version")]
    if None in values:
        raise Problem("a plugin.xml without an id or a version")
    return values[0].group(1), values[1].group(1)


def contents(path):
    """The plug-in folders of a ZIP: folder -> {file name inside the ZIP: content}. A folder has a plugin.xml."""
    folders = {}
    with zipfile.ZipFile(path) as z:
        for name in z.namelist():
            if name.startswith("/") or "\\" in name or ".." in name.split("/"):
                raise Problem("%s: unsafe file name %s" % (os.path.basename(path), name))
            if "/" not in name:
                raise Problem("%s: %s is not in a plug-in's folder" % (os.path.basename(path), name))
            if not name.endswith("/"):
                folders.setdefault(name.split("/")[0], {})[name] = z.read(name)
    for folder, content in folders.items():
        if folder + "/plugin.xml" not in content:
            raise Problem("%s: the folder %s has no plugin.xml" % (os.path.basename(path), folder))
    return folders


def assemble(zips, plugins, published=False):
    """Unpacks the ZIP of every supported plug-in into the folder plugins, which is made anew."""
    pinned = pins() if published else {}
    owner, files, ids = {}, {}, {}   # by folder: its ZIP and its files; by plug-in id: (folder, version)
    for plugin in supported():
        if published:
            path = os.path.join(zips, "%s-%s-dist.zip" % (plugin, pinned[plugin][0]))
            if not os.path.isfile(path) or sha256(path) != pinned[plugin][2]:
                raise Problem("%s is missing, or it is not the published file" % path)
        else:
            found = glob.glob(os.path.join(glob.escape(zips), plugin + "-[0-9]*-dist.zip"))
            if len(found) != 1:
                raise Problem("%d ZIPs of %s in %s, expected one" % (len(found), plugin, zips))
            path = found[0]
        name, versions = os.path.basename(path), {}
        for folder, content in contents(path).items():
            if files.get(folder, content) != content:
                raise Problem("%s and %s both hold the folder %s, with different files" % (owner[folder], name, folder))
            found_id, version = identity(content[folder + "/plugin.xml"])
            if ids.get(found_id, (folder,))[0] != folder:
                raise Problem("%s and %s both hold the plug-in %s" % (owner[ids[found_id][0]], name, found_id))
            if published and version.endswith("-SNAPSHOT"):
                raise Problem("%s holds %s %s, which is not a published version" % (name, found_id, version))
            owner.setdefault(folder, name)
            files[folder], ids[found_id], versions[found_id] = content, (folder, version), version
        if plugin not in versions:
            raise Problem("%s does not hold the plug-in %s" % (name, plugin))
        # a ZIP built from the checkout carries the new MEBN editor (#2967); the MEBN published today rightly has none
        if plugin == MEBN and not published:
            held = contents(path).get(EDITOR, {})
            # the jar's name has the Maven version, which may say -SNAPSHOT where the descriptor doesn't
            lacking = [f for f, pattern in (("plugin.xml", "plugin.xml"), ("its jar", EDITOR + "-*.jar"))
                       if not fnmatch.filter(held, "%s/%s" % (EDITOR, pattern))]
            if lacking:
                raise Problem("%s lacks the new MEBN editor (%s/%s): package the module %s before MEBN's ZIP is made, as "
                              "build-plugins.sh does" % (name, EDITOR, " and ".join(lacking), EDITOR))
        if published and versions[plugin] != pinned[plugin][0]:
            raise Problem("%s holds version %s, published.tsv says %s" % (name, versions[plugin], pinned[plugin][0]))
    shutil.rmtree(plugins, ignore_errors=True)
    os.makedirs(plugins)
    for content in files.values():
        for name, data in content.items():
            path = os.path.join(plugins, *name.split("/"))
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "wb") as f:
                f.write(data)
    with open(os.path.join(plugins, FOLDERS), "w", encoding="utf-8", newline="\n") as f:
        for found_id, (folder, version) in sorted(ids.items()):
            f.write("\t".join((folder, found_id, version, owner[folder])) + "\n")
    print("plugins.py: %d plug-ins from %d %s ZIPs in %s"
          % (len(ids), len(supported()), "published" if published else "built", plugins))


def assembled(plugins):
    """What assemble put into the folder plugins: folder -> plug-in id."""
    path = os.path.join(plugins, FOLDERS)
    if not os.path.isfile(path):
        raise Problem("no %s: run tools/release/desktop/build-plugins.sh first" % path)
    with open(path, encoding="utf-8") as f:
        lines = [line.rstrip("\n").split("\t") for line in f]
    for plugin in supported():
        if plugin not in [line[1] for line in lines]:
            raise Problem("supported plug-in %s is missing from %s" % (plugin, plugins))
    return {line[0]: line[1] for line in lines}


def in_folder(plugins):
    """The plug-ins in a plug-ins folder: folder -> plug-in id."""
    found = {}
    for path in glob.glob(os.path.join(glob.escape(plugins), "*", "plugin.xml")):
        with open(path, "rb") as f:
            found[os.path.basename(os.path.dirname(path))] = identity(f.read())[0]
    return found


def install(plugins, target):
    """Copies the assembled plug-ins into the app's plug-ins folder; none may replace one of the Core's."""
    core = in_folder(target)
    for folder, plugin in assembled(plugins).items():
        if folder in core or plugin in core.values():
            raise Problem("the plug-in %s (folder %s) is already one of the Core's own" % (plugin, folder))
        shutil.copytree(os.path.join(plugins, folder), os.path.join(target, folder))


def check(app, dist, plugins):
    """Fails unless the app has exactly the plug-ins of the Core's dist zip and the assembled ones."""
    homes = [path for path in glob.glob(os.path.join(glob.escape(app), "**", "plugins"), recursive=True)
             if in_folder(path)]
    if len(homes) != 1:
        raise Problem("%d plug-ins folders in %s, expected one" % (len(homes), app))
    with zipfile.ZipFile(dist) as z:
        names = [re.fullmatch(r"[^/]+/plugins/([^/]+)/plugin\.xml", name) for name in z.namelist()]
    want = {name.group(1) for name in names if name} | set(assembled(plugins))
    have = set(in_folder(homes[0]))
    if want - have:
        raise Problem("missing from the app: %s" % ", ".join(sorted(want - have)))
    if have - want:
        raise Problem("in the app, but neither the Core's nor from a supported ZIP: %s" % ", ".join(sorted(have - want)))
    print("plugins.py: OK, the app has all %d plug-ins and no other" % len(have))


def main(args):
    commands = {("fetch", 2): fetch, ("assemble", 3): assemble, ("install", 3): install, ("check", 4): check}
    published = "--published" in args
    args = [a for a in args if a != "--published"]
    command = commands.get((args[0] if args else "", len(args)))
    if not command or (published and command is not assemble):
        print(__doc__, file=sys.stderr)
        return 2
    try:
        command(*args[1:], **({"published": True} if published else {}))
    except Problem as e:
        print("plugins.py: %s" % e, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
