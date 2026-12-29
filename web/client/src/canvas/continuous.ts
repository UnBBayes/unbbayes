// What a continuous node forbids (#3742). The page only shows such nodes, and the service refuses every edit that would
// change one or its distribution (ContinuousNodes, #1208). So the page says it itself, before anything is sent or leaves
// the canvas.

import type { Messages } from '../i18n';
import type { NetworkDoc } from '../protocol/types';
import type { CanvasOp } from './graph';

export function isContinuous(doc: NetworkDoc, name: string): boolean {
  return doc.nodes.some((n) => n.name === name && n.type === 'continuous');
}

/** The first continuous child of a node, which keeps the node and its states as they are; null if it has none. */
export function continuousChild(doc: NetworkDoc, name: string): string | null {
  return doc.edges.find((e) => e.from === name && isContinuous(doc, e.to))?.to ?? null;
}

/**
 * Why these ops of a delete (see deleteOps) are not made, because of the first continuous node, parent of one or arc of one
 * among them, in this order; null if they can be.
 */
export function whyNotDeleted(doc: NetworkDoc, ops: CanvasOp[], messages: Messages): string | null {
  const nodes = ops.filter((op) => op.action === 'remove_node').map((op) => String(op.args.name));
  const continuous = nodes.find((name) => isContinuous(doc, name));
  if (continuous !== undefined) {
    return messages.keptContinuous(continuous);
  }
  for (const name of nodes) {
    const child = continuousChild(doc, name);
    if (child !== null) {
      return messages.keptParent(name, child);
    }
  }
  const arc = ops.find((op) => op.action === 'remove_edge' && [op.args.from, op.args.to].some((end) => isContinuous(doc, String(end))));
  return arc ? messages.keptArc(String(arc.args.from), String(arc.args.to)) : null;
}
