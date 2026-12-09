// The evaluation tab's request and answer (issue #968): the desktop's "Evaluate network" over the
// action layer's read-only evaluate. The setup mirrors the desktop dialog: a target, and for every
// other chance node whether it is evidence, a condition (a state it is assumed to be in) and the
// cost of observing it.

import type { NetworkDoc } from '../protocol/types';

export type EvaluationMethod = 'approximate' | 'exact';

/** One evidence node's row, as evaluate returns it (best marginal improvement first). */
export interface EvidenceRow {
  node: string;
  marginalPcc: number;
  marginalImprovement: number;
  individualPcc: number;
  cost: number;
  costRate: number;
}

export interface EvaluationResult {
  target: string;
  states: string[];
  /** confusionMatrix[i][j]: P(the evidence points to state i | the true state is j). */
  confusionMatrix: number[][];
  pcc: number;
  evidence: EvidenceRow[];
  conditions: Record<string, string>;
  method: EvaluationMethod;
  sampleSize?: number;
  seed?: number;
  /** Null when it can't be estimated (a state sampled fewer than twice). */
  standardError?: number | null;
  unsampledStates?: string[];
}

export interface EvaluationSetup {
  target: string;
  /** Evidence nodes, by name. */
  evidence: Record<string, boolean>;
  /** A condition's state by node name; '' for none. */
  conditions: Record<string, string>;
  /** Costs as typed, by node name. */
  costs: Record<string, string>;
  method: EvaluationMethod;
  sampleSize: string;
  seed: string;
}

export const DEFAULT_SAMPLE_SIZE = 10000;

/** Chance nodes: the only ones evaluate accepts (it refuses networks with other kinds). */
export function chanceNodes(doc: NetworkDoc): string[] {
  return doc.nodes.filter((n) => n.type === 'chance').map((n) => n.name);
}

/** The starting setup: the first chance node as target; the observed states as conditions. */
export function initialSetup(doc: NetworkDoc, target?: string): EvaluationSetup {
  const chance = chanceNodes(doc);
  const conditions: Record<string, string> = {};
  for (const name of chance) {
    const finding = doc.evidence[name];
    conditions[name] = typeof finding === 'string' && name !== target ? finding : '';
  }
  const picked = target && chance.includes(target) ? target : (chance[0] ?? '');
  conditions[picked] = '';
  return { target: picked, evidence: {}, conditions, costs: {}, method: 'approximate', sampleSize: String(DEFAULT_SAMPLE_SIZE), seed: '' };
}

/** Why the setup can't run yet, or null when it can. */
export type SetupProblem = 'target' | 'evidence' | 'sampleSize' | 'seed' | 'cost';

/**
 * The evaluate arguments for a setup, in the network's node order, or the first problem with it.
 * Evidence nodes and the target carry no condition; costs are sent only when not zero.
 */
export function evaluationArgs(doc: NetworkDoc, setup: EvaluationSetup): { args: Record<string, unknown> } | { problem: SetupProblem } {
  const chance = chanceNodes(doc);
  if (!chance.includes(setup.target)) {
    return { problem: 'target' };
  }
  const evidence = chance.filter((n) => n !== setup.target && setup.evidence[n]);
  if (evidence.length === 0) {
    return { problem: 'evidence' };
  }
  const args: Record<string, unknown> = { target: setup.target, evidence };
  const conditions: Record<string, string> = {};
  for (const name of chance) {
    const state = setup.conditions[name];
    // the exact method compiles for every configuration, which drops conditions: the service refuses them
    if (state && name !== setup.target && !setup.evidence[name] && setup.method !== 'exact') {
      conditions[name] = state;
    }
  }
  if (Object.keys(conditions).length > 0) {
    args.conditions = conditions;
  }
  const costs: Record<string, number> = {};
  for (const name of evidence) {
    const typed = (setup.costs[name] ?? '').trim();
    if (typed === '') {
      continue;
    }
    const cost = Number(typed);
    if (!Number.isFinite(cost) || cost < 0) {
      return { problem: 'cost' };
    }
    if (cost !== 0) {
      costs[name] = cost;
    }
  }
  if (Object.keys(costs).length > 0) {
    args.costs = costs;
  }
  if (setup.method === 'exact') {
    args.method = 'exact';
    return { args };
  }
  const size = Number(setup.sampleSize.trim());
  if (!Number.isInteger(size) || size < 1 || size > 1000000) {
    return { problem: 'sampleSize' };
  }
  args.sampleSize = size;
  if (setup.seed.trim() !== '') {
    const seed = Number(setup.seed.trim());
    if (!Number.isSafeInteger(seed)) {
      return { problem: 'seed' };
    }
    args.seed = seed;
  }
  return { args };
}
