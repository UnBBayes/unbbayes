"""Markdown report of a learned theory: every arc with its probability and source."""

from __future__ import annotations

from .dataio import schema_from_dict


def _feature_text(schema, child: str, f: dict) -> str:
    """One-line reading of a feature: aggregator, template and path."""
    from .core import Step, describe_path

    etype = schema.attr(child).etype
    path = tuple(Step(s["fk"], s["fwd"]) for s in f["path"])
    agg = f["agg"]
    name = {
        "VALUE": "value",
        "MODE": "most frequent value",
        "ANY": f"any instance in state {agg[1] if len(agg) > 1 else ''}",
    }[agg[0]]
    return f"{name} of {f['attr']} via {describe_path(schema, etype, path)}"


def _support_lines(schema, child: str, m: dict, min_support: int) -> list[str]:
    """The table rows with their number of cases (rows under ``min_support`` marked) and the related-instance ranges."""
    out: list[str] = []
    if m.get("related"):
        etype = schema.attr(child).etype
        out.append("Related instances per grounding in training (min to max, mean):")
        from .core import Step, describe_path

        for r in m["related"]:
            path = tuple(Step(s["fk"], s["fwd"]) for s in r["path"])
            out.append(
                f"- {r['attr']} via {describe_path(schema, etype, path)}: {r['min']} to {r['max']} (mean {r['mean']:.1f})"
            )
        out.append("")
    if m.get("rows"):
        out += [f"| table row | cases | probabilities (states 0..{schema.attr(child).r - 1}) |", "|---|---|---|"]
        for r in m["rows"]:
            mark = f" **LOW: under {min_support} cases**" if r["low"] else ""
            probs = ", ".join(f"{p:.2f}" for p in r["probabilities"])
            out.append(f"| {r['label']} | {r['cases']}{mark} | {probs} |")
        out.append("")
    return out


def render_report(theory: dict, title: str = "Learned theory") -> str:
    """Render the dict returned by ``learn_theory`` as Markdown.

    Per template: the parents of the most probable set (with aggregators and gate), then a table of
    every candidate arc with its posterior probability and source.
    """
    schema, order = schema_from_dict(theory["schema"])
    note = (
        "Arc probability = posterior inclusion probability of the slot under the relational "
        "Bayesian-Dirichlet score (uniform inclusion prior). Source `data` means the arc is supported "
        "by the counts alone; no elicited statement was used. "
        + (
            "Prior over table cells: CELL1, one imaginary case in every cell, in the scores and the fitted tables."
            if theory.get("prior") == "CELL1"
            else "Prior over table cells: BDeu with equivalent sample size 1 (the default)."
        )
    )
    out = [f"# {title}", "", note, ""]
    left_out = theory.get("references_left_out", [])
    if left_out:
        out += ["## WARNING: references left out (the learner never saw them)", ""]
        out += [f"- relation `{n['table']}.{n['column']}`: {n['reason']}" for n in left_out] + [""]
    for child in order:
        fam = theory["families"][child]
        m = fam["map"]
        out += [f"## {child} ({fam['entity_type']}, {fam['states']} states)", ""]
        if m["features"]:
            out.append("Most probable parents (posterior weight " + f"{m['posterior_weight']:.3f}):")
            out += [f"- {_feature_text(schema, child, f)}" for f in m["features"]]
        else:
            out.append(f"No parents (posterior weight {m['posterior_weight']:.3f}).")
        if m["gate"]:
            g = m["gate"]
            out.append(
                f"- gate: {'' if g['positive'] else 'not '}{g['sub']} (probability of some gate {m['gate_probability']:.3f})"
            )
        out.append("")
        out += _support_lines(schema, child, m, theory.get("min_support", 20))
        if fam["arcs"]:
            out += ["| arc | probability | source |", "|---|---|---|"]
            out += [f"| {a['description']} | {a['probability']:.3f} | {a['source']} |" for a in fam["arcs"]]
            out.append("")
        no = fam.get("noisy_or")
        if no:
            verdict = (
                "chosen: BIC prefers it to every table" if no["chosen"] else "not chosen: a table has the higher BIC"
            )
            line = (
                f"Noisy-or candidate: {no['description']}, child state {no['on_state']} as the 'on' state "
                f"(leak {no['leak']:.3f}, q {no['q']:.3f}). BIC {no['bic']:.1f} against {no['table_bic']:.1f} for the best "
                f"table (gain {no['bic_gain']:+.1f}): {verdict}."
            )
            out += [line, ""]
    return "\n".join(out) + "\n"
