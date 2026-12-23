# R6 prompts (commit C)

Written by the prompt writer (the Research lead) after commit B, from `items/descriptions.json` alone.
`references/` wasn't opened.

Each item, in each language, is one conversation:
1. **system:** `system_today.md` or `system_lpd2.md`. Each holds the language's documentation, the same two
   worked examples (`examples.md`; neither is among the 30 items), and how to answer.
2. **user:** `user_template.md`, with `{context}` and `{description}` filled from the item.
3. **Repair (only if the script doesn't compile):** the model's reply as the assistant turn, then
   `repair_template.md` with `{diagnostics}` set to the compiler's messages, unchanged. There is one repair turn, never more.

The script is the content of the first fenced code block in the reply. If there is no fence, the reply is
the script, with surrounding whitespace removed.

- `system_today.md` uses `../grammar/lpd-today.md`: the wiki page's grammar and semantics sections, word for
  word, with one note that these items have no `absurd` state.
- `system_lpd2.md` uses `grammar_lpd2_for_prompt.md`: draft 0 word for word, plus four clarifications that
  record readings the grammar left open. The reference author raised them in commit B's report, and they
  change no meaning. Both harnesses must accept them as stated.
- **Check before any run:** both worked examples must compile in their harness and give the table that their
  descriptions state.
