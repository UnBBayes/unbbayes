// Evidence scenarios from a CSV file (issue #962), as the desktop's CSVMultiEvidenceIO reads them:
// a header of node names, then one scenario per row with a state per column; "?" or an empty
// cell leaves the node without evidence. The desktop's files are tab separated; commas and
// semicolons work too. Each scenario runs alone (query_scenarios), not on top of the network's
// evidence.

import type { NetworkDoc } from '../protocol/types';

/** The most scenarios one query_scenarios call takes (QueryScenarios.MAX_SCENARIOS on the server). */
export const MAX_SCENARIOS = 1000;
/** The most problems kept to show; the rest are only counted. */
export const MAX_PROBLEMS = 50;
/** The largest file read at all: far more than 1000 rows of any real network. */
export const MAX_FILE_BYTES = 5_000_000;

export interface ScenarioFile {
  columns: string[];
  scenarios: Record<string, string>[];
  /** Why the file can't be used, at most {@link MAX_PROBLEMS} of them; empty when it can. */
  problems: string[];
  /** How many problems there are in all. */
  problemCount: number;
}

export interface ScenarioTexts {
  unknownColumn: (c: string) => string;
  unknownState: (row: number, node: string, value: string) => string;
  noRows: string;
  tooMany: (rows: number, max: number) => string;
}

function delimiterOf(header: string): string {
  if (header.includes('\t')) {
    return '\t';
  }
  return (header.match(/;/g)?.length ?? 0) > (header.match(/,/g)?.length ?? 0) ? ';' : ',';
}

/** Splits one line, honouring double quotes ("a,b" and "" inside quotes). */
function cells(line: string, delimiter: string): string[] {
  const out: string[] = [];
  let cell = '';
  let quoted = false;
  for (let i = 0; i < line.length; i++) {
    const c = line[i];
    if (quoted) {
      if (c === '"' && line[i + 1] === '"') {
        cell += '"';
        i++;
      } else if (c === '"') {
        quoted = false;
      } else {
        cell += c;
      }
    } else if (c === '"') {
      quoted = true;
    } else if (c === delimiter) {
      out.push(cell.trim());
      cell = '';
    } else {
      cell += c;
    }
  }
  out.push(cell.trim());
  return out;
}

/** Reads the CSV against the network: node columns by name (case ignored), states by name (case ignored). */
export function parseScenarioCsv(text: string, doc: NetworkDoc, messages: ScenarioTexts): ScenarioFile {
  const lines = text.split(/\r?\n/).filter((l) => l.trim() !== '');
  const problems: string[] = [];
  let problemCount = 0;
  const problem = (p: string) => {
    problemCount++;
    if (problems.length < MAX_PROBLEMS) {
      problems.push(p);
    }
  };
  if (lines.length < 2) {
    return { columns: [], scenarios: [], problems: [messages.noRows], problemCount: 1 };
  }
  // the server takes at most MAX_SCENARIOS per call: refuse a longer file rather than read it all
  if (lines.length - 1 > MAX_SCENARIOS) {
    return { columns: [], scenarios: [], problems: [messages.tooMany(lines.length - 1, MAX_SCENARIOS)], problemCount: 1 };
  }
  const delimiter = delimiterOf(lines[0]);
  const header = cells(lines[0], delimiter);
  const columns = header.map((h) => {
    const node = doc.nodes.find((n) => n.name === h) ?? doc.nodes.find((n) => n.name.toLowerCase() === h.toLowerCase());
    if (!node || node.type === 'utility') {
      problem(messages.unknownColumn(h));
      return null;
    }
    return node;
  });
  const scenarios: Record<string, string>[] = [];
  lines.slice(1).forEach((line, r) => {
    const values = cells(line, delimiter);
    const scenario: Record<string, string> = {};
    columns.forEach((node, c) => {
      const value = values[c] ?? '';
      if (!node || value === '' || value === '?') {
        return;
      }
      const state = node.states.find((s) => s === value) ?? node.states.find((s) => s.toLowerCase() === value.toLowerCase());
      if (state === undefined) {
        problem(messages.unknownState(r + 1, node.name, value));
      } else {
        scenario[node.name] = state;
      }
    });
    scenarios.push(scenario);
  });
  return { columns: columns.flatMap((n) => (n ? [n.name] : [])), scenarios, problems, problemCount };
}

export interface ScenarioResult {
  posteriors?: { node: string; probabilities: number[] }[];
  probabilityOfEvidence?: number | null;
  error?: string;
}

export interface ScenariosData {
  targets: { node: string; states: string[] }[];
  scenarios: ScenarioResult[];
}

function csvCell(value: string): string {
  return /[",\n]/.test(value) ? `"${value.replace(/"/g, '""')}"` : value;
}

/** The results as a CSV: the scenario's number and evidence, then P(node = state) per target state. */
export function resultsCsv(file: ScenarioFile, data: ScenariosData, impossible: string): string {
  const heads = ['scenario', ...file.columns, ...data.targets.flatMap((t) => t.states.map((s) => `P(${t.node}=${s})`)), 'P(evidence)'];
  const rows = data.scenarios.map((result, i) => {
    const evidence = file.columns.map((c) => file.scenarios[i]?.[c] ?? '?');
    if (result.error !== undefined || !result.posteriors) {
      return [String(i + 1), ...evidence, ...data.targets.flatMap((t) => t.states.map(() => impossible)), impossible];
    }
    const byNode = new Map(result.posteriors.map((p) => [p.node, p.probabilities]));
    return [
      String(i + 1),
      ...evidence,
      ...data.targets.flatMap((t) => (byNode.get(t.node) ?? []).map((p) => String(p))),
      result.probabilityOfEvidence === null || result.probabilityOfEvidence === undefined ? '' : String(result.probabilityOfEvidence),
    ];
  });
  return [heads, ...rows].map((r) => r.map(csvCell).join(',')).join('\n') + '\n';
}
