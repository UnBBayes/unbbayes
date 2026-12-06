# UnBBayes MCP server: use UnBBayes from an LLM

The UnBBayes MCP server lets an LLM app that speaks the
[Model Context Protocol](https://modelcontextprotocol.io) (Claude Code, Claude Desktop, IDE
assistants, agents) build and query Bayesian networks with UnBBayes. When a question needs a
probability ("I tested positive; how likely is the disease?"), the model builds or opens a network,
enters the evidence and quotes the numbers UnBBayes computes, instead of guessing them.

It runs on your machine, reads and writes files only in the folders you give it, and sends nothing
anywhere. (Decision 7 of the [LLM plan](../project/llm-plan.md): local first; a hosted server comes
later.)

## 1. Get it

**Download (no Maven).** Each release on the
[releases page](https://github.com/UnBBayes/unbbayes/releases) has these zips (issue #739):

| File | For | Needs Java? |
|---|---|---|
| `unbbayes-mcp-<version>-macos-aarch64.zip` | Mac with Apple silicon (M1 and later) | no, Java is inside |
| `unbbayes-mcp-<version>-macos-x64.zip` | Mac with Intel | no |
| `unbbayes-mcp-<version>-linux-x64.zip` | Linux, 64-bit Intel/AMD | no |
| `unbbayes-mcp-<version>-windows-x64.zip` | Windows, 64-bit | no |
| `unbbayes-mcp-<version>.zip` | any system with Java 17 or later | yes |

Unzip it somewhere that stays (for example `~/Applications/unbbayes-mcp` or
`C:\Program Files\unbbayes-mcp`). The folder holds the launcher (`unbbayes-mcp` on macOS and
Linux, `unbbayes-mcp.cmd` on Windows), the server (`unbbayes-mcp.jar` and `lib/`), a `README.txt`
and, in the per-system zips, `runtime/`, the Java the server runs on. Check that it starts:

```sh
~/Applications/unbbayes-mcp/unbbayes-mcp --help
```

On macOS, if the system refuses to run it because it was downloaded from the internet, run
`xattr -dr com.apple.quarantine ~/Applications/unbbayes-mcp` once.

**Or build it from the source.** You need Java 17 or later (21 recommended) and Maven, and a clone
of the repository:

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -q -DskipTests install
cd mcp
mvn -q -DskipTests package
```

This makes `mcp/target/unbbayes-mcp.jar` with its libraries in `mcp/target/lib/`. Keep the two
together. To make the zips yourself, see [Making the downloads](#making-the-downloads).

## 2. Pick a folder for your networks

The server only opens and saves files inside the folders you name with `--root`. Make one, and
copy some examples into it if you like:

```sh
mkdir -p ~/bayes-networks
cp ../examples/bn/net/asia.net ../examples/bn/net/car_buyer.net ~/bayes-networks/
```

## 3. Register it in your client

**Claude Code.** Add it with the `claude mcp add` command (check `claude mcp add --help` for the
options of your version), using absolute paths. With a download, give the launcher:

```sh
claude mcp add unbbayes -- ~/Applications/unbbayes-mcp/unbbayes-mcp --root ~/bayes-networks
```

(on Windows, `C:\path\to\unbbayes-mcp\unbbayes-mcp.cmd --root C:\Users\you\bayes-networks`).
With a build from the source, give `java` and the jar:

```sh
claude mcp add unbbayes -- java -Djava.awt.headless=true \
  -jar /absolute/path/to/unbbayes/mcp/target/unbbayes-mcp.jar \
  --root /absolute/path/to/bayes-networks
```

**Claude Desktop, as an extension (one click).** Build the extension file, then open it:

```sh
cd mcp
mvn -q verify            # builds the server and runs its tests
extension/build.sh       # needs Node.js; writes target/unbbayes.mcpb
open target/unbbayes.mcpb   # macOS; on Windows or Linux, double-click the file
```

Claude Desktop shows an install dialog. Pick your networks folder there (the default is
`Documents`), and turn on **Read-only** if the model should never edit or save a network. You
change both later under Settings → Extensions → UnBBayes. The extension uses the Claude plan you
are signed in with: no API key.

It still needs Java 17 or later on your computer (it does not ship one). Its launcher looks in
`UNBBAYES_JAVA`, `JAVA_HOME`, `/usr/libexec/java_home` (macOS), SDKMAN, Homebrew and the `PATH`, in
that order; if it finds none, the extension's log says what to install. To use a particular Java,
set `UNBBAYES_JAVA` to its `java` program.

**Claude Desktop by hand, and other clients,** take a JSON entry in their MCP settings file (in
Claude Desktop: Settings → Developer → Edit Config, which opens `claude_desktop_config.json`; for
other clients see their documentation). With a download:

```json
{
  "mcpServers": {
    "unbbayes": {
      "command": "/Users/you/Applications/unbbayes-mcp/unbbayes-mcp",
      "args": ["--root", "/Users/you/bayes-networks"]
    }
  }
}
```

On Windows, `"command"` is the `.cmd` file, with doubled backslashes in JSON
(`"C:\\Program Files\\unbbayes-mcp\\unbbayes-mcp.cmd"`). Restart Claude Desktop afterwards.
With a build from the source:

```json
{
  "mcpServers": {
    "unbbayes": {
      "command": "java",
      "args": [
        "-Djava.awt.headless=true",
        "-jar", "/absolute/path/to/unbbayes/mcp/target/unbbayes-mcp.jar",
        "--root", "/absolute/path/to/bayes-networks"
      ]
    }
  }
}
```

Add `--read-only` to the arguments if the model should only open and query networks, never edit or
save one.

## 4. Ask

Some things to try:

- "1% of people have the disease. The test detects it 90% of the time and gives a false positive 5%
  of the time. I tested positive: what is the chance I have it? Build the network in UnBBayes."
  The model calls `new_network`, `add_node`, `add_edge`, `set_cpt` and `query`, and should answer
  about 15.4%, the number UnBBayes returns.
- "Open asia.net. What is the probability of tuberculosis for someone who visited Asia?" (5%)
- "In car_buyer.net, which test should I do first?" (`expected_utilities`: transmission, 42.8)
- "Are smoking and a visit to Asia independent in asia.net? And if we know the X-ray result?"
  (`d_separated`)
- "Save the network as disease.net." Then open it in the UnBBayes editor.

The model sees each tool's description, which tells it to use the numbers UnBBayes returns and to
ask you for probabilities it doesn't have. A table it had to leave at its default is flagged in
every result ("still defaults"), so you can tell when numbers are not yet yours.

## Tools

The tools are the actions of the [action layer](action-layer.md), one each, with an optional
`network` argument (the id that `new_network` and `open_network` return; without it, the network
used last). See the action layer page for the arguments, and the
[server's README](https://github.com/UnBBayes/unbbayes/blob/main/mcp/README.md) for the options,
limits and protocol details.

## Troubleshooting

- **The client says the server failed to start.** Run the same command (the launcher, or
  `java ... --root ...`) yourself in a terminal: errors (a wrong path, a missing `lib/` folder, an
  old Java) are printed on stderr. The launcher uses, in order, `UNBBAYES_JAVA`, the `runtime/`
  folder next to it, `JAVA_HOME`, then the usual install places and the `PATH`.
- **The extension does not start in Claude Desktop.** Open Settings → Extensions → UnBBayes and
  read its log. "no Java 17 or later found" means the launcher found no Java; install one or set
  `UNBBAYES_JAVA`. To try the launcher yourself, unzip the `.mcpb` file and run
  `server/unbbayes-mcp --help`.
- **`path_not_allowed`.** The file is outside the `--root` folders. Move it in, or add another
  `--root`.
- **`timeout`.** The network is too big for the time limit (`--timeout-seconds`, 30 by default).

## Making the downloads

`tools/release/mcp/` builds the zips from a built server (`mvn -DskipTests install` at the root,
then `mvn package` in `mcp/`):

```sh
tools/release/mcp/package.sh zip                   # unbbayes-mcp-<version>.zip (needs Java 17+)
tools/release/mcp/package.sh jlink macos-aarch64   # with a Java runtime for this machine
tools/release/mcp/smoke-test.sh target/mcp-release/unbbayes-mcp-<version>-macos-aarch64 --no-system-java
```

The zips land in `target/mcp-release/`. `jlink` copies only the Java modules the server needs:
those `jdeps` finds in the jar and `lib/` (`java.base`, `java.desktop`, `java.management`,
`java.naming`, `java.prefs`, `java.rmi`, `java.sql`, `jdk.xml.dom`), plus locale data for English
and Portuguese, extra charsets, `jdk.zipfs`, `jdk.httpserver` (for `--http`) and `jdk.crypto.ec`.
The runtime is about 50 MB. To build for another system, give that system's JDK as a third
argument, of exactly the same release as the JDK that runs `jlink`; `fetch-jdk.sh` downloads one
from Adoptium and checks its SHA-256:

```sh
jdk=$(tools/release/mcp/fetch-jdk.sh windows x64 /tmp/jdks jdk-21.0.13.1+2)
tools/release/mcp/package.sh jlink windows-x64 "$jdk"
```

`smoke-test.sh` unpacks nothing: give it an unzipped folder. It starts the launcher, sends
`initialize`, `tools/list`, `open_network` (asia.net) and `query` over stdin, and checks the
answers; `--no-system-java` hides the system's Java and checks that the server ran on the bundled
`runtime/`. The **MCP packages** workflow (`.github/workflows/mcp-packages.yml`) builds every zip
on Linux and runs the smoke test on Linux, Windows and macOS; its zips are kept as workflow
artifacts. Releases attach the zips by hand, from the Mac.

`tools/release/mcp/server.json` is a draft entry for the
[MCP registry](https://github.com/modelcontextprotocol/registry), not submitted yet. For a server
like this one the registry accepts only the `.mcpb` extension, hosted on a GitHub release, with
its SHA-256 (`registryType: mcpb`), not the zips. Before submitting, set `identifier` to the
release's `.mcpb` URL, `fileSha256` to `shasum -a 256` of that file (the draft has zeros), and
`version` to the extension's version; then publish with the registry's `mcp-publisher` tool, which
signs in as the UnBBayes GitHub organization.

A Portuguese version of the install steps is [Usar o UnBBayes a partir de um LLM](../pt/servidor-mcp.md).
