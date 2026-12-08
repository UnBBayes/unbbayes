// The canvas's pure parts (issue #795): the network document as React Flow nodes and edges, the
// local cycle check, and the ops a canvas gesture sends. No React here, so it is tested alone.

import { MarkerType, type Edge as FlowEdge, type Node as FlowNode } from '@xyflow/react';

import type { BeliefsMessage, Edge, Finding, NetworkDoc } from '../protocol/types';

/** One state of a node as its belief bar shows it. */
export interface Bar {
  state: string;
  /** Between 0 and 1; null when the service has not sent beliefs for this node. */
  probability: number | null;
}

/** What a node on the canvas shows. */
export type BeliefNodeData = {
  name: string;
  type: string;
  bars: Bar[];
  /** True while the bars are from an older version than the network shown. */
  stale: boolean;
  /** The finding on this node, if any. */
  finding: Finding | null;
  /** A picked colour as #rrggbb (#964), or null for the type's colour. */
  color: string | null;
  [key: string]: unknown;
};

export type BeliefFlowNode = FlowNode<BeliefNodeData, 'belief'>;

/** An op as NetworkStore.edit takes it. */
export interface CanvasOp {
  action: string;
  args: Record<string, unknown>;
}

/** The React Flow id of the arc from {@code from} to {@code to}. */
export function edgeId(edge: Edge): string {
  return `${edge.from}->${edge.to}`;
}

/**
 * The network as React Flow nodes. Selection, and the position of a node being dragged, come
 * from {@code previous} so that an update from the service does not drop them.
 */
export function toFlowNodes(doc: NetworkDoc, beliefs: BeliefsMessage | null, stale: boolean, previous: BeliefFlowNode[] = []): BeliefFlowNode[] {
  const before = new Map(previous.map((n) => [n.id, n]));
  const posteriors = new Map((beliefs?.posteriors ?? []).map((p) => [p.node, p]));
  return doc.nodes.map((node) => {
    const posterior = posteriors.get(node.name);
    const matches = posterior && posterior.states.length === node.states.length && posterior.states.every((s, i) => s === node.states[i]);
    const bars = node.states.map((state, i) => ({ state, probability: matches ? posterior.probabilities[i] : null }));
    const old = before.get(node.name);
    const position = old?.dragging ? old.position : { x: node.x, y: node.y };
    return {
      id: node.name,
      type: 'belief',
      position,
      selected: old?.selected ?? false,
      dragging: old?.dragging,
      data: { name: node.name, type: node.type, bars, stale, finding: doc.evidence[node.name] ?? null, color: node.color ?? null },
    };
  });
}

/** The network's arcs as React Flow edges, keeping which ones are selected. */
export function toFlowEdges(doc: NetworkDoc, previous: FlowEdge[] = []): FlowEdge[] {
  const selected = new Set(previous.filter((e) => e.selected).map((e) => e.id));
  return doc.edges.map((edge) => {
    const id = edgeId(edge);
    // straight arcs with a closed head in the arc colour, as the desktop draws them (#899)
    return {
      id,
      source: edge.from,
      target: edge.to,
      type: 'straight',
      selected: selected.has(id),
      markerEnd: { type: MarkerType.ArrowClosed, width: 16, height: 16, color: 'var(--ub-arc)' },
    };
  });
}

/** True if an arc from {@code from} to {@code to} would close a directed cycle (or is a loop). */
export function wouldCycle(doc: NetworkDoc, from: string, to: string): boolean {
  if (from === to) {
    return true;
  }
  // a cycle exists if `from` can already be reached from `to`
  const children = new Map<string, string[]>();
  for (const e of doc.edges) {
    children.set(e.from, [...(children.get(e.from) ?? []), e.to]);
  }
  const seen = new Set<string>();
  const queue = [to];
  while (queue.length > 0) {
    const name = queue.pop()!;
    if (name === from) {
      return true;
    }
    if (!seen.has(name)) {
      seen.add(name);
      queue.push(...(children.get(name) ?? []));
    }
  }
  return false;
}

