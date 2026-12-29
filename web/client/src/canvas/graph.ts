// The canvas's pure parts (issue #795): the network document as React Flow nodes and edges, the
// local cycle check, and the ops a canvas gesture sends. No React here, so it is tested alone.

import { MarkerType, type Edge as FlowEdge, type Node as FlowNode } from '@xyflow/react';

import type { Messages } from '../i18n';
import type { BeliefsMessage, Edge, Finding, NetworkDoc } from '../protocol/types';
import { toView, type Spread } from './spread';

/** One state of a node as its belief bar shows it. */
export interface Bar {
  state: string;
  /** Between 0 and 1; null when the service has not sent beliefs for this node. */
  probability: number | null;
  /** A decision's option (#908): its expected utility; the bar then shows its place between the worst and the best. */
  utility?: number;
  /** True for the decision's best option, while the decision is open: once it is made, the options are no longer compared (#3609). */
  best?: boolean;
  /** True for a decision's option under which the evidence is impossible: it has no expected utility (#3490). */
  impossible?: boolean;
  /** The option chosen instead, when the decision is already made: nothing was computed for this one (#3521). */
  chosen?: string;
  /** Why the decision has no expected utilities yet (#3528). */
  missing?: MissingUtilities;
  /** The evidence that depends on the decision: the utility answers a what-if, and a bar would say which option to choose (#3528). */
  whatIf?: string[];
}

/** What to do about a decision without expected utilities: decide, or add or remove evidence. No evidence is named if the network is too large. */
export interface MissingUtilities {
  decide: string;
  enter: string[];
  remove: string[];
}

