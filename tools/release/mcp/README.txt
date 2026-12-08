UnBBayes MCP server
===================

This folder is the UnBBayes MCP server: it lets an AI assistant that speaks the Model Context
Protocol (Claude Desktop, Claude Code, IDEs, agents) open, build, query and save Bayesian
networks with UnBBayes on your computer. It makes no network calls and reads and writes files
only inside the folders you give it with --root.

Java
----
If this folder has a "runtime" folder, it carries its own Java: nothing else to install.
Otherwise you need Java 17 or later (for example Temurin, https://adoptium.net). The launcher
finds it in JAVA_HOME, the usual install places, or the PATH; set UNBBAYES_JAVA to the path of
a java program to choose one.

Add it to your assistant
------------------------
Replace <folder> with the full path of this folder and ~/bayes-networks with the folder that
holds your networks.

Claude Code (macOS, Linux):

    claude mcp add unbbayes -- <folder>/unbbayes-mcp --root ~/bayes-networks

Claude Code (Windows):

    claude mcp add unbbayes -- <folder>\unbbayes-mcp.cmd --root C:\Users\you\bayes-networks

Claude Desktop: Settings > Developer > Edit Config, then add to claude_desktop_config.json:

    {
      "mcpServers": {
        "unbbayes": {
          "command": "<folder>/unbbayes-mcp",
          "args": ["--root", "/Users/you/bayes-networks"]
        }
      }
    }

(on Windows, "command" is "<folder>\\unbbayes-mcp.cmd"). Restart Claude Desktop.

Options: --root DIR (repeatable), --read-only (only the tools that change nothing), --help.

macOS: if macOS refuses to run the launcher or runtime/bin/java because they were downloaded,
run once:  xattr -dr com.apple.quarantine <folder>

Contents
--------
unbbayes-mcp, unbbayes-mcp.cmd   launchers (macOS/Linux, Windows)
unbbayes-mcp.jar, lib/           the server and its libraries
runtime/                         only in the zips that carry their own Java
LICENSE.txt                      UnBBayes is under the GNU LGPL v3; runtime/legal has Java's notices

Documentation: https://github.com/UnBBayes/unbbayes/blob/main/docs/developer/mcp-server.md
