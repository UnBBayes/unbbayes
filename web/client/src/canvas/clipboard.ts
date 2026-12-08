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

/**
 * What copying these nodes puts on the clipboard; null when none of them can be copied. Only
 * chance nodes are copied for now: add_node makes no other kind yet (#908).
 */
export function copyNodes(doc: NetworkDoc, names: string[]): Clip | null {
  const chosen = new Set(names);
  const nodes = doc.nodes.filter((n) => chosen.has(n.name) && n.type === 'chance');
  if (nodes.length === 0) {
    return null;
  }
  const copied = new Set(nodes.map((n) => n.name));
  return {
    kind: CLIPBOARD_KIND,
    nodes: nodes.map((n) => {
      const clip: ClipNode = { name: n.name, states: [...n.states], x: n.x, y: n.y };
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

/** Reads our clipboard text; null for anything else. */
export function parseClip(text: string | null | undefined): Clip | null {
  if (!text) {
    return null;
  }
  try {
    const value = JSON.parse(text) as Partial<Clip>;
    if (value?.kind !== CLIPBOARD_KIND || !Array.isArray(value.nodes) || !Array.isArray(value.edges)) {
      return null;
    }
    const ok = value.nodes.every(
      (n) => typeof n?.name === 'string' && Array.isArray(n.states) && n.states.every((s) => typeof s === 'string') && Number.isFinite(n.x) && Number.isFinite(n.y),
    );
    return ok ? (value as Clip) : null;
  } catch {
    return null;
  }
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
      states: n.states,
      ...(n.description ? { description: n.description } : {}),
      x: Math.round(n.x + offset.x),
      y: Math.round(n.y + offset.y),
    },
  }));
  for (const e of clip.edges) {
    if (renamed.has(e.from) && renamed.has(e.to)) {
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
