# Plug-in load check

`check-plugins.sh` checks that every plug-in works **the way users install it**: as a ZIP extracted into the
`plugins` folder of an unpacked UnBBayes download (issue #409, release bar #408). Runs from an IDE or from
Maven put every class on the class path, so they hide packaging mistakes such as a `plugin.xml` that names a
jar the build doesn't make.

```sh
tools/plugin-check/check-plugins.sh            # build the core download and every module's ZIP, then check
tools/plugin-check/check-plugins.sh --no-build # check the ZIPs already built
```

For each module that `modules/pom.xml` builds, the script:

1. extracts the module's ZIP, and the ZIPs of the plug-ins it imports, into a fresh copy of the download;
2. runs `unbbayes.tools.PluginLoadCheck` (in `src/test/java`). It starts the plug-in framework (JPF) as
   UnBBayes does, then checks three things:
   - each of the ZIP's plug-ins is registered;
   - JPF's integrity check reports no error;
   - every class its extensions name loads through the plug-in's own class loader.

It prints `OK`, `FAIL` with the reasons, or `SKIP` (a ZIP without `plugin.xml`, i.e. a stand-alone program),
and lists modules that produce no ZIP. It exits 1 if a plug-in fails. On a laptop it takes under 20 seconds
after Maven has its dependencies. CI runs it in the `plugins` job of `.github/workflows/build.yml`.

Everything goes into `target/plugin-check/` (one folder per checked ZIP, with the JVM's `check.err`).

## Known failures

`known-failures.txt` lists plug-ins that are known to fail, one per line with the open issue that
fixes them (for example `unbbayes.prs.medg #453`). The check reports them as **KNOWN** and still
passes, so CI stays green while the fix is open. When a listed plug-in loads again, the check fails
with **FIXED** until its line is removed, so the list can't go stale. Add a line only together
with an open issue.
