# UnBBayes MCP server: use UnBBayes from an LLM

The UnBBayes MCP server lets an LLM app that speaks the
[Model Context Protocol](https://modelcontextprotocol.io) (Claude Code, Claude Desktop, IDE
assistants, agents) build and query Bayesian networks with UnBBayes. When a question needs a
probability ("I tested positive; how likely is the disease?"), the model builds or opens a network,
enters the evidence and quotes the numbers UnBBayes computes, instead of guessing them.

It runs on your machine, reads and writes files only in the folders you give it, and sends nothing
anywhere. (Decision 7 of the [LLM plan](../project/llm-plan.md): local first; a hosted server comes
later.)

## 1. Build it

You need Java 17 or later (21 recommended) and Maven, and a clone of the repository:

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -q -DskipTests install
cd mcp
mvn -q -DskipTests package
```

This makes `mcp/target/unbbayes-mcp.jar` with its libraries in `mcp/target/lib/`. Keep the two
together.

## 2. Pick a folder for your networks

The server only opens and saves files inside the folders you name with `--root`. Make one, and
copy some examples into it if you like:

```sh
mkdir -p ~/bayes-networks
cp ../examples/bn/net/asia.net ../examples/bn/net/car_buyer.net ~/bayes-networks/
```

## 3. Register it in your client

**Claude Code.** Add it with the `claude mcp add` command (check `claude mcp add --help` for the
options of your version), using absolute paths:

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

**Claude Desktop by hand, and other clients,** take a JSON entry like this one, in their MCP settings file
(see the client's documentation for where it goes):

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

## 5. Over HTTP: ChatGPT, claude.ai and other remote clients

Some apps don't start a program on your computer: they connect to a URL. ChatGPT ("Add custom MCP
server") and claude.ai custom connectors are like that. For them, start the server with `--http`:
it then serves MCP's Streamable HTTP transport at `http://127.0.0.1:PORT/mcp` instead of stdio.

```sh
export UNBBAYES_MCP_TOKEN="$(openssl rand -hex 24)"   # a long random token; keep it secret
java -Djava.awt.headless=true -jar /absolute/path/to/unbbayes-mcp.jar \
  --root /absolute/path/to/bayes-networks --http 8765
```

The server prints its address on stderr. Every request must carry the header
`Authorization: Bearer <token>`. Without `UNBBAYES_MCP_TOKEN` or `--token`, the server makes a
token and prints it. It listens on this computer only (`127.0.0.1`) unless you give `--host`.

**Claude Code** can use it directly:

```sh
claude mcp add --transport http unbbayes http://127.0.0.1:8765/mcp \
  --header "Authorization: Bearer $UNBBAYES_MCP_TOKEN"
```

**ChatGPT** can't start a local server itself ("Not directly. ChatGPT connects to remote MCP
servers", [OpenAI](https://help.openai.com/en/articles/12584461-developer-mode-apps-and-full-mcp-connectors-in-chatgpt-beta)).
Where your workspace offers it, OpenAI's
[Secure MCP Tunnel](https://developers.openai.com/api/docs/guides/secure-mcp-tunnels) is the
simplest route. Its `tunnel-client` runs on your computer and starts the stdio server itself
(`--mcp-command "java -Djava.awt.headless=true -jar ... --root ..."`), so you don't need `--http`
or a public URL.

**claude.ai, and ChatGPT without the tunnel,** reach your server from their own computers, so it
needs a public **HTTPS** address. Put a tunnel in front of it (for example Cloudflare Tunnel, ngrok or Tailscale
Funnel; ChatGPT also offers its own secure tunnel), and give the app the tunnel's URL ending in
`/mcp` and the token. Before you do:

- Use a folder with only the networks you want to share as `--root`: whoever has the URL and the
  token can open every network in it.
- Add `--read-only` unless the model must build or save networks.
- Stop the server (Ctrl-C) when you are done.

| Option | Default | Meaning |
|---|---|---|
| `--http PORT` | off (stdio) | serve Streamable HTTP on this port; `0` picks a free one |
| `--host HOST` | `127.0.0.1` | address to listen on; `0.0.0.0` lets other computers connect |
| `--token TOKEN` | `UNBBAYES_MCP_TOKEN`, else a new one | bearer token, at least 16 characters |
| `--no-auth` | off | no token; only allowed when the host is a loopback address. Never combine it with a tunnel: a tunnel forwards to `127.0.0.1`, so anyone with its address could use the server |
| `--allow-origin ORIGIN` | loopback origins only | a browser origin to accept (repeatable); others get 403 |

How it is built, and the decisions behind it, are in the [design](mcp-server-design.md).

## Tools

The tools are the actions of the [action layer](action-layer.md), one each, with an optional
`network` argument (the id that `new_network` and `open_network` return; without it, the network
used last). See the action layer page for the arguments, and the
[server's README](https://github.com/UnBBayes/unbbayes/blob/main/mcp/README.md) for the options,
limits and protocol details.

## Troubleshooting

- **The client says the server failed to start.** Run the `java ... --root ...` command yourself in
  a terminal: errors (a wrong path, a missing `lib/` folder, an old Java) are printed on stderr.
- **The extension does not start in Claude Desktop.** Open Settings → Extensions → UnBBayes and
  read its log. "no Java 17 or later found" means the launcher found no Java; install one or set
  `UNBBAYES_JAVA`. To try the launcher yourself, unzip the `.mcpb` file and run
  `server/unbbayes-mcp --help`.
- **`path_not_allowed`.** The file is outside the `--root` folders. Move it in, or add another
  `--root`.
- **`401` over HTTP.** The token is missing or wrong: the header must be exactly
  `Authorization: Bearer <token>`.
- **`403` over HTTP.** The request came from a web page on another site (its `Origin` header).
  Add that origin with `--allow-origin` if you trust it.
- **`timeout`.** The network is too big for the time limit (`--timeout-seconds`, 30 by default).
