// Undo and redo for one tab (issue #902, design D5 in docs/design/web-editor-ux.md). The service
// refuses its own undo and redo as ops, since they would take back anyone's latest edit; so each
// tab keeps the edits it made and takes one back by sending an inverse op, a normal edit that the
// other tabs see like any other. The inverse is worked out here from the network as it was just
// before the edit: the structure is put back by the opposite action, then every table and finding
// the edit changed is set back to what it was. Undo is refused when someone else has changed one
// of the nodes the edit touched since, so it never overwrites their work.

import { folderOf } from './hierarchy';
import { applyOp } from './reducers';
import type { Finding, NetworkDoc, NetworkNode } from './types';

export interface Op {
  action: string;
  args: Record<string, unknown>;
}

type Args = Record<string, unknown>;

const str = (value: unknown): string | undefined => (typeof value === 'string' ? value : undefined);

function find(doc: NetworkDoc, name: unknown): NetworkNode | undefined {
  return typeof name === 'string' ? doc.nodes.find((n) => n.name === name) : undefined;
}

/** The set_explanation arguments that give a node the explanation it has in this document. */
function explanationArgs(node: NetworkNode): Args {
  return node.explanation
    ? { name: node.name, explanation: true, description: node.explanation.description, phrases: node.explanation.phrases }
    : { name: node.name, explanation: false };
}

/**
 * The ops that put the structure back (nodes, arcs, names, positions, states) after {@code op}
 * ran on {@code before}, in the order to send them; null if this editor can't take it back.
 * Tables and findings are put back by {@link restoreOps}.
 */
function structureBack(before: NetworkDoc, action: string, args: Args): Op[] | null {
  switch (action) {
    case 'add_node':
      return typeof args.name === 'string' ? [{ action: 'remove_node', args: { name: args.name } }] : null;
    case 'remove_node': {
      const node = find(before, args.name);
      if (!node || (node.type !== 'chance' && node.type !== 'decision' && node.type !== 'utility')) {
        return null;
      }
      // a utility node takes no states (#908); chance stays the default type
      const add: Args = node.type === 'utility' ? { name: node.name, type: 'utility', x: node.x, y: node.y } : { name: node.name, states: node.states, x: node.x, y: node.y };
      if (node.type === 'decision') {
        add.type = 'decision';
      }
      if (node.description !== undefined) {
        add.description = node.description;
      }
      return [
        { action: 'add_node', args: add },
        ...(node.explanation ? [{ action: 'set_explanation', args: explanationArgs(node) }] : []),
        // the node comes back in its folder (#969)
        ...(before.hierarchy && folderOf(before.hierarchy, node.name)?.length ? [{ action: 'set_hierarchy', args: { hierarchy: before.hierarchy } }] : []),
        ...(node.color ? [{ action: 'set_node_color', args: { name: node.name, color: node.color } }] : []),
        ...node.parents.map((p) => ({ action: 'add_edge', args: { from: p, to: node.name } })),
        ...node.children.map((c) => ({ action: 'add_edge', args: { from: node.name, to: c } })),
      ];
    }
    case 'add_edge':
      return [{ action: 'remove_edge', args: { from: args.from, to: args.to } }];
    case 'remove_edge':
      return [{ action: 'add_edge', args: { from: args.from, to: args.to } }];
    case 'move_node': {
      const node = find(before, args.name);
      return node ? [{ action: 'move_node', args: { name: node.name, x: node.x, y: node.y } }] : null;
    }
    case 'set_explanation': {
      const node = find(before, args.name);
      if (!node) {
        return null;
      }
      // making it an explanation node takes it out of its folder (#969)
      const folder = before.hierarchy && folderOf(before.hierarchy, node.name)?.length;
      return [{ action: 'set_explanation', args: explanationArgs(node) }, ...(folder ? [{ action: 'set_hierarchy', args: { hierarchy: before.hierarchy } }] : [])];
    }
    case 'set_hierarchy':
      return [{ action: 'set_hierarchy', args: { hierarchy: before.hierarchy ?? [] } }];
    case 'rename_network':
      return before.name === null ? null : [{ action: 'rename_network', args: { name: before.name } }];
    case 'set_node_color': {
      const node = find(before, args.name);
      return node ? [{ action: 'set_node_color', args: { name: node.name, color: node.color ?? null } }] : null;
    }
    case 'rename_node': {
      const node = find(before, args.name);
      const to = str(args.new_name);
      if (!node || !to) {
        return null;
      }
      const back: Args = { name: to, new_name: node.name };
      if (typeof args.description === 'string') {
        back.description = node.description ?? node.name;
      }
      return [{ action: 'rename_node', args: back }];
    }
    case 'set_states': {
      const node = find(before, args.name);
      return node ? [{ action: 'set_states', args: { name: node.name, states: node.states } }] : null;
    }
    case 'set_cpt':
    case 'set_evidence':
    case 'clear_evidence':
      // nothing structural: the tables and findings are put back below
      return [];
    case 'batch': {
      const calls = args.actions;
      if (!Array.isArray(calls)) {
        return null;
      }
      let doc = before;
      const steps: Op[][] = [];
      for (const call of calls as { action?: unknown; args?: Args }[]) {
        if (typeof call?.action !== 'string') {
          return null;
        }
        const back = structureBack(doc, call.action, call.args ?? {});
        const applied = applyOp(doc, call.action, call.args ?? {});
        if (!back || !applied.ok) {
          return null;
        }
        steps.push(back);
        doc = applied.doc;
      }
      return steps.reverse().flat();
    }
    default:
      return null;
  }
}