/** The first of base1, base2, ... that no node has. */
export function freeName(doc: NetworkDoc, base: string): string {
  const taken = new Set(doc.nodes.map((n) => n.name));
  for (let i = 1; ; i++) {
    if (!taken.has(`${base}${i}`)) {
      return `${base}${i}`;
    }
  }
}

/** Sends {@code ops} as they are: nothing, one op, or one batch (one undo step, all or nothing). */
export function asOne(ops: CanvasOp[], name?: string): CanvasOp | null {
  if (ops.length === 0) {
    return null;
  }
  if (ops.length === 1) {
    return ops[0];
  }
  return { action: 'batch', args: { actions: ops, ...(name ? { name } : {}) } };
}

/**
 * The ops that delete these nodes and arcs. Arcs that touch a deleted node go with it, so only
 * the others are removed one by one.
 */
export function deleteOps(nodes: string[], edges: Edge[]): CanvasOp[] {
  const gone = new Set(nodes);
  const ops: CanvasOp[] = edges
    .filter((e) => !gone.has(e.from) && !gone.has(e.to))
    .map((e) => ({ action: 'remove_edge', args: { from: e.from, to: e.to } }));
  return ops.concat(nodes.map((name) => ({ action: 'remove_node', args: { name } })));
}

/** The move_node ops for nodes dropped at new positions (rounded; unmoved nodes send nothing). */
export function moveOps(doc: NetworkDoc, dropped: { id: string; position: { x: number; y: number } }[]): CanvasOp[] {
  const ops: CanvasOp[] = [];
  for (const d of dropped) {
    const node = doc.nodes.find((n) => n.name === d.id);
    const x = Math.round(d.position.x);
    const y = Math.round(d.position.y);
    if (node && (node.x !== x || node.y !== y)) {
      ops.push({ action: 'move_node', args: { name: d.id, x, y } });
    }
  }
  return ops;
}

/** How a state of a node shows its finding: observed, ruled out, or neither. */
export type StateMark = 'observed' | 'ruledOut' | null;

/** The mark of each state of a node with this finding; soft evidence marks no single state. */
export function stateMarks(states: string[], finding: Finding | null): StateMark[] {
  return states.map((state) => {
    if (finding === state) {
      return 'observed';
    }
    if (finding !== null && typeof finding === 'object' && 'not' in finding && finding.not === state) {
      return 'ruledOut';
    }
    return null;
  });
}

/** True if a node of this type can take a finding by clicking a state: chance and decision nodes. */
export function takesEvidence(type: string): boolean {
  return type === 'chance' || type === 'decision';
}

/**
 * The op a click on a state sends: clear the node when that state is already observed, else
 * observe it (which replaces any other finding on the node). With {@code ruleOut} (an Alt-click,
 * #900) it rules the state out ({"not": state}) instead, or clears the node if that state is
 * already ruled out. Null for an unknown node or state.
 */
export function evidenceOp(doc: NetworkDoc, node: string, state: string, ruleOut = false): CanvasOp | null {
  const target = doc.nodes.find((n) => n.name === node);
  if (!target || !takesEvidence(target.type) || !target.states.includes(state)) {
    return null;
  }
  const finding = doc.evidence[node];
  if (ruleOut) {
    if (finding !== undefined && typeof finding === 'object' && 'not' in finding && finding.not === state) {
      return { action: 'clear_evidence', args: { nodes: [node] } };
    }
    return { action: 'set_evidence', args: { evidence: { [node]: { not: state } } } };
  }
  if (finding === state) {
    return { action: 'clear_evidence', args: { nodes: [node] } };
  }
  return { action: 'set_evidence', args: { evidence: { [node]: state } } };
}

/** The op that removes all evidence, or null when there is none. */
export function clearAllOp(doc: NetworkDoc): CanvasOp | null {
  return Object.keys(doc.evidence).length === 0 ? null : { action: 'clear_evidence', args: {} };
}
