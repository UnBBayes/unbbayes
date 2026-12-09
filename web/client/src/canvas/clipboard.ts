// Copy, cut and paste of nodes (issue #909). The copied nodes travel as JSON text on the system
// clipboard, so they paste into another tab or network too. A paste is one batch: add_node for
// each node (a taken name gets a free one), add_edge for the arcs between copied nodes, and
// set_cpt for each table whose parents were all copied (the others keep add_node's default).

import type { NetworkDoc, TableRow } from '../protocol/types';
import { asOne, type CanvasOp } from './graph';

/** The marker that tells our clipboard text from any other. */
export const CLIPBOARD_KIND = 'unbbayes/nodes';

export interface ClipNode {
  name: string;
  /** Left out for a chance node, as in add_node (#908). */
  type?: 'decision' | 'utility';
  states: string[];
  description?: string;
  x: number;
  y: number;
  /** The table, when every parent was copied too; given by the copied names. */
  rows?: TableRow[];
}

export interface Clip {
  kind: typeof CLIPBOARD_KIND;
  nodes: ClipNode[];
  edges: { from: string; to: string }[];
}

/** What copying these nodes puts on the clipboard; null when none of them can be copied. */
export function copyNodes(doc: NetworkDoc, names: string[]): Clip | null {
  const chosen = new Set(names);
  const nodes = doc.nodes.filter((n) => chosen.has(n.name) && (n.type === 'chance' || n.type === 'decision' || n.type === 'utility'));
  if (nodes.length === 0) {
    return null;
  }
  const copied = new Set(nodes.map((n) => n.name));
  return {
    kind: CLIPBOARD_KIND,
    nodes: nodes.map((n) => {
      const clip: ClipNode = { name: n.name, states: [...n.states], x: n.x, y: n.y };
      if (n.type === 'decision' || n.type === 'utility') {
        clip.type = n.type;
      }
      if (n.description && n.description !== n.name) {
        clip.description = n.description;
      }
      // a table makes sense only when the same parents come along; a default one isn't worth sending
      if (n.table && !n.table.defaultTable && n.parents.every((p) => copied.has(p))) {
        clip.rows = n.table.rows.map((r) => ({ given: { ...r.given }, probabilities: [...r.probabilities] }));
      }
      return clip;
    }),
    edges: doc.edges.filter((e) => copied.has(e.from) && copied.has(e.to)).map((e) => ({ ...e })),
  };
}

/**
 * The longest clipboard text read as a clip: longer text is not parsed at all. A clip that long
 * would make an op over {@link MAX_OP_CHARS} anyway.
 */
export const MAX_CLIP_CHARS = 2_000_000;

/**
 * The longest op a paste may send, as JSON. The server closes the socket on a message over
 * 1 MiB (unbbayes.web.ws-max-message-size), and the store resends unanswered ops on reconnect,
 * so an op over that would never get through; this leaves room for the envelope.
 */
export const MAX_OP_CHARS = 1_000_000;

/** True for text too long to be read as a clip that still says it is one, to tell the user. */
export function isOversizedClip(text: string | null | undefined): boolean {
  return !!text && text.length > MAX_CLIP_CHARS && text.slice(0, 200).includes(CLIPBOARD_KIND);
}

/** The length of the op as the store sends it. */
export function opChars(op: CanvasOp): number {
  return JSON.stringify({ type: 'op', ...op }).length;
}

const isString = (value: unknown): value is string => typeof value === 'string';
const isRecord = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null && !Array.isArray(value);

function isRow(value: unknown): value is TableRow {
  return (
    isRecord(value) &&
    isRecord(value.given) &&
    Object.values(value.given).every(isString) &&
    Array.isArray(value.probabilities) &&
    value.probabilities.every((p) => typeof p === 'number' && Number.isFinite(p))
  );
}

