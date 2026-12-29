// The soft evidence dialog (issue #906), as the desktop's likelihood evidence dialog: one weight
// per state, with a bar for each weight's share, then Apply (set_evidence {likelihood}, or {soft}
// for target probabilities by Jeffrey's rule, the desktop's junction tree option, #967), Clear
// (the node's finding) or Cancel. Opened from the inspector, the evidence panel or a card's soft
// evidence badge.

import { useEffect, useRef, useState, type CSSProperties } from 'react';

import { VIEW_ONLY_WHY } from '../account/ViewOnly';
import { WindowNotices } from '../account/WindowNotices';
import type { Messages } from '../i18n';
import type { Finding } from '../protocol/types';
import { modeOf, saveMode, shares, softEvidenceOp, weightsOf, weightsProblem, type SoftMode } from './softEvidence';
import './soft-evidence.css';

type Op = { action: string; args: Record<string, unknown> };

export interface SoftEvidenceDialogProps {
  node: string;
  states: string[];
  finding: Finding | null;
  messages: Messages;
  /** Sends an op (the dialog closes after it). */
  onSend: (op: Op) => void;
  /** This person may not edit now (#3888): what they typed stays, and can be applied when they may again. */
  locked?: boolean;
  onClose: () => void;
}

export function SoftEvidenceDialog({ node, states, finding, messages, onSend, locked = false, onClose }: SoftEvidenceDialogProps) {
  const [weights, setWeights] = useState(() => weightsOf(states, finding));
  const [mode, setMode] = useState<SoftMode>(() => modeOf(finding));
  const first = useRef<HTMLInputElement>(null);
  const problem = weightsProblem(weights);
  const share = shares(weights);
  const op = softEvidenceOp(node, weights, mode);
  const titleId = `soft-evidence-title-${node}`;

  // focus the first weight; give focus back to what opened the dialog when it closes
  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    first.current?.focus();
    first.current?.select();
    return () => opener?.focus?.();
  }, []);

  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div
        className="ub-dialog soft-evidence"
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
              saveMode(mode);
              onSend(op);
              onClose();
            }
          }}
        >
          <h2 id={titleId}>{messages.softEvidenceTitle(node)}</h2>
          <fieldset className="soft-evidence-mode">
            <legend>{messages.softModeLabel}</legend>
            <label>
              <input type="radio" name={`soft-mode-${node}`} checked={mode === 'likelihood'} onChange={() => setMode('likelihood')} />
              {messages.softModeLikelihood}
            </label>
            <label>
              <input type="radio" name={`soft-mode-${node}`} checked={mode === 'soft'} onChange={() => setMode('soft')} />
              {messages.softModeJeffrey}
            </label>
          </fieldset>
          <p className="ub-hint">{mode === 'soft' ? messages.softEvidenceHintJeffrey : messages.softEvidenceHint}</p>
          <table className="soft-evidence-table">
            <thead>
              <tr>
                <th scope="col">{messages.stateHeading}</th>
                <th scope="col">{mode === 'soft' ? messages.targetHeading : messages.weightHeading}</th>
                <th scope="col">{messages.shareHeading}</th>
              </tr>
            </thead>
            <tbody>
              {states.map((state, i) => (
                <tr key={state}>
                  <th scope="row">{state}</th>
                  <td>
                    <input
                      ref={i === 0 ? first : undefined}
                      inputMode="decimal"
                      aria-label={messages.weightLabel(node, state)}
                      aria-invalid={weightsProblem([weights[i]]) === 'invalid'}
                      value={weights[i]}
                      onChange={(e) => setWeights((w) => w.map((v, j) => (j === i ? e.target.value : v)))}
                    />
                  </td>
                  <td className="soft-evidence-share">
                    <span className="belief-track">
                      <span className="belief-fill" style={{ width: `${share[i] * 100}%`, '--p': share[i] } as CSSProperties} />
                    </span>
                    <span>{`${(share[i] * 100).toFixed(1)}%`}</span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          {problem && (
            <p className="panel-problem" role="alert">
              {problem === 'invalid' ? messages.weightsInvalid : messages.weightsAllZero}
            </p>
          )}
          <WindowNotices />
          <div className="ub-dialog-buttons">
            <button
              type="button"
              className="ub-button"
              disabled={finding === null}
              aria-disabled={locked}
              aria-describedby={locked ? VIEW_ONLY_WHY : undefined}
              onClick={() => {
                if (locked) {
                  return;
                }
                onSend({ action: 'clear_evidence', args: { nodes: [node] } });
                onClose();
              }}
            >
              {messages.clearNodeEvidence}
            </button>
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
