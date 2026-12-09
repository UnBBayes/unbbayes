// The analysis panel's requests and answers (issue #907): the action layer's read-only
// evidence_impact, d_separated and check_network, run with NetworkStore.read.

import type { Finding, NetworkDoc, OpAnswer } from '../protocol/types';

/** One finding's effect on the target, as evidence_impact returns it. */
export interface Impact {
  node: string;
  finding: Finding;
  with: number;
  without: number;
  difference: number;
  direction: 'up' | 'down' | 'none';
  dSeparated: boolean;
  paths: { nodes: string[]; text: string }[];
  morePaths: boolean;
}

export interface ImpactResult {
  target: string;
  state: string;
  with: number;
  prior: number;
  impacts: Impact[];
  biggest: string | null;
  pathNodes: string[];
}

export interface SeparationResult {
  x: string[];
  y: string[];
  z: string[];
  dSeparated: boolean | null;
  dSeparatedFromX: string[];
}

export interface Problem {
  node: string | null;
  kind: string;
  problem: string;
}

export interface CheckResult {
  problems: Problem[];
  count: number;
  compiles: boolean | null;
  notListed: number;
}

/** What a read gave: its data, or the service's reason for refusing it. */
export type Outcome<T> = { ok: true; data: T } | { ok: false; error: string };

/** The data of an accepted read, or the error of a refused one. */
export function outcome<T>(answer: OpAnswer): Outcome<T> {
  if (answer.type === 'accepted' && answer.result?.ok && answer.result.data) {
    return { ok: true, data: answer.result.data as unknown as T };
  }
  const error = answer.error;
  if (error) {
    return { ok: false, error: error.hint ? `${error.message} ${error.hint}` : error.message };
  }
  return { ok: false, error: answer.type === 'busy' ? 'busy' : 'refused' };
}

/** Chance nodes without evidence: the targets evidence_impact accepts. */
export function impactTargets(doc: NetworkDoc): string[] {
  return doc.nodes.filter((n) => n.type === 'chance' && doc.evidence[n.name] === undefined).map((n) => n.name);
}

/** Which role a node has in a d-separation question: none, X, Y or the given nodes Z. */
export type Role = '' | 'x' | 'y' | 'z';

/** The starting roles: the nodes with a hard finding (an observed state) are given. */
export function initialRoles(doc: NetworkDoc): Record<string, Role> {
  return Object.fromEntries(doc.nodes.map((n) => [n.name, typeof doc.evidence[n.name] === 'string' ? 'z' : '']));
}

/** The d_separated arguments for these roles, in the network's node order; null without an X. */
export function separationArgs(doc: NetworkDoc, roles: Record<string, Role>): { x: string[]; y: string[]; z: string[] } | null {
  const pick = (role: Role) => doc.nodes.filter((n) => roles[n.name] === role).map((n) => n.name);
  const x = pick('x');
  return x.length === 0 ? null : { x, y: pick('y'), z: pick('z') };
}

/** A finding in words for the impact list: "yes", "not yes", or "soft 0.8 : 0.2". */
export function findingText(finding: Finding, softLabel: string): string {
  if (typeof finding === 'string') {
    return finding;
  }
  if ('not' in finding) {
    return `≠ ${finding.not}`;
  }
  if ('conditional' in finding) {
    return `${softLabel} | ${Object.keys(finding.conditional[0]?.given ?? {}).join(', ')}`;
  }
  const values = 'soft' in finding ? finding.soft : finding.likelihood;
  return `${softLabel} ${values.map((w) => String(Number(w.toPrecision(3)))).join(' : ')}`;
}

/** A probability as the cards show it, with one decimal. */
export function percent(p: number): string {
  return `${(p * 100).toFixed(1)}%`;
}

/** A signed change in percentage points: "+12.3 pp", "−4.0 pp". */
export function points(d: number): string {
  const value = (Math.abs(d) * 100).toFixed(1);
  return d > 0 ? `+${value}` : d < 0 ? `−${value}` : value;
}
