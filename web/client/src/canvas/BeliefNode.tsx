// A node on the canvas (issues #795, #798): its name, a mark when it has a finding, and one belief
// bar per state. Clicking a state enters it as evidence; clicking the observed state clears it.

import { Handle, Position, type NodeProps } from '@xyflow/react';
import { useContext } from 'react';

import { EvidenceContext } from './evidence';
import { stateMarks, takesEvidence, type BeliefFlowNode } from './graph';

function percent(p: number): string {
  return `${(p * 100).toFixed(1)}%`;
}

export function BeliefNode({ data, selected }: NodeProps<BeliefFlowNode>) {
  const evidence = useContext(EvidenceContext);
  const observed = data.finding !== null;
  const soft = data.finding !== null && typeof data.finding === 'object' && 'likelihood' in data.finding;
  const marks = stateMarks(
    data.bars.map((b) => b.state),
    data.finding,
  );
  const clickable = !!evidence && evidence.enabled && takesEvidence(data.type);
  return (
    <div
      className={`belief-node${selected ? ' selected' : ''}${data.stale ? ' stale' : ''}${observed ? ' observed' : ''}`}
      data-testid={`node-${data.name}`}
      aria-busy={data.stale}
      title={data.stale && evidence ? evidence.messages.updating : undefined}
    >
      <Handle type="target" position={Position.Top} />
      <div className="belief-node-name">
        {data.name}
        {soft && evidence && <span className="belief-soft">{evidence.messages.softEvidence}</span>}
      </div>
      <ul className="belief-bars">
        {data.bars.map((bar, i) => {
          const mark = marks[i];
          const row = (
            <>
              <span className="belief-state">{bar.state}</span>
              <span className="belief-track">
                <span className="belief-fill" style={{ width: bar.probability === null ? 0 : `${bar.probability * 100}%` }} />
              </span>
              <span className="belief-value">{bar.probability === null ? '–' : percent(bar.probability)}</span>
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
            <li key={bar.state} className={`belief-bar${mark ? ` ${mark}` : ''}`}>
              {clickable ? (
                <button
                  type="button"
                  className="belief-state-button nodrag"
                  aria-pressed={mark === 'observed'}
                  aria-label={label ?? undefined}
                  title={label ?? undefined}
                  onClick={(event) => {
                    event.stopPropagation();
                    evidence.onState(data.name, bar.state);
                  }}
                  onDoubleClick={(event) => event.stopPropagation()}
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
      <Handle type="source" position={Position.Bottom} />
    </div>
  );
}
