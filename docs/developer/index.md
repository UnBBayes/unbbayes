# Developer

Using UnBBayes from your own code, writing plug-ins, building and contributing.

!!! note "Pages copied from the old wiki"
    Most pages in this section come from the SourceForge wiki. They were updated for git and Maven in
    [issue #150](https://github.com/UnBBayes/unbbayes/issues/150); the plug-in sources they mention are under
    `modules/` once [PR #144](https://github.com/UnBBayes/unbbayes/pull/144) is merged. What is still open is
    listed in the [review notes](../wiki/README.md#review-notes).

## Using UnBBayes as a library

- [Using UnBBayes as a library](library.md): a tested Java example (load, compile, evidence, query,
  save), Python with JPype or text mode, and the MCP prototype in review.
- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (wiki): more examples, including MEBN.
- [Architecture](architecture.md): the core's packages and how they fit together.

## Plug-ins

- [Plug-ins: overview](plugins.md): JPF, `plugin.xml`, the extension points, the modules and how to
  build them.
- [My first plug-in](../wiki/my-first-plug-in.md)
- [Building a plug-in with Maven](../wiki/building-a-plug-in-with-eclipse.md)

## Building and debugging

- Build from source: see [Install and run](../get-started/install.md#option-b-build-from-the-source-code).
- [Running UnBBayes in debug mode](../wiki/running-unbbayes-in-debug-mode.md)
- [Compatibility issue of OpenJDK and JPF](../wiki/compatibility-issue-of-openjdk-and-jpf.md)
- [Dependency to JUnit in old Protégé jars](../wiki/dependency-to-junit-in-old-protege-jars.md)

## Planned

Tracked in [issue #151](https://github.com/UnBBayes/unbbayes/issues/151):

- Writing and testing a plug-in with Maven, without Eclipse.
- Contributing: the workflow, running the GUI tests headless, the screenshot capture harness.
