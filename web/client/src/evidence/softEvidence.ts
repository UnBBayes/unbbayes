// Soft (likelihood, "virtual") evidence (issue #906): one weight per state, sent as
// set_evidence {likelihood: [...]}. The service's Finding.check takes weights >= 0, not all zero,
// one per state in the node's order; only their ratios matter.

import type { Finding } from '../protocol/types';

/** The weights a dialog starts from: the node's current finding as a likelihood, or all ones. */
export function weightsOf(states: string[], finding: Finding | null | undefined): string[] {
  if (finding !== null && finding !== undefined && typeof finding === 'object' && 'likelihood' in finding && finding.likelihood.length === states.length) {
    return finding.likelihood.map((w) => String(w));
  }
  if (typeof finding === 'string') {
    return states.map((s) => (s === finding ? '1' : '0'));
  }
  if (finding !== null && finding !== undefined && typeof finding === 'object' && 'not' in finding) {
    return states.map((s) => (s === finding.not ? '0' : '1'));
  }
  return states.map(() => '1');
}

/** A typed weight as a number, or null if it isn't a finite number >= 0. */
export function parseWeight(text: string): number | null {
  const trimmed = text.trim().replace(',', '.');
  if (trimmed === '' || !/^[0-9]*\.?[0-9]*(e[+-]?[0-9]+)?$/i.test(trimmed)) {
    return null;
  }
  const value = Number(trimmed);
  return Number.isFinite(value) && value >= 0 ? value : null;
}

export type WeightsProblem = 'invalid' | 'allZero' | null;

/** Why these weights can't be sent, or null when they can. */
export function weightsProblem(texts: string[]): WeightsProblem {
  const values = texts.map(parseWeight);
  if (values.some((v) => v === null)) {
    return 'invalid';
  }
  return values.every((v) => v === 0) ? 'allZero' : null;
}

/** Each weight as a share of their sum (for the preview bars); zeros when they can't be read. */
export function shares(texts: string[]): number[] {
  const values = texts.map((t) => parseWeight(t) ?? 0);
  const sum = values.reduce((a, b) => a + b, 0);
  return values.map((v) => (sum > 0 ? v / sum : 0));
}

/** The op that enters these weights on the node, or null if they can't be sent. */
export function softEvidenceOp(node: string, texts: string[]): { action: string; args: Record<string, unknown> } | null {
  if (weightsProblem(texts) !== null) {
    return null;
  }
  const likelihood = texts.map((t) => parseWeight(t)!);
  return { action: 'set_evidence', args: { evidence: { [node]: { likelihood } } } };
}

/** "0.8 : 0.2" for a card's tooltip ("| A, B" for a conditional likelihood), or null when the finding isn't soft. */
export function likelihoodText(finding: Finding | null | undefined): string | null {
  if (finding !== null && finding !== undefined && typeof finding === 'object' && 'likelihood' in finding) {
    return finding.likelihood.map((w) => String(Number(w.toPrecision(4)))).join(' : ');
  }
  if (finding !== null && finding !== undefined && typeof finding === 'object' && 'conditional' in finding) {
    return `| ${Object.keys(finding.conditional[0]?.given ?? {}).join(', ')}`;
  }
  return null;
}

/** True for a likelihood or a conditional likelihood: evidence that marks no single state. */
export function isSoft(finding: Finding | null | undefined): boolean {
  return finding !== null && finding !== undefined && typeof finding === 'object' && ('likelihood' in finding || 'conditional' in finding);
}
