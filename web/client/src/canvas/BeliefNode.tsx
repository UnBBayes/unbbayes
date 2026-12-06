// A node on the canvas (issue #795): its name, a mark when it has a finding, and one belief bar per state.

import { Handle, Position, type NodeProps } from '@xyflow/react';

import type { BeliefFlowNode } from './graph';

function percent(p: number): string {
  return `${(p * 100).toFixed(1)}%`;
}

export function BeliefNode({ data, selected }: NodeProps<BeliefFlowNode>) {
  const observed = data.finding !== null;
  return (
    <div
      className={`belief-node${selected ? ' selected' : ''}${data.stale ? ' stale' : ''}${observed ? ' observed' : ''}`}
      data-testid={`node-${data.name}`}
    >
      <Handle type="target" position={Position.Top} />
      <div className="belief-node-name">{data.name}</div>
      <ul className="belief-bars">
        {data.bars.map((bar) => (
          <li key={bar.state} className="belief-bar">
            <span className="belief-state">{bar.state}</span>
            <span className="belief-track">
              <span className="belief-fill" style={{ width: bar.probability === null ? 0 : `${bar.probability * 100}%` }} />
            </span>
            <span className="belief-value">{bar.probability === null ? '–' : percent(bar.probability)}</span>
          </li>
        ))}
      </ul>
      <Handle type="source" position={Position.Bottom} />
    </div>
  );
}