/** One decision's expected utilities, as expected_utilities returns them (#908). */
export interface DecisionUtilities {
  options: string[];
  /** null for an option under which the evidence is impossible (#3490), and for each one while {@link noUtilities} is set */
  expectedUtilities: (number | null)[];
  /** null if no option is the best, for the reason in {@link noUtilities} or {@link noBest} */
  best: string | null;
  /** `best` and the options that are equally good (#3531) */
  bestOptions?: string[];
  /** True when the evidence has the decision already made, for `best` (#3521) */
  fixedByEvidence?: boolean;
  /** The options that the evidence rules out (#3490) */
  impossible?: string[];
  noUtilities?: MissingUtilities;
  /** The evidence that depends on this decision: its numbers answer a what-if, and no option is the best (#3528) */
  noBest?: string[];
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
  /** True on an explanation node (#970), drawn in the desktop's explanation colour. */
  explanation?: boolean;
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
 * from {@code previous} so that an update from the service does not drop them. {@code spread} scales
 * the file's positions for the view only (#1257).
 */
export function toFlowNodes(
  doc: NetworkDoc,
  beliefs: BeliefsMessage | null,
  stale: boolean,
  previous: BeliefFlowNode[] = [],
  utilities: ReadonlyMap<string, DecisionUtilities> | null = null,
  spread: Spread | null = null,
): BeliefFlowNode[] {
  const before = new Map(previous.map((n) => [n.id, n]));
  const posteriors = new Map((beliefs?.posteriors ?? []).map((p) => [p.node, p]));
  return doc.nodes.map((node) => {
    const posterior = posteriors.get(node.name);
    const matches = posterior && posterior.states.length === node.states.length && posterior.states.every((s, i) => s === node.states[i]);
    const bars =
      node.type === 'utility' || node.type === 'continuous'
        ? [] // its one state is a placeholder; the table holds the utilities (a continuous node has no states, #1207)
        : node.type === 'decision'
          ? decisionBars(node.states, utilities?.get(node.name))
          : node.states.map((state, i) => ({ state, probability: matches ? posterior.probabilities[i] : null }));
    const old = before.get(node.name);
    // a spread is the view's scaling of the file's positions (#1257); a node being dragged keeps its own
    const position = old?.dragging ? old.position : spread ? toView(spread, { x: node.x, y: node.y }) : { x: node.x, y: node.y };
    return {
      id: node.name,
      type: 'belief',
      position,
      selected: old?.selected ?? false,
      dragging: old?.dragging,
      // without its size React Flow hides a card, half a card away, until it has measured it again: a flicker with every
      // press of an arrow key (#4038). It measures again by itself when the size changes
      ...(old?.measured ? { measured: old.measured } : {}),
      data: { name: node.name, type: node.type, bars, stale, finding: doc.evidence[node.name] ?? null, color: node.color ?? null, ...(node.explanation ? { explanation: true } : {}) },
    };
  });
}

/**
 * A decision's options with their expected utilities (#908): the bar goes from the worst option
 * (empty) to the best (full), as the numbers can be any sign and size. No values while the
 * utilities are not known or are for other options.
 */
export function decisionBars(options: string[], eu: DecisionUtilities | undefined): Bar[] {
  const fits = !!eu && eu.options.length === options.length && eu.options.every((o, i) => o === options[i]);
  if (!fits) {
    return options.map((state) => ({ state, probability: null }));
  }
  const values = eu.expectedUtilities;
  // once the decision is made, the engine has a 0 for the other options that is no expected utility
  const made = eu.fixedByEvidence === true;
  const notChosen = (i: number) => made && options[i] !== eu.best;
  // `best` is then the option chosen, whatever its utility, and nothing compares it with the others (#3609)
  const isBest = (state: string) => !made && (eu.bestOptions ? eu.bestOptions.includes(state) : state === eu.best);
  const known = values.filter((v, i): v is number => v !== null && !notChosen(i));
  const low = Math.min(...known);
  const high = Math.max(...known);
  return options.map((state, i) => {
    const utility = values[i];
    if (notChosen(i)) {
      return { state, probability: null, chosen: eu.best! };
    }
    if (eu.noUtilities && !eu.impossible?.includes(state)) {
      return { state, probability: null, missing: eu.noUtilities };
    }
    return utility === null
      ? { state, probability: null, impossible: true }
      : { state, utility, probability: high === low ? 1 : (utility - low) / (high - low), best: isBest(state), ...(eu.noBest ? { whatIf: eu.noBest } : {}) };
  });
}

/**
 * Which states have the longest bar, drawn in blue (#3034): all of those that share it. The lengths are compared before
 * rounding. A decision's length is where its option stands from the worst to the best, so the best options are these.
 */
export function mostLikely(bars: Bar[]): boolean[] {
  const max = Math.max(0, ...bars.map((b) => b.probability ?? 0));
  return bars.map((b) => b.probability !== null && max > 0 && b.probability >= max - 1e-6);
}

/** The expected_utilities result as decisions by name; null if it isn't one. */
export function utilitiesOf(data: unknown): Map<string, DecisionUtilities> | null {
  const decisions = (data as { decisions?: unknown } | null)?.decisions;
  if (!Array.isArray(decisions)) {
    return null;
  }
  const ret = new Map<string, DecisionUtilities>();
  for (const d of decisions as { node?: unknown; options?: unknown; expectedUtilities?: unknown; best?: unknown; bestOptions?: unknown; fixedByEvidence?: unknown; impossible?: unknown; noUtilities?: unknown; noBest?: unknown }[]) {
    if (typeof d?.node === 'string' && Array.isArray(d.options) && Array.isArray(d.expectedUtilities) && (typeof d.best === 'string' || d.best === null)) {
      const missing = d.noUtilities as MissingUtilities | null | undefined;
      const whatIf = (d.noBest as { evidence?: string[] } | null | undefined)?.evidence;
      ret.set(d.node, { options: d.options as string[], expectedUtilities: d.expectedUtilities as (number | null)[], best: d.best, ...(Array.isArray(d.bestOptions) ? { bestOptions: d.bestOptions as string[] } : {}), ...(d.fixedByEvidence === true ? { fixedByEvidence: true } : {}), ...(Array.isArray(d.impossible) ? { impossible: d.impossible as string[] } : {}), ...(missing ? { noUtilities: { decide: missing.decide, enter: missing.enter, remove: missing.remove } } : {}), ...(whatIf ? { noBest: whatIf } : {}) });
    }
  }
  return ret;
}

/** What the status bar says about expected utilities that are missing, or that are no advice; the earlier decision's if there are several (#3528). */
export function utilitiesNote(doc: NetworkDoc, utilities: ReadonlyMap<string, DecisionUtilities>, messages: Pick<Messages, 'missingUtilities' | 'noBestOption'>): string | null {
  const earliest = (has: (eu: DecisionUtilities) => unknown) => {
    const found = [...utilities].filter(([, eu]) => has(eu));
    return found.find(([name]) => !found.some(([other]) => other !== name && wouldCycle(doc, name, other)));
  };
  const missing = earliest((eu) => eu.noUtilities);
  if (missing) {
    return messages.missingUtilities(missing[0], missing[1].noUtilities!);
  }
  const whatIf = earliest((eu) => eu.noBest);
  return whatIf ? messages.noBestOption(whatIf[0], whatIf[1].noBest!) : null;
}

/** A utility as a card shows it: up to two decimals, no trailing zeros. */
export function utilityText(value: number): string {
  return String(Number(value.toFixed(2)));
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
