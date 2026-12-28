# Use UnBBayes from Python

This tutorial takes you from nothing to Python code that opens a Bayesian network, enters evidence,
and reads exact beliefs computed by UnBBayes. Then it builds a small network from scratch. It takes
about fifteen minutes. The package is a thin client: every number comes from the UnBBayes engine,
which runs in the UnBBayes web server on your computer. The package's
[README](https://github.com/UnBBayes/unbbayes/blob/main/python/README.md) is the reference.

*Em português: [Use o UnBBayes a partir do Python](../pt/tutorial-python.md).*

!!! note "How the outputs were made"
    Every output below is copied from a real run of the 0.1.0 package, installed from its source
    archive into a fresh Python 3.11 environment, against the web server built from the same commit.

## 1. What you need

- **Python 3.11 or later.**
- **Java 21 or later**, for the server. [Temurin](https://adoptium.net) is a good choice. Check it with
  `java -version`.
- **The UnBBayes web server**, one jar file: download `unbbayes-web-1.1.0.jar` from the
  [releases page](https://github.com/UnBBayes/unbbayes/releases). Version 1.1.0 or later is needed: it
  serves the REST API (`/api/v1`) that the package speaks.
- **Two networks to open.** Save
  [`asia.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/asia.net) and
  [`oil-wildcatter.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/oil-wildcatter.net)
  from the repository's `examples/` folder next to your script.

## 2. Install the package

First check that your Python is 3.11 or later:

```sh
python3 --version
```

If it is older (macOS's built-in `python3` is 3.9), install a newer one, from
[python.org](https://www.python.org/downloads/) or with `uv python install 3.12`. With an older
Python, pip can spend minutes searching before it gives up.

Then make a virtual environment with that Python and turn it on. Inside it, `python` and `pip` are
that Python, so the commands below use it:

```sh
python3.12 -m venv .venv      # or python3, if python3 --version said 3.11 or later
source .venv/bin/activate     # Windows: .venv\Scripts\activate
```

The package is not on PyPI yet (that comes with version 0.2.0). Install it from the repository:

```sh
pip install "unbbayes[pandas] @ git+https://github.com/UnBBayes/unbbayes@python-v0.1.0#subdirectory=python"
```

The `[pandas]` part is optional: it adds pandas, so that results can become tables. Without it, the
package needs only [httpx](https://www.python-httpx.org).

Check it:

```sh
python -c "import unbbayes; print(unbbayes.__version__)"
```

You should see `0.1.0`.

## 3. Start a server and ask a question

`unbbayes.server.start()` starts the jar on a free port of your computer, waits until it is ready,
and stops it at the end of the `with` block:

```python
import unbbayes

with unbbayes.server.start(jar="unbbayes-web-1.1.0.jar") as server:
    net = unbbayes.open("asia.net", server.client())
    beliefs = net.observe(X="yes").query(["L", "T"])
    print("P(L=yes | X=yes) =", round(beliefs["L"]["yes"], 4))
    print("P(T=yes | X=yes) =", round(beliefs["T"]["yes"], 4))
    print("P(evidence) =", round(beliefs.probability_of_evidence, 4))
    print(beliefs.to_frame().round(4))
    net.delete()
```

```text
P(L=yes | X=yes) = 0.4887
P(T=yes | X=yes) = 0.0924
P(evidence) = 0.1103
  node state  probability
0    L   yes       0.4887
1    L    no       0.5113
2    T   yes       0.0924
3    T    no       0.9076
```

What happened:

- `unbbayes.open` uploaded `asia.net` to the server, which now holds the network. `net` is a handle to
  it.
- `observe(X="yes")` entered the finding "the X-ray is positive". `query` asked for the beliefs of
  `L` (lung cancer) and `T` (tuberculosis) given that evidence. They are the published Asia numbers.
- `beliefs` is a plain dict, `{node: {state: probability}}`, with `probability_of_evidence` added.
  `to_frame()` turns it into a pandas table (it needs the `[pandas]` extra).
- `net.delete()` removed the network from the server. A network you don't delete stays on the
  server; one that keeps networks in memory, as here, forgets them when it stops.

!!! tip "A server that is already running"
    If you run the server yourself (`java -jar unbbayes-web-1.1.0.jar` serves on
    `http://localhost:8080`), set `UNBBAYES_URL=http://localhost:8080`. Then `server.start()` starts
    nothing and uses that server, and `unbbayes.open("asia.net")` works without a client argument.
    You can also set `UNBBAYES_JAR` to the jar's path instead of passing `jar=`.

## 4. Build a network

Rain makes the grass wet. It rains on 20% of days. The grass is wet on 90% of rainy days and on 10%
of dry ones. The grass is wet: how likely is it that it rained? This time the server stays up
through steps 5 and 6, which go on with the same network.

```python
server = unbbayes.server.start(jar="unbbayes-web-1.1.0.jar")   # this time without with: it stays up until server.stop()
rain = unbbayes.new("Rain", server.client())
rain.add_node("Rain", ["yes", "no"]).add_node("Wet", ["yes", "no"]).add_edge("Rain", "Wet")
rain.set_cpt("Rain", [0.2, 0.8])
rain.set_cpt("Wet", [[0.9, 0.1], [0.1, 0.9]])   # one row per state of Rain: yes, then no
answer = rain.observe(Wet="yes").query("Rain")
print("P(Rain=yes | Wet=yes) =", round(answer["Rain"]["yes"], 4))
```

```text
P(Rain=yes | Wet=yes) = 0.6923
```

That is 0.2 × 0.9 / (0.2 × 0.9 + 0.8 × 0.1) = 0.18 / 0.26. The methods are named after the MCP
server's tools: `add_node`, `add_edge`, `set_cpt`, `observe`, `clear`, `query`,
`expected_utilities`, `describe`. Each edit returns the network, so edits chain.

## 5. Any action, several at once

The REST API has more actions than the methods above. `rain.do("action_name", ...)` runs any of
them, and `rain.batch([...])` runs several as one: all of them or none.

```python
rain.do("rename_node", name="Wet", new_name="WetGrass")
rain.batch([
    {"action": "add_node", "args": {"name": "Sprinkler", "states": ["on", "off"]}},
    {"action": "add_edge", "args": {"from": "Sprinkler", "to": "WetGrass"}},
])
print([node["name"] for node in rain.describe()["nodes"]])
```

```text
['Rain', 'WetGrass', 'Sprinkler']
```

`do` and `batch` take the server's own argument names, which can differ from the methods' (the
`add_edge` method's `parent` and `child` are the action's `from` and `to`).
`server.client().actions()` lists every action with its arguments; a wrong name gets an error that
lists the right ones.

## 6. Make a decision

A network can also hold decisions and utilities: an influence diagram. `oil-wildcatter.net` is the
classic oil wildcatter: decide whether to run a seismic test (`Test`, which costs 10), then whether
to drill (`Drill`); the payoff depends on how much oil there is. `expected_utilities()` gives each
decision's options with their expected utilities, given the evidence so far, or `None` for an option that is impossible
with that evidence or can't be calculated yet. Take the decisions in
order, and enter each choice as evidence before you ask about the next one:

```python
oil = unbbayes.open("oil-wildcatter.net", server.client())


def options(decision):
    return {option: round(eu, 2) for option, eu in oil.expected_utilities()[decision].items()}


print("Test:", options("Test"))
oil.observe(Test="yes")
print("Drill, having tested:", options("Drill"))
oil.observe(Seismic="diffuse")
print("Drill, after a diffuse result:", options("Drill"))
oil.delete()
```

```text
Test: {'yes': 22.5, 'no': 20.0}
Drill, having tested: {'yes': 10.0, 'no': -10.0}
Drill, after a diffuse result: {'yes': -40.49, 'no': -10.0}
```

- **Test first:** testing is worth 22.5, against 20 without the test.
- **Having tested,** drilling is worth 10 before the result is known; not drilling loses the test's 10.
- **After a diffuse result,** don't drill: stopping loses only the test's 10, while drilling expects
  -40.49.

Before `Test` is entered, `Drill`'s numbers are those of drilling without a test (20 against 0): an
earlier decision without evidence counts as not taken. That is why the step enters `Test="yes"` first.

## 7. When something is wrong

Errors are `unbbayes.UnBBayesError`, with the server's code, message and a hint. Then the network
and the server are done:

```python
from unbbayes import UnBBayesError

try:
    rain.observe(Grass="wet")
except UnBBayesError as e:
    print(e.code, "|", e.message, "|", e.hint)

rain.delete()   # done: remove the network and stop the server
server.stop()
```

```text
unknown_node | no node named Grass | The nodes are [Rain, WetGrass, Sprinkler].
```

If the server is busy (`429` or `503`) or the connection drops, the package retries by itself. Each
edit carries an `Idempotency-Key`, so a retried edit is applied once. Creating or uploading a network
carries none, so after a timeout it is not sent again: it may have worked.

## Known limits of 0.1.0

- **No PyPI package yet:** install from the repository (step 2). `pip install unbbayes` comes with 0.2.0.
- **No bundled server:** you need Java and the web server's jar, or a running server.
- **Local server, no login:** the package speaks to a server without accounts (`auth.mode=off`), on
  your own computer or in CI. API keys come with the web server's login, later.

## Next

- The package [README](https://github.com/UnBBayes/unbbayes/blob/main/python/README.md): every method
  and setting.
- [Ask Claude for exact probabilities with UnBBayes](mcp.md): the same actions, from an AI chat.
- [Your first network in the browser](web.md): the same server's editor.
