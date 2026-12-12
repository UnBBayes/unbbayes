// Evidence files (issue #962), in the desktop's format (unbbayes.io.EvidenceIO): one finding per
// line, "Node: state" (or the state's position, counted from 1), with # comments. The desktop only reads
// these; the web also writes them, with hard findings only, since the format has no other kind.

import type { Finding, NetworkDoc } from '../protocol/types';

/** The file for the network's evidence, and the nodes left out because their finding is not a plain state. */
export function evidenceFileText(doc: NetworkDoc): { text: string; skipped: string[] } {
  const lines = [`# UnBBayes evidence${doc.name ? ` for ${doc.name}` : ''}: one "Node: state" per line`];
  const skipped: string[] = [];
  for (const node of doc.nodes) {
    const finding: Finding | undefined = doc.evidence[node.name];
    if (finding === undefined) {
      continue;
    }
    if (typeof finding === 'string') {
      lines.push(stateLine(node.name, finding, node.states.indexOf(finding)));
    } else {
      skipped.push(node.name);
    }
  }
  return { text: lines.join('\n') + '\n', skipped };
}

/**
 * One line. The desktop's tokenizer reads a plain word as a name and anything else (a number such
 * as "2" or "0-10", or a quoted name) wrongly or as an index, so other names are written by index,
 * which both readers take, with the name in a comment (TL review on #987).
 */
function stateLine(node: string, state: string, index: number): string {
  if (/^[A-Za-z_][A-Za-z0-9_-]*$/.test(state) || index < 0) {
    return `${node}: ${state}`;
  }
  // EvidenceIO counts states from 1 (its stateOffset)
  return `${node}: ${index + 1} # ${state.replace(/[\r\n]+/g, ' ')}`;
}

/** At most {@code max} items, and how many more there were. */
export function capped<T>(items: T[], max: number): { shown: T[]; more: number } {
  return { shown: items.slice(0, max), more: Math.max(0, items.length - max) };
}

/** Splits a line as the desktop's tokenizer does: words, or text in quotes; ':' and blanks separate. */
function tokens(line: string): string[] {
  const out: string[] = [];
  const pattern = /"([^"]*)"|'([^']*)'|([^\s:"']+)/g;
  let match: RegExpExecArray | null;
  while ((match = pattern.exec(line)) !== null) {
    out.push(match[1] ?? match[2] ?? match[3]);
  }
  return out;
}

export interface ParsedEvidence {
  /** The findings to send, by node. */
  evidence: Record<string, string>;
  /** Lines that name no node of this network (the desktop skips them too). */
  unknownNodes: string[];
  /** Lines whose state the node does not have. */
  unknownStates: string[];
}

/** Reads an evidence file against the network, as EvidenceIO.loadEvidences does. */
export function parseEvidenceFile(text: string, doc: NetworkDoc): ParsedEvidence {
  const out: ParsedEvidence = { evidence: {}, unknownNodes: [], unknownStates: [] };
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.replace(/#.*$/, '');
    const [name, value] = tokens(line);
    if (name === undefined) {
      continue;
    }
    const node = doc.nodes.find((n) => n.name === name);
    if (!node) {
      out.unknownNodes.push(name);
      continue;
    }
    if (value === undefined) {
      out.unknownStates.push(name);
      continue;
    }
    // a number is the state's position counted from 1, as EvidenceIO's stateOffset has it
    const index = /^\d+$/.test(value) ? Number(value) - 1 : node.states.indexOf(value);
    if (index < 0 || index >= node.states.length) {
      out.unknownStates.push(`${name}: ${value}`);
      continue;
    }
    out.evidence[name] = node.states[index];
  }
  return out;
}
