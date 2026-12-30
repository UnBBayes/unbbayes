// The left panel (issue #900): the desktop's evidence tree, every node with its states, beliefs
// and bars, where a click observes a state and Alt-click rules it out, with P(evidence) and Clear
// all; and a Nodes outline with a filter that finds a node on the canvas.

import { useRef, useState, type ReactNode } from 'react';

import { onlyExplains } from '../account/ViewOnly';
import { mostLikely, stateMarks, takesEvidence, utilityText, type BeliefFlowNode } from '../canvas/graph';
import { noUtility, whatIfText, type EvidenceHandler } from '../canvas/evidence';
import type { Messages } from '../i18n';
import { isFolder } from '../protocol/hierarchy';
import type { HierarchyItem } from '../protocol/types';
import { Icon } from '../shell/Icon';
import { Tip } from '../shell/Tip';
import { waits } from '../shell/waiting';
import { EVIDENCE_ORDERS, loadEvidenceOrder, orderNodes, saveEvidenceOrder, type EvidenceOrder } from './order';
import './evidence-panel.css';
import type { Finding } from '../protocol/types';
import { isSoft } from './softEvidence';
import './soft-evidence.css';

type Tab = 'evidence' | 'nodes';

export interface EvidencePanelProps {
  nodes: BeliefFlowNode[];
  /** The folders that group the chance nodes (#969); absent while there are none. */
  hierarchy?: HierarchyItem[];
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
  /** Only for looking, as a homework's teacher is: no button that clears, loads or saves evidence (#3892). */
  lookOnly?: boolean;
  /** Selects a node and brings it into view. */
  onFind: (node: string) => void;
  onClose: () => void;
  /** Another panel has its place (#3745). */
  waiting?: boolean;
}

function percent(p: number | null): string {
  if (p === null) {
    return '–';
  }
  return p >= 0.99995 ? '100%' : p <= 0.00005 ? '0%' : `${(p * 100).toFixed(1)}%`;
}

/** A level of the tree: its folders, in the hierarchy's order, then its nodes in the chosen order. */
interface Level {
  folders: { name: string; level: Level }[];
  nodes: BeliefFlowNode[];
}

/**
 * The nodes grouped by the hierarchy's folders, as the desktop's evidence tree shows them. Nodes
 * the hierarchy does not hold (decisions, utilities, explanation nodes) sit at the top level.
 */
export function groupByFolder(ordered: BeliefFlowNode[], hierarchy: HierarchyItem[]): Level {
  const where = new Map<string, Level>();
  const build = (items: HierarchyItem[]): Level => {
    const level: Level = { folders: [], nodes: [] };
    for (const item of items) {
      if (isFolder(item)) {
        level.folders.push({ name: item.folder, level: build(item.items) });
      } else {
        where.set(item, level);
      }
    }
    return level;
  };
  const top = build(hierarchy);
  for (const node of ordered) {
    (where.get(node.data.name) ?? top).nodes.push(node);
  }
  return top;
}

function Tree({ level, render }: { level: Level; render: (node: BeliefFlowNode) => ReactNode }) {
  return (
    <>
      {level.folders.map((f) => (
        <li key={`folder:${f.name}`} className="evidence-folder">
          <details open>
            <summary>
              <Icon name="folder" size={14} />
              <span>{f.name}</span>
            </summary>
            <ul className="evidence-folder-items">
              <Tree level={f.level} render={render} />
            </ul>
          </details>
        </li>
      ))}
      {level.nodes.map(render)}
    </>
  );
}

