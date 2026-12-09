// Soft evidence (issues #906, #967): one value per state, sent as set_evidence {likelihood: [...]}
// (weights: how likely what was seen is in each state) or {soft: [...]} (the probability each
// state should end up with, by Jeffrey's rule, the desktop's junction tree option). The service's
// Finding.check takes values >= 0, not all zero, one per state in the node's order.

import type { Finding } from '../protocol/types';

export type SoftMode = 'likelihood' | 'soft';

const MODE_KEY = 'unbbayes.softEvidenceMode';

/** The weights or targets of a soft finding, or null when the finding is not soft. */
export function softValues(finding: Finding | null | undefined): number[] | null {
  if (finding === null || finding === undefined || typeof finding !== 'object') {
    return null;
  }
  return 'likelihood' in finding ? finding.likelihood : 'soft' in finding ? finding.soft : null;
}

/** The mode a dialog opens in: the finding's own, else the last one used in this browser (likelihood at first). */
export function modeOf(finding: Finding | null | undefined): SoftMode {
  if (finding !== null && finding !== undefined && typeof finding === 'object') {
    if ('soft' in finding) {
      return 'soft';
    }
    if ('likelihood' in finding) {
      return 'likelihood';
    }
  }
  try {
    return localStorage.getItem(MODE_KEY) === 'soft' ? 'soft' : 'likelihood';
  } catch {
    return 'likelihood';
  }
}

/** Remembers the mode last applied, as the desktop's option does. */
export function saveMode(mode: SoftMode) {
  try {
    localStorage.setItem(MODE_KEY, mode);
  } catch {
    // storage blocked: the next dialog starts from likelihood again
  }
}

/** The values a dialog starts from: the node's current soft finding, else 1/0 from a hard one, else all ones. */
export function weightsOf(states: string[], finding: Finding | null | undefined): string[] {
  const values = softValues(finding);
  if (values && values.length === states.length) {
    return values.map((w) => String(w));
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

/** The op that enters these values on the node, or null if they can't be sent. */
export function softEvidenceOp(node: string, texts: string[], mode: SoftMode = 'likelihood'): { action: string; args: Record<string, unknown> } | null {
  if (weightsProblem(texts) !== null) {
    return null;
  }
  const values = texts.map((t) => parseWeight(t)!);
  return { action: 'set_evidence', args: { evidence: { [node]: mode === 'soft' ? { soft: values } : { likelihood: values } } } };
}

/** "0.8 : 0.2" for a card's tooltip ("| A, B" for a conditional likelihood), or null when the finding isn't soft. */
export function likelihoodText(finding: Finding | null | undefined): string | null {
  if (finding !== null && finding !== undefined && typeof finding === 'object' && 'conditional' in finding) {
    return `| ${Object.keys(finding.conditional[0]?.given ?? {}).join(', ')}`;
  }
  const values = softValues(finding);
  return values ? values.map((w) => String(Number(w.toPrecision(4)))).join(' : ') : null;
}

/** True for likelihood, Jeffrey or conditional likelihood evidence: evidence that marks no single state. */
export function isSoft(finding: Finding | null | undefined): boolean {
  return finding !== null && finding !== undefined && typeof finding === 'object' && ('likelihood' in finding || 'soft' in finding || 'conditional' in finding);
}
