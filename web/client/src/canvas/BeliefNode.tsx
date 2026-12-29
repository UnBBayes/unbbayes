// A node on the canvas (issues #795, #798, #899), drawn as the desktop draws it (NodeStyle and
// CanvasPalette): a card with the type dot and the name, then one row per state with its belief
// and a bar on the desktop's azul→verde ramp. Evidence is the desktop's green ring, check and row
// tint. Clicking a state enters it as evidence; clicking the observed state clears it; Alt-click
// rules a state out (#900). In the
// Compact view (#899) a node is the desktop's small edit-mode pill: the dot and the name.

import { Handle, Position, type NodeProps } from '@xyflow/react';
import { createContext, useContext, type CSSProperties } from 'react';

import { onlyExplains } from '../account/ViewOnly';
import { Icon } from '../shell/Icon';
import { isSoft, likelihoodText } from '../evidence/softEvidence';
import { EvidenceContext, noUtility, whatIfText } from './evidence';
import { mostLikely, stateMarks, takesEvidence, utilityText, type BeliefFlowNode } from './graph';

/** How nodes are drawn: full cards with beliefs, or compact pills for structure work. */
export type NodeView = 'beliefs' | 'compact';
export const NodeViewContext = createContext<NodeView>('beliefs');

/** Nodes an analysis result is about (#907), drawn with a ring. */
export const HighlightContext = createContext<ReadonlySet<string>>(new Set());

function percent(p: number): string {
  // as the desktop's cards: whole numbers at the ends, one decimal elsewhere
  if (p >= 0.99995) {
    return '100%';
  }
  if (p <= 0.00005) {
    return '0%';
  }
  return `${(p * 100).toFixed(1)}%`;
}

/** The node's kind for its dot and fill; anything unknown is drawn as a chance node. */
function kind(type: string): 'chance' | 'decision' | 'utility' | 'continuous' {
  return type === 'decision' || type === 'utility' || type === 'continuous' ? type : 'chance';
}

export function BeliefNode({ data, selected }: NodeProps<BeliefFlowNode>) {
  const evidence = useContext(EvidenceContext);
  const view = useContext(NodeViewContext);
  const highlighted = useContext(HighlightContext).has(data.name);
  const observed = data.finding !== null;
  const soft = isSoft(data.finding);
  const hard = observed && !soft && typeof data.finding === 'string';
  const marks = stateMarks(
    data.bars.map((b) => b.state),
    data.finding,
  );
  const most = mostLikely(data.bars);
  const clickable = !!evidence && evidence.enabled && takesEvidence(data.type);
  // somebody who may only view reads the state and its number, and hears on a click why it does nothing (#1349)
  const readOnly = evidence?.explain && { ...onlyExplains(evidence.explain), 'aria-label': undefined, title: undefined };
  const classes = [
    'belief-node',
    `kind-${kind(data.type)}`,
    data.explanation ? 'explanation' : '',
    view === 'compact' ? 'compact' : '',
    selected ? 'selected' : '',
    data.stale ? 'stale' : '',
    observed ? 'observed' : '',
    soft ? 'soft' : '',
    highlighted ? 'highlighted' : '',
    data.color ? 'coloured' : '',
  ]
    .filter(Boolean)
    .join(' ');

  return (
    <div
      className={classes}
      style={data.color ? ({ '--ub-node-color': data.color } as CSSProperties) : undefined}
      data-testid={`node-${data.name}`}
      aria-busy={data.stale}
      title={data.stale && evidence ? evidence.messages.updating : undefined}
    >
      <Handle type="target" position={Position.Top} />
      <div className="belief-node-name">
        <span className="belief-dot" aria-hidden="true" />
        <span className="belief-title">{data.name}</span>
        {soft && evidence &&
          (clickable && evidence.onSoft ? (
            <button
              type="button"
              className="belief-soft nodrag"
              aria-label={evidence.messages.softEvidenceFor(data.name)}
              title={`${likelihoodText(data.finding)} · ${evidence.messages.softEvidenceFor(data.name)}`}
              onClick={(event) => {
                event.stopPropagation();
                evidence.onSoft?.(data.name);
              }}
              onDoubleClick={(event) => event.stopPropagation()}
            >
              <span aria-hidden="true">≈ </span>
              {evidence.messages.softEvidence}
            </button>
          ) : (
            <span className="belief-soft" title={likelihoodText(data.finding) ?? undefined}>
              <span aria-hidden="true">≈ </span>
              {evidence.messages.softEvidence}
            </span>
          ))}
        {hard && (
          <span className="belief-check" aria-hidden="true">
            <Icon name="check" size={10} />
          </span>
        )}
      </div>
      {view === 'beliefs' && data.bars.length > 0 && (
        <ul className="belief-bars">
          {data.bars.map((bar, i) => {
            const mark = marks[i];
            const p = bar.probability;
            const none = evidence && noUtility(bar, data.name, evidence.messages);
            const whatIf = evidence && whatIfText(bar, data.name, evidence.messages);
            const row = (
              <>
                <span className="belief-state">{bar.state}</span>
                <span className="belief-value">{none ? none.text : bar.utility !== undefined ? utilityText(bar.utility) : p === null ? '–' : percent(p)}</span>
                {/* an empty track would look like 0 (#3490), and a full one like advice (#3528) */}
                {!none && !whatIf && (
                  <span className="belief-track">
                    <span className="belief-fill" style={{ width: p === null ? 0 : `${p * 100}%` }} />
                  </span>
                )}
              </>
            );
            const label =
              evidence &&
              (mark === 'observed'
                ? evidence.messages.clearFinding(data.name, bar.state)
                : mark === 'ruledOut'
                  ? evidence.messages.ruledOut(data.name, bar.state)
                  : evidence.messages.observe(data.name, bar.state));
            return (
              <li
                key={bar.state}
                className={`belief-bar${most[i] ? ' most' : ''}${mark ? ` ${mark}` : ''}${bar.best ? ' best' : ''}${none ? ' no-utility' : ''}${whatIf ? ' no-bar' : ''}`}
                title={none ? none.why : whatIf ? whatIf : bar.utility !== undefined && evidence ? evidence.messages.expectedUtilityOf(data.name, bar.state, utilityText(bar.utility)) + (bar.best ? ` (${evidence.messages.bestOption})` : '') : undefined}
              >
                {clickable ? (
                  <button
                    type="button"
                    className="belief-state-button nodrag"
                    aria-pressed={mark === 'observed'}
                    aria-label={label ?? undefined}
                    title={none || whatIf ? undefined : label ? `${label} ${evidence.messages.ruleOutHint}` : undefined}
                    onClick={(event) => {
                      event.stopPropagation();
                      evidence.onState(data.name, bar.state, event.altKey);
                    }}
                    onDoubleClick={(event) => event.stopPropagation()}
                    {...readOnly}
                    {...((none || whatIf) && { 'aria-label': `${evidence.explain ? bar.state : label}. ${whatIf ?? none!.label ?? none!.why}` })}
                  >
                    {row}
                  </button>
                ) : (
                  row
                )}
              </li>
            );
          })}
        </ul>
      )}
      {/* nothing leaves a utility node (#908) */}
      {data.type !== 'utility' && <Handle type="source" position={Position.Bottom} />}
    </div>
  );
}
