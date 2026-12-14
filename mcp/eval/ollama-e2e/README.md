# Local-model check with Ollama (issue #1013)

`run_ollama.py` is a minimal MCP client for Ollama (stdlib only, Python 3.9+). It starts the release
zip's launcher over stdio, hands the server's tools to an Ollama model, runs the tool calls the
model asks for, and passes only if UnBBayes was asked (`query` was called) and the answer quotes
P(T = yes | A = yes) = 0.05 from `examples/bn/net/asia.net`.

```bash
python3 run_ollama.py --server /path/to/unzipped/unbbayes-mcp --model qwen3:8b --repeat 3
python3 -m unittest test_run_ollama        # the script's own tests; no Ollama or Java needed
```

Results with the published 1.0.0 macOS zip (Ollama on an Apple-silicon Mac, temperature 0):

| Model | Result |
|---|---|
| `qwen3:8b` | pass, 2 of 2: `open_network`, `query`, quotes 0.05 |
| `gpt-oss:20b` | pass, 1 of 1 |
| `llama3.2` (3B) | fail, 1 of 1: opens the network, skips `query`, answers 0.5 |

Treat these as a single-machine sample, not a benchmark.
