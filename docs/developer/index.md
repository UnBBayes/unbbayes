# Developer

Using UnBBayes from your own code, writing plug-ins, building and contributing.

!!! note "Pages copied from the old wiki"
    Most pages in this section come from the SourceForge wiki. They were updated for git and Maven in
    [issue #150](https://github.com/UnBBayes/unbbayes/issues/150); the plug-in sources they mention are under
    `modules/`. What is still open is listed in the [review notes](../wiki/README.md#review-notes).

## Using UnBBayes as a library

- [Using UnBBayes as a library](library.md): a tested Java example (load, compile, evidence, query,
  save) ([em português](../pt/biblioteca-java.md)).
- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (wiki): more examples, including MEBN.
- [Architecture](architecture.md): the core's packages and how they fit together
  ([em português](../pt/arquitetura.md)).
- [Action layer](action-layer.md): build, edit and query networks through named, validated, undoable
  actions with JSON in and out; the API behind the UnBBayes Assistant and the MCP server.
- [MCP server](mcp-server.md): use UnBBayes from Claude Code, Claude Desktop, ChatGPT, claude.ai and
  other MCP clients ([em português](../pt/servidor-mcp.md)); its [design](mcp-server-design.md).
- [When the docs go live](docs-on-release.md): the docs site deploys only when a release is published.
- [Releasing the web editor](web-release.md): version numbers, changelog, artifacts and the release
  checklist for `web/`.
- [Hosting the public web copy](web-hosting.md): the settings the running service keeps, and how a
  release is built, deployed, checked and rolled back.
- [Assistant lessons](assistant-lessons.md): how lessons are written and checked, and how to add one.
- [Assistant evaluation](assistant-evaluation.md): graded tasks that measure how well a model answers
  through the UnBBayes Assistant, and the latest results.
- [Learning benchmark](learning-benchmark.md): structure learning measured on known networks against
  pgmpy, with the [latest results](learning-benchmark-results.md).

## Plug-ins

- [Plug-ins: overview](plugins.md): JPF, `plugin.xml`, the extension points, the modules and how to
  build them ([em português](../pt/plugins.md)).
- [Move your plug-in from UnBBayes 4 to 5](migrate-plug-in-to-5.md): Java 21, the line in `plugin.xml`, and what changed in
  the core ([em português](../pt/migrar-plug-in-para-5.md)).
- [My first plug-in](../wiki/my-first-plug-in.md)
- [Building a plug-in with Maven](../wiki/building-a-plug-in-with-eclipse.md)

## Building and debugging

- [Contributing](contributing.md): from a copy of the code to a pull request, the tests on a machine without a display,
  and the programs that make the docs' pictures ([em português](../pt/contribuir.md)).
- Build from source: see [Install and run](../get-started/install.md#option-b-build-from-the-source-code).
- [Running UnBBayes in debug mode](../wiki/running-unbbayes-in-debug-mode.md)
- [Compatibility issue of OpenJDK and JPF](../wiki/compatibility-issue-of-openjdk-and-jpf.md)
- [Dependency to JUnit in old Protégé jars](../wiki/dependency-to-junit-in-old-protege-jars.md)
