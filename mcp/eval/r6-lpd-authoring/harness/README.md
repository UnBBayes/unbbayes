# R6 scoring harnesses (commit D)

Both read one JSON input (the item's context fields from `items_structured.json` plus `"script"`) and print one
JSON answer: `{"ok": true, "rows": [{"parents": [...], "dist": {...}}, ...]}` in the canonical row order of
`../references/README.md`, or `{"ok": false, "stage": "parse"|"compile"|"eval", "diagnostics": "..."}`.
A JSON array of inputs gives an array of answers.

Build the input for item `r6-01` from a script file:

    python3 -I harness/make_input.py r6-01 script.txt > input.json

Score it:

    sh harness/today/run.sh input.json            # today's script, the real unbbayes.prs.mebn.compiler.Compiler
    python3 -I harness/lpd2/lpd2.py input.json    # LPD 2, draft 0

Today's harness builds on first use (`today/build.sh`, offline Maven, about 3 s; `today/build/` is not committed).
Its stages: `parse` is `Compiler.parse()`; `eval` is `Compiler.generateLPD()` on the SSBN node. The compiler's
messages are returned unchanged and carry no line or column. LPD 2's messages always do.

The compiler's tables hold 32-bit floats. The harness reports each float as the shortest decimal that names it, so a
cell is within about 1e-7 of the number the script means, not 1e-12. See `validation.json` for what that does to the
reference scripts. The compiler also leaves out the `absurd` state for these items (no extra state appears), and it
accepts a name that is not a state of the node as a temporary variable instead of rejecting it.

`python3 -I harness/validate.py` is the gate: it rewrites `validation.json`.
