// The left panel (issue #900): the desktop's evidence tree, every node with its states, beliefs
// and bars, where a click observes a state and Alt-click rules it out, with P(evidence) and Clear
// all; and a Nodes outline with a filter that finds a node on the canvas.

import { useRef, useState, type CSSProperties } from 'react';

import { stateMarks, takesEvidence, type BeliefFlowNode } from '../canvas/graph';
import type { EvidenceHandler } from '../canvas/evidence';
import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import './evidence-panel.css';
import './soft-evidence.css';

type Tab = 'evidence' | 'nodes';

export interface EvidencePanelProps {
  nodes: BeliefFlowNode[];
  evidence: EvidenceHandler;
  messages: Messages;
  /** "P(evidence) = …" while there is evidence and the beliefs are current, else null. */
  pEvidence: string | null;
  /** Clears all evidence; null when there is none or the editor can't send. */
  onClearAll: (() => void) | null;
  /** Enters the findings of an evidence file (#962); null when the editor can't send. */
  onLoadEvidence?: ((file: File) => void) | null;
  /** Downloads the evidence as a file (#962); null when there is none. */
  onSaveEvidence?: (() => void) | null;
  /** Selects a node and brings it into view. */
  onFind: (node: string) => void;
  onClose: () => void;
}

function percent(p: number | null): string {
  if (p === null) {
    return '–';
  }
  return p >= 0.99995 ? '100%' : p <= 0.00005 ? '0%' : `${(p * 100).toFixed(1)}%`;
}

export function EvidencePanel({ nodes, evidence, messages, pEvidence, onClearAll, onLoadEvidence = null, onSaveEvidence = null, onFind, onClose }: EvidencePanelProps) {
  const picker = useRef<HTMLInputElement>(null);
  const [tab, setTab] = useState<Tab>('evidence');
  const [filter, setFilter] = useState('');
  const query = filter.trim().toLowerCase();
  const shown = nodes.filter((n) => query === '' || n.data.name.toLowerCase().includes(query));

  return (
    <aside className="evidence-panel" aria-label={messages.leftPanelLabel}>
      <div className="evidence-tabs" role="tablist" aria-label={messages.leftPanelLabel}>
        <button type="button" role="tab" aria-selected={tab === 'evidence'} onClick={() => setTab('evidence')}>
          {messages.evidenceTab}
        </button>
        <button type="button" role="tab" aria-selected={tab === 'nodes'} onClick={() => setTab('nodes')}>
          {messages.nodesTab}
        </button>
        <span className="ub-spacer" />
        <button type="button" className="ub-icon-button" aria-label={messages.hideLeftPanel} title={messages.hideLeftPanel} onClick={onClose}>
          <Icon name="columns-2" />
        </button>
      </div>
      <input
        className="evidence-filter"
        type="search"
        placeholder={messages.filterNodes}
        aria-label={messages.filterNodes}
        value={filter}
        onChange={(e) => setFilter(e.target.value)}
      />
      {tab === 'evidence' ? (
        <>
          <div className="evidence-summary">
            <span>{pEvidence ?? messages.noEvidence}</span>
            <button type="button" className="ub-button" disabled={!onClearAll} onClick={() => onClearAll?.()}>
              <Icon name="bn-reset-evidence" />
              {messages.clearAll}
            </button>
          </div>
          <div className="evidence-files">
            <button type="button" className="ub-button" disabled={!onLoadEvidence} onClick={() => picker.current?.click()}>
              <Icon name="folder-open" size={14} />
              {messages.evidenceLoad}
            </button>
            <button type="button" className="ub-button" disabled={!onSaveEvidence} onClick={() => onSaveEvidence?.()}>
              <Icon name="save" size={14} />
              {messages.evidenceSave}
            </button>
            <input
              ref={picker}
              type="file"
              hidden
              accept=".txt,.in"
              aria-label={messages.evidenceLoad}
              onChange={(event) => {
                const file = event.target.files?.[0];
                event.target.value = '';
                if (file) {
                  onLoadEvidence?.(file);
                }
              }}
            />
          </div>
          <p className="evidence-hint">{messages.evidenceHint}</p>
          <ul className="evidence-tree" role="tabpanel" aria-label={messages.evidenceTab}>
            {shown.map((n) => (
              <EvidenceNode key={n.id} node={n} evidence={evidence} />
            ))}
          </ul>
        </>
      ) : (
        <ul className="evidence-outline" role="tabpanel" aria-label={messages.nodesTab}>
          {shown.map((n) => (
            <li key={n.id}>
              <button type="button" className={`kind-${n.data.type}`} onClick={() => onFind(n.data.name)}>
                <span className="belief-dot" aria-hidden="true" />
                <span>{n.data.name}</span>
                {n.data.finding !== null && <Icon name="check" size={10} />}
              </button>
            </li>
          ))}
        </ul>
      )}
      {shown.length === 0 && <p className="evidence-hint">{messages.noMatch}</p>}
    </aside>
  );
}

function EvidenceNode({ node, evidence }: { node: BeliefFlowNode; evidence: EvidenceHandler }) {
  const { data } = node;
  const marks = stateMarks(
    data.bars.map((b) => b.state),
    data.finding,
  );
  const clickable = evidence.enabled && takesEvidence(data.type);
  return (
    <li className={`evidence-node kind-${data.type}${data.finding !== null ? ' observed' : ''}`}>
      <div className="evidence-node-name">
        <span className="belief-dot" aria-hidden="true" />
        <span>{data.name}</span>
        {clickable && evidence.onSoft && (
          <button
            type="button"
            className="ub-icon-button soft-evidence-open"
            aria-label={evidence.messages.softEvidenceFor(data.name)}
            title={evidence.messages.softEvidenceFor(data.name)}
            onClick={() => evidence.onSoft?.(data.name)}
          >
            <Icon name="gauge" size={14} />
          </button>
        )}
      </div>
      <ul>
        {data.bars.map((bar, i) => {
          const mark = marks[i];
          const label =
            mark === 'observed'
              ? evidence.messages.clearFinding(data.name, bar.state)
              : mark === 'ruledOut'
                ? evidence.messages.ruledOut(data.name, bar.state)
                : evidence.messages.observe(data.name, bar.state);
          const row = (
            <>
              <span className="evidence-state">{bar.state}</span>
              <span className="belief-track">
                <span className="belief-fill" style={{ width: `${(bar.probability ?? 0) * 100}%`, '--p': bar.probability ?? 0 } as CSSProperties} />
              </span>
              <span className="evidence-value">{percent(bar.probability)}</span>
            </>
          );
          return (
            <li key={bar.state} className={`evidence-row${mark ? ` ${mark}` : ''}${data.stale ? ' stale' : ''}`}>
              {clickable ? (
                <button
                  type="button"
                  className="evidence-row-button"
                  aria-pressed={mark === 'observed'}
                  aria-label={label}
                  title={`${label} ${evidence.messages.ruleOutHint}`}
                  onClick={(event) => evidence.onState(data.name, bar.state, event.altKey)}
                >
                  {row}
                </button>
              ) : (
                <div>{row}</div>
              )}
            </li>
          );
        })}
      </ul>
    </li>
  );
}
