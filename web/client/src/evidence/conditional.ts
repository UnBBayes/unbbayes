// Conditional likelihood (issue #966), the desktop's ConditionalLikelihoodEvidenceDialogBuilder:
// weights for the node's states for each combination of states of chosen other nodes, sent as
// set_evidence {conditional: [{given, weights}]}. The service enters it as a virtual node whose
// parents are the node and the given nodes, which must share a clique (e.g. the node's parents).

import type { ConditionalRow, Finding, NetworkDoc, NetworkNode } from '../protocol/types';
import { parseWeight } from './softEvidence';

/** Nodes a conditional likelihood can be given: chance and decision nodes other than the node. */
export function conditionCandidates(doc: NetworkDoc, node: NetworkNode): NetworkNode[] {
  return doc.nodes.filter((n) => n.name !== node.name && (n.type === 'chance' || n.type === 'decision'));
}

/** The given nodes a dialog starts with: the finding's, else the node's parents that can be given. */
export function initialGiven(doc: NetworkDoc, node: NetworkNode, finding: Finding | null | undefined): string[] {
  if (finding && typeof finding === 'object' && 'conditional' in finding && finding.conditional.length > 0) {
    return Object.keys(finding.conditional[0].given);
  }
  const candidates = new Set(conditionCandidates(doc, node).map((n) => n.name));
  return node.parents.filter((p) => candidates.has(p));
}

/** Every combination of the given nodes' states, the first node changing slowest. */
export function combinations(doc: NetworkDoc, given: string[]): Record<string, string>[] {
  let out: Record<string, string>[] = [{}];
  for (const name of given) {
    const states = doc.nodes.find((n) => n.name === name)?.states ?? [];
    out = out.flatMap((c) => states.map((s) => ({ ...c, [name]: s })));
  }
  return given.length === 0 ? [] : out;
}

/** A stable key for a combination, for the grid's state. */
export function comboKey(combo: Record<string, string>, given: string[]): string {
  return JSON.stringify(given.map((g) => combo[g]));
}

/** The weights typed for each combination, from the finding where it has that combination, else all ones. */
export function initialWeights(node: NetworkNode, combos: Record<string, string>[], given: string[], finding: Finding | null | undefined): Record<string, string[]> {
  const rows: ConditionalRow[] = finding && typeof finding === 'object' && 'conditional' in finding ? finding.conditional : [];
  const out: Record<string, string[]> = {};
  for (const combo of combos) {
    const row = rows.find((r) => given.every((g) => r.given[g] === combo[g]) && Object.keys(r.given).length === given.length);
    out[comboKey(combo, given)] = row && row.weights.length === node.states.length ? row.weights.map(String) : node.states.map(() => '1');
  }
  return out;
}

export type ConditionalProblem = 'noGiven' | 'invalid' | 'allZero' | null;

/** The op for the grid, or why it can't be sent. */
export function conditionalOp(node: string, combos: Record<string, string>[], given: string[], weights: Record<string, string[]>): { op: { action: string; args: Record<string, unknown> } | null; problem: ConditionalProblem } {
  if (given.length === 0) {
    return { op: null, problem: 'noGiven' };
  }
  const rows: ConditionalRow[] = [];
  let positive = false;
  for (const combo of combos) {
    const values = (weights[comboKey(combo, given)] ?? []).map(parseWeight);
    if (values.some((v) => v === null)) {
      return { op: null, problem: 'invalid' };
    }
    positive ||= values.some((v) => v! > 0);
    rows.push({ given: { ...combo }, weights: values as number[] });
  }
  if (!positive) {
    return { op: null, problem: 'allZero' };
  }
  return { op: { action: 'set_evidence', args: { evidence: { [node]: { conditional: rows } } } }, problem: null };
}
