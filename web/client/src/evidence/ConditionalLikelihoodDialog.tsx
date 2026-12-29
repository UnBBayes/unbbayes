// The conditional likelihood dialog (issue #966), as the desktop's: choose the nodes the
// likelihood depends on, then give a weight per state of the node for each combination of their
// states. Apply sends set_evidence {conditional: [...]}; the service refuses nodes that don't
// share a clique with the node, as the desktop does.

import { useEffect, useMemo, useRef, useState } from 'react';

import { VIEW_ONLY_WHY } from '../account/ViewOnly';
import { WindowNotices } from '../account/WindowNotices';
import type { Messages } from '../i18n';
import type { NetworkDoc, NetworkNode } from '../protocol/types';
import { combinations, comboKey, conditionalOp, conditionCandidates, initialGiven, initialWeights } from './conditional';
import { weightsProblem } from './softEvidence';
import './soft-evidence.css';

type Op = { action: string; args: Record<string, unknown> };

export interface ConditionalLikelihoodDialogProps {
  doc: NetworkDoc;
  node: NetworkNode;
  messages: Messages;
  onSend: (op: Op) => void;
  /** This person may not edit now (#3888): what they typed stays, and can be applied when they may again. */
  locked?: boolean;
  onClose: () => void;
}

export function ConditionalLikelihoodDialog({ doc, node, messages, onSend, locked = false, onClose }: ConditionalLikelihoodDialogProps) {
  const finding = doc.evidence[node.name];
  const candidates = conditionCandidates(doc, node);
  const [given, setGiven] = useState<string[]>(() => initialGiven(doc, node, finding));
  const combos = useMemo(() => combinations(doc, given), [doc, given]);
  const [weights, setWeights] = useState<Record<string, string[]>>(() => initialWeights(node, combos, given, finding));
  // a new set of given nodes starts its rows from the finding, or from ones
  useEffect(() => {
    setWeights((w) => {
      const fresh = initialWeights(node, combos, given, finding);
      for (const key of Object.keys(fresh)) {
        if (w[key]) {
          fresh[key] = w[key];
        }
      }
      return fresh;
    });
  }, [combos, given, node, finding]);
  const { op, problem } = conditionalOp(node.name, combos, given, weights);
  const titleId = `conditional-title-${node.name}`;
  const first = useRef<HTMLInputElement>(null);
  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    first.current?.focus();
    return () => opener?.focus?.();
  }, []);

  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div
        className="ub-dialog soft-evidence conditional-likelihood"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        onKeyDown={(e) => {
          if (e.key === 'Escape') {
            e.stopPropagation();
            onClose();
          }
        }}
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (op && !locked) {
              onSend(op);
              onClose();
            }
          }}
        >
          <h2 id={titleId}>{messages.conditionalTitle(node.name)}</h2>
          <p className="ub-hint">{messages.conditionalHint}</p>
          <fieldset className="soft-evidence-mode">
            <legend>{messages.conditionalGiven}</legend>
            {candidates.map((c, i) => (
              <label key={c.name}>
                <input
                  ref={i === 0 ? first : undefined}
                  type="checkbox"
                  checked={given.includes(c.name)}
                  onChange={(e) => setGiven((g) => (e.target.checked ? candidates.map((n) => n.name).filter((n) => n === c.name || g.includes(n)) : g.filter((n) => n !== c.name)))}
                />
                {c.name}
              </label>
            ))}
          </fieldset>
          {combos.length > 0 && (
            <div className="conditional-grid">
              <table className="soft-evidence-table">
                <thead>
                  <tr>
                    {given.map((g) => (
                      <th key={g} scope="col">{g}</th>
                    ))}
                    {node.states.map((s) => (
                      <th key={s} scope="col">{s}</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {combos.map((combo) => {
                    const key = comboKey(combo, given);
                    const row = weights[key] ?? node.states.map(() => '1');
                    const label = given.map((g) => `${g} = ${combo[g]}`).join(', ');
                    return (
                      <tr key={key}>
                        {given.map((g) => (
                          <th key={g} scope="row">{combo[g]}</th>
                        ))}
                        {node.states.map((s, i) => (
                          <td key={s}>
                            <input
                              inputMode="decimal"
                              aria-label={messages.conditionalWeightLabel(node.name, s, label)}
                              aria-invalid={weightsProblem([row[i] ?? '']) === 'invalid'}
                              value={row[i] ?? ''}
                              onChange={(e) => setWeights((w) => ({ ...w, [key]: row.map((v, j) => (j === i ? e.target.value : v)) }))}
                            />
                          </td>
                        ))}
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
          {problem && (
            <p className="panel-problem" role="alert">
              {problem === 'noGiven' ? messages.conditionalNeedsGiven : problem === 'invalid' ? messages.weightsInvalid : messages.weightsAllZero}
            </p>
          )}
          <WindowNotices />
          <div className="ub-dialog-buttons">
            <span className="ub-spacer" />
            <button type="button" className="ub-button" onClick={onClose}>
              {messages.cancel}
            </button>
            <button type="submit" className="ub-button primary" disabled={!op} aria-disabled={locked} aria-describedby={locked ? VIEW_ONLY_WHY : undefined}>
              {messages.applyEvidence}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