export function EvidencePanel({ nodes, hierarchy, evidence, messages, pEvidence, onClearAll, onLoadEvidence = null, onSaveEvidence = null, onFind, onClose, waiting = false, lookOnly = false }: EvidencePanelProps) {
  const blocked = evidence.explain && onlyExplains(evidence.explain);
  const picker = useRef<HTMLInputElement>(null);
  const [tab, setTab] = useState<Tab>('evidence');
  const [filter, setFilter] = useState('');
  const query = filter.trim().toLowerCase();
  const [order, setOrder] = useState<EvidenceOrder>(loadEvidenceOrder);
  const shown = orderNodes(nodes, order).filter((n) => query === '' || n.data.name.toLowerCase().includes(query));
  // a filter lists the matches flat; otherwise folders group them (#969)
  const tree: Level = hierarchy && query === '' ? groupByFolder(shown, hierarchy) : { folders: [], nodes: shown };
  const orderLabels: Record<EvidenceOrder, string> = {
    graph: messages.orderGraph,
    alphabetical: messages.orderAlphabetical,
    evidenceFirst: messages.orderEvidenceFirst,
    file: messages.orderFile,
  };

  return (
    <aside className="evidence-panel" aria-label={messages.leftPanelLabel} {...waits(waiting)}>
      <div className="evidence-tabs" role="tablist" aria-label={messages.leftPanelLabel}>
        <button type="button" role="tab" aria-selected={tab === 'evidence'} onClick={() => setTab('evidence')}>
          {messages.evidenceTab}
        </button>
        <button type="button" role="tab" aria-selected={tab === 'nodes'} onClick={() => setTab('nodes')}>
          {messages.nodesTab}
        </button>
        <span className="ub-spacer" />
        <Tip label={messages.hideLeftPanel}>
          <button type="button" className="ub-icon-button panel-close" aria-label={messages.hideLeftPanel} onClick={onClose}>
          <Icon name="columns-2" />
        </button>
        </Tip>
      </div>
      <input
        className="evidence-filter"
        type="search"
        placeholder={messages.filterNodes}
        aria-label={messages.filterNodes}
        value={filter}
        onChange={(e) => setFilter(e.target.value)}
      />
      <label className="evidence-order">
        <span>{messages.evidenceOrder}</span>
        <select
          value={order}
          onChange={(e) => {
            const next = e.target.value as EvidenceOrder;
            setOrder(next);
            saveEvidenceOrder(next);
          }}
        >
          {EVIDENCE_ORDERS.map((o) => (
            <option key={o} value={o}>
              {orderLabels[o]}
            </option>
          ))}
        </select>
      </label>
      {tab === 'evidence' ? (
        <>
          <div className="evidence-summary">
            <span>{pEvidence ?? messages.noEvidence}</span>
            {!lookOnly && (
              <button type="button" className="ub-button" disabled={!blocked && !onClearAll} onClick={() => onClearAll?.()} {...blocked}>
                <Icon name="bn-reset-evidence" />
                {messages.clearAll}
              </button>
            )}
          </div>
          {!lookOnly && (
            <div className="evidence-files">
              <button type="button" className="ub-button" disabled={!blocked && !onLoadEvidence} onClick={() => picker.current?.click()} {...blocked}>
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
          )}
          <p className="evidence-hint">{blocked ? evidence?.why ?? messages.account.viewOnlyWhy : messages.evidenceHint}</p>
          <ul className="evidence-tree" role="tabpanel" aria-label={messages.evidenceTab}>
            <Tree level={tree} render={(n) => <EvidenceNode key={n.id} node={n} evidence={evidence} />} />
          </ul>
        </>
      ) : (
        <ul className="evidence-outline" role="tabpanel" aria-label={messages.nodesTab}>
          <Tree
            level={tree}
            render={(n) => (
              <li key={n.id}>
                <button type="button" className={`kind-${n.data.type}`} data-node={n.data.name} onClick={() => onFind(n.data.name)}>
                  <span className="belief-dot" aria-hidden="true" />
                  <span>{n.data.name}</span>
                  <FindingMark finding={n.data.finding} />
                </button>
              </li>
            )}
          />
        </ul>
      )}
      {shown.length === 0 && <p className="evidence-hint">{messages.noMatch}</p>}
    </aside>
  );
}

/** Beside a node's name: a green check mark once observed, ≈ for uncertain evidence, which is never green (#3034). */
function FindingMark({ finding }: { finding: Finding | null }) {
  if (finding === null) {
    return null;
  }
  return isSoft(finding) ? (
    <span className="finding-soft" aria-hidden="true">
      ≈
    </span>
  ) : (
    <Icon name="check" size={10} className="finding-check" />
  );
}

function EvidenceNode({ node, evidence }: { node: BeliefFlowNode; evidence: EvidenceHandler }) {
  const { data } = node;
  const marks = stateMarks(
    data.bars.map((b) => b.state),
    data.finding,
  );
  const most = mostLikely(data.bars);
  const clickable = evidence.enabled && takesEvidence(data.type);
  const readOnly = evidence.explain && { ...onlyExplains(evidence.explain), 'aria-label': undefined, title: undefined };
  return (
    <li className={`evidence-node kind-${data.type}${data.finding !== null ? ' observed' : ''}`}>
      <div className="evidence-node-name">
        <span className="belief-dot" aria-hidden="true" />
        <span>{data.name}</span>
        <FindingMark finding={data.finding} />
        {clickable && evidence.onSoft && (
          <Tip label={evidence.messages.softEvidenceFor(data.name)}>
            <button
              type="button"
              className="ub-icon-button soft-evidence-open"
              aria-label={evidence.messages.softEvidenceFor(data.name)}
              onClick={() => evidence.onSoft?.(data.name)}
            >
              <Icon name="gauge" size={14} />
            </button>
          </Tip>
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
          const none = noUtility(bar, data.name, evidence.messages);
          const whatIf = whatIfText(bar, data.name, evidence.messages);
          const row = (
            <>
              <span className="evidence-state">{bar.state}</span>
              {/* an empty track would look like 0 (#3490), and a full one like advice (#3528) */}
              {!none && !whatIf && (
                <span className="belief-track">
                  <span className="belief-fill" style={{ width: `${(bar.probability ?? 0) * 100}%` }} />
                </span>
              )}
              {/* a decision's option shows its expected utility, not a probability (#908) */}
              <span className={`evidence-value${bar.best ? ' best' : ''}${none ? ' no-utility' : ''}${whatIf ? ' no-bar' : ''}`}>{none ? none.text : bar.utility !== undefined ? utilityText(bar.utility) : percent(bar.probability)}</span>
            </>
          );
          return (
            <li key={bar.state} className={`evidence-row${most[i] ? ' most' : ''}${mark ? ` ${mark}` : ''}${data.stale ? ' stale' : ''}`} title={whatIf ?? none?.why}>
              {clickable ? (
                <button
                  type="button"
                  className="evidence-row-button"
                  aria-pressed={mark === 'observed'}
                  aria-label={label}
                  title={none || whatIf ? undefined : `${label} ${evidence.messages.ruleOutHint}`}
                  onClick={(event) => evidence.onState(data.name, bar.state, event.altKey)}
                  {...readOnly}
                  {...((none || whatIf) && { 'aria-label': `${evidence.explain ? bar.state : label}. ${whatIf ?? none!.label ?? none!.why}` })}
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