/**
 * The ops that set back every table and finding of {@code before}'s nodes that the edit changed;
 * null if a table it changed was not loaded before (so its values are unknown). A table that was
 * stale before and that the edit leaves alone is no reason to give up (#941 review).
 */
function restoreOps(before: NetworkDoc, after: NetworkDoc, staled: string[]): Op[] | null {
  const ops: Op[] = [];
  for (const node of before.nodes) {
    if (node.type !== 'chance' && node.type !== 'utility') {
      continue;
    }
    const now = find(after, node.name);
    const untouched = !!now && !staled.includes(node.name) && JSON.stringify(now.table?.rows ?? null) === JSON.stringify(node.table?.rows ?? null);
    if (untouched) {
      continue;
    }
    if (!node.table) {
      return null;
    }
    ops.push({ action: 'set_cpt', args: { node: node.name, rows: node.table.rows } });
  }
  return [...ops, ...findingsBack(before, after)];
}

/** The ops that set back every finding that differs between {@code before} and {@code after}. */
function findingsBack(before: NetworkDoc, after: NetworkDoc): Op[] {
  const ops: Op[] = [];
  const set: Record<string, Finding> = {};
  const clear: string[] = [];
  for (const node of before.nodes) {
    const was = before.evidence[node.name];
    const is = after.evidence[node.name];
    if (JSON.stringify(was) === JSON.stringify(is)) {
      continue;
    }
    if (was === undefined) {
      if (find(after, node.name)) {
        clear.push(node.name);
      }
    } else {
      set[node.name] = was;
    }
  }
  if (clear.length > 0) {
    ops.push({ action: 'clear_evidence', args: { nodes: clear } });
  }
  if (Object.keys(set).length > 0) {
    ops.push({ action: 'set_evidence', args: { evidence: set } });
  }
  return ops;
}

/**
 * The ops that put back what the server's way back of {@code op} leaves out (Inverses.java): the explanation, folder and
 * colour of the nodes that {@code op} removes, and the findings that went with the edit. To send after that way back, when
 * the nodes are there again.
 */
