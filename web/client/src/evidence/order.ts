// The order of the evidence tree (issue #963), as the desktop's EvidenceTreeOrder does it: by
// graph position (rows top to bottom, then left to right), alphabetical (case ignored), evidence first, or the
// order of the file. The choice is kept per browser.

import type { BeliefFlowNode } from '../canvas/graph';

export type EvidenceOrder = 'graph' | 'alphabetical' | 'evidenceFirst' | 'file';

export const EVIDENCE_ORDERS: EvidenceOrder[] = ['graph', 'alphabetical', 'evidenceFirst', 'file'];

/** Nodes whose centres are this close in y (in network units) are on the same row, as on the desktop. */
export const ROW_TOLERANCE = 20;

const ORDER_KEY = 'unbbayes.evidenceOrder';

export function loadEvidenceOrder(): EvidenceOrder {
  try {
    const stored = localStorage.getItem(ORDER_KEY);
    return EVIDENCE_ORDERS.includes(stored as EvidenceOrder) ? (stored as EvidenceOrder) : 'graph';
  } catch {
    return 'graph';
  }
}

export function saveEvidenceOrder(order: EvidenceOrder) {
  try {
    localStorage.setItem(ORDER_KEY, order);
  } catch {
    // storage blocked: the order still changes, it is just not kept
  }
}

const collator = new Intl.Collator(undefined, { sensitivity: 'accent' });

/**
 * Sorts by graph position like the desktop: rows are formed top to bottom, a node joining the
 * current row while its y is at most ROW_TOLERANCE below the row's first node (so a slanted chain
 * does not merge into one row); each row is then read left to right. Ties keep the file order.
 */
type Entry = { node: BeliefFlowNode; index: number };
const x = (e: Entry) => e.node.position.x;
const y = (e: Entry) => e.node.position.y;

function byGraphPosition(nodes: BeliefFlowNode[]): BeliefFlowNode[] {
  const indexed: Entry[] = nodes.map((node, index) => ({ node, index }));
  indexed.sort((a, b) => y(a) - y(b) || x(a) - x(b) || a.index - b.index);
  const rows: Entry[][] = [];
  for (const entry of indexed) {
    const row = rows[rows.length - 1];
    if (row && y(entry) - y(row[0]) <= ROW_TOLERANCE) {
      row.push(entry);
    } else {
      rows.push([entry]);
    }
  }
  return rows.flatMap((row) => row.sort((a, b) => x(a) - x(b) || y(a) - y(b) || a.index - b.index).map((e) => e.node));
}

/** The nodes in the given order; the input (file order) is not changed. */
export function orderNodes(nodes: BeliefFlowNode[], order: EvidenceOrder): BeliefFlowNode[] {
  switch (order) {
    case 'file':
      return nodes.slice();
    case 'alphabetical':
      return nodes
        .map((node, index) => ({ node, index }))
        .sort((a, b) => collator.compare(a.node.data.name, b.node.data.name) || a.index - b.index)
        .map((e) => e.node);
    case 'evidenceFirst': {
      const sorted = byGraphPosition(nodes);
      return [...sorted.filter((n) => n.data.finding !== null), ...sorted.filter((n) => n.data.finding === null)];
    }
    default:
      return byGraphPosition(nodes);
  }
}