function isClipNode(value: unknown): value is ClipNode {
  return (
    isRecord(value) &&
    isString(value.name) &&
    (value.type === undefined || value.type === 'decision' || value.type === 'utility') &&
    Array.isArray(value.states) &&
    value.states.every(isString) &&
    (value.description === undefined || isString(value.description)) &&
    typeof value.x === 'number' &&
    Number.isFinite(value.x) &&
    typeof value.y === 'number' &&
    Number.isFinite(value.y) &&
    (value.rows === undefined || (Array.isArray(value.rows) && value.rows.every(isRow)))
  );
}

/**
 * Reads our clipboard text; null for anything else, including text over {@link MAX_CLIP_CHARS}
 * and a clip whose shape is wrong anywhere (the clipboard is untrusted input).
 */
export function parseClip(text: string | null | undefined): Clip | null {
  if (!text || text.length > MAX_CLIP_CHARS) {
    return null;
  }
  let value: unknown;
  try {
    value = JSON.parse(text);
  } catch {
    return null;
  }
  if (!isRecord(value) || value.kind !== CLIPBOARD_KIND || !Array.isArray(value.nodes) || !Array.isArray(value.edges)) {
    return null;
  }
  if (!value.nodes.every(isClipNode) || !value.edges.every((e) => isRecord(e) && isString(e.from) && isString(e.to))) {
    return null;
  }
  const names = new Set(value.nodes.map((n) => n.name));
  return names.size === value.nodes.length ? (value as unknown as Clip) : null;
}

/** A name not in {@code taken}: the name itself, else "Name_copy", "Name_copy2", ... */
function freeCopyName(name: string, taken: Set<string>): string {
  if (!taken.has(name)) {
    return name;
  }
  for (let i = 1; ; i++) {
    const candidate = i === 1 ? `${name}_copy` : `${name}_copy${i}`;
    if (!taken.has(candidate)) {
      return candidate;
    }
  }
}

/**
 * The batch that pastes {@code clip} into {@code doc}, moved by {@code offset}, and the names the
 * pasted nodes got (to select them); null when there is nothing to paste.
 */
export function pasteOps(doc: NetworkDoc, clip: Clip, offset: { x: number; y: number }, step?: string): { op: CanvasOp; names: string[] } | null {
  if (clip.nodes.length === 0) {
    return null;
  }
  const taken = new Set(doc.nodes.map((n) => n.name));
  const renamed = new Map<string, string>();
  for (const n of clip.nodes) {
    const name = freeCopyName(n.name, taken);
    taken.add(name);
    renamed.set(n.name, name);
  }
  const ops: CanvasOp[] = clip.nodes.map((n) => ({
    action: 'add_node',
    args: {
      name: renamed.get(n.name)!,
      // a utility node takes no states (#908)
      ...(n.type === 'utility' ? { type: n.type } : n.type === 'decision' ? { type: n.type, states: n.states } : { states: n.states }),
      ...(n.description ? { description: n.description } : {}),
      x: Math.round(n.x + offset.x),
      y: Math.round(n.y + offset.y),
    },
  }));
  const utility = new Set(clip.nodes.filter((n) => n.type === 'utility').map((n) => n.name));
  for (const e of clip.edges) {
    // nothing leaves a utility node
    if (renamed.has(e.from) && renamed.has(e.to) && !utility.has(e.from)) {
      ops.push({ action: 'add_edge', args: { from: renamed.get(e.from)!, to: renamed.get(e.to)! } });
    }
  }
  for (const n of clip.nodes) {
    if (n.rows) {
      ops.push({
        action: 'set_cpt',
        args: {
          node: renamed.get(n.name)!,
          rows: n.rows.map((r) => ({
            given: Object.fromEntries(Object.entries(r.given).map(([parent, state]) => [renamed.get(parent) ?? parent, state])),
            probabilities: r.probabilities,
          })),
        },
      });
    }
  }
  return { op: asOne(ops, step)!, names: clip.nodes.map((n) => renamed.get(n.name)!) };
}