export function leftOut(before: NetworkDoc, after: NetworkDoc, op: Op): Op[] {
  const calls = op.action === 'batch' && Array.isArray(op.args.actions) ? (op.args.actions as Op[]) : [op];
  const names = new Set(calls.filter((c) => c?.action === 'remove_node').map((c) => c.args?.name));
  const removed = before.nodes.filter((n) => names.has(n.name));
  return [
    // before the folders, because only plain nodes are in them (#969)
    ...removed.filter((n) => n.explanation).map((n) => ({ action: 'set_explanation', args: explanationArgs(n) })),
    ...(removed.some((n) => folderOf(before.hierarchy, n.name)?.length) ? [{ action: 'set_hierarchy', args: { hierarchy: before.hierarchy } }] : []),
    ...removed.filter((n) => n.color).map((n) => ({ action: 'set_node_color', args: { name: n.name, color: n.color } })),
    ...findingsBack(before, after),
  ];
}

/** The op that takes {@code op} back, run right after it; null if this editor can't. */
export function inverseOf(before: NetworkDoc, op: Op, name?: string): Op | null {
  const applied = applyOp(before, op.action, op.args);
  if (!applied.ok) {
    return null;
  }
  const structure = structureBack(before, op.action, op.args);
  if (!structure) {
    return null;
  }
  // a rename moves the tables and findings with the node, and a move, an explanation, a folder or a colour touches neither
  const renames = op.action === 'rename_node' || op.action === 'move_node' || op.action === 'set_explanation' || op.action === 'set_hierarchy' || op.action === 'set_node_color' || op.action === 'rename_network';
  const restore = renames ? [] : restoreOps(before, applied.doc, applied.stale);
  if (!restore) {
    return null;
  }
  const ops = [...structure, ...restore];
  if (ops.length === 0) {
    return null;
  }
  if (ops.length === 1 && !name) {
    return ops[0];
  }
  return { action: 'batch', args: { actions: ops, ...(name ? { name } : {}) } };
}

/** A node as it is now, to tell later whether anyone changed it; "-" if there is none. */
function fingerprint(doc: NetworkDoc, name: string, withTable: boolean): string {
  const node = find(doc, name);
  if (!node) {
    return '-';
  }
  const { table, defaultTable: _flag, parents, children, ...rest } = node;
  // arcs and rows as sets: undoing a remove_node puts the arcs back at the end of the lists
  // (#941 review), which changes their order but not the network
  const rows = table?.rows
    .map((r) => JSON.stringify([Object.entries(r.given).sort(([a], [b]) => a.localeCompare(b)), r.probabilities]))
    .sort();
  return JSON.stringify([rest, [...parents].sort(), [...children].sort(), withTable ? (rows ?? null) : null, doc.evidence[name] ?? null]);
}

/** What an edit touched and how those nodes looked right after it. */
export interface Footprint {
  /** Node name to [fingerprint with the table, fingerprint without it, table known]. */
  nodes: Record<string, [string, string, boolean]>;
}

/** The nodes that differ between {@code before} and {@code after}, as they are in {@code after}. */
export function footprint(before: NetworkDoc, after: NetworkDoc): Footprint {
  const names = new Set([...before.nodes.map((n) => n.name), ...after.nodes.map((n) => n.name)]);
  const nodes: Footprint['nodes'] = {};
  for (const name of names) {
    if (fingerprint(before, name, true) !== fingerprint(after, name, true)) {
      const known = !!find(after, name)?.table;
      nodes[name] = [fingerprint(after, name, true), fingerprint(after, name, false), known];
    }
  }
  return { nodes };
}

/**
 * The first node of the footprint that someone changed since, or null if none did. A table that
 * was being read again (stale) at either time is left out of the comparison.
 */
export function changedSince(print: Footprint, now: NetworkDoc): string | null {
  for (const [name, [withTable, without, known]] of Object.entries(print.nodes)) {
    const tableNow = !!find(now, name)?.table;
    const same = known && tableNow ? fingerprint(now, name, true) === withTable : fingerprint(now, name, false) === without;
    if (!same) {
      return name;
    }
  }
  return null;
}
