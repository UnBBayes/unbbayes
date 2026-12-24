// Whether an edit kept while its person was signed out may still be made (issue #3376, docs/design/web-sign-in-ux.md §12).
// It is stored with how everything it touches looked before it and right after it. If something looks like neither when
// the person is back, somebody else changed it since, and the edit must not replace their work.
//
// Undo asks a similar question with exact texts (undo.ts), about a network this page followed all along. Here one side is
// what the page showed and the other is what the server says weeks later: it holds tables as 32-bit numbers and lists a
// node's fields in another order. So values are compared, and numbers with a tolerance.

import { applyOp } from './reducers';
import type { NetworkDoc, NodeTable } from './types';

/** How something looked: null if it was not there. A node's table is apart, null while it was being read again. */
interface Look {
  is: unknown;
  table?: { rows: unknown[]; isDefault: boolean } | null;
}

/** What an edit touches, each as it looked before the edit and right after it. */
export type Touched = Record<string, [Look, Look]>;

interface Edit {
  action: string;
  args: Record<string, unknown> | null;
}

const NODE = 'node:';
const NAME = 'name';
const FOLDERS = 'folders';

/** Why a kept edit is not made: somebody changed what it touches since, or deleted that node. */
export type Lost = 'changed' | { gone: string };

/** What to do with a kept edit: make it, leave it since the network has it already, or list it as not made. */
export type Verdict = 'make' | 'there' | Lost;

function tableLook(table: NodeTable | null | undefined, isDefault: boolean): Look['table'] {
  if (!table) {
    return null;
  }
  const key = (given: Record<string, string>) => JSON.stringify(Object.entries(given).sort(([a], [b]) => (a < b ? -1 : 1)));
  // rows as a set: their order follows the order of the parents
  const rows = table.rows.map((r) => [key(r.given), r.probabilities] as const).sort(([a], [b]) => (a < b ? -1 : 1));
  return { rows: rows as unknown[], isDefault };
}

function look(doc: NetworkDoc, what: string): Look {
  if (what === NAME) {
    return { is: doc.name };
  }
  if (what === FOLDERS) {
    return { is: doc.hierarchy ?? null };
  }
  const node = doc.nodes.find((n) => NODE + n.name === what);
  if (!node) {
    return { is: null };
  }
  const { table, defaultTable, parents, children, ...rest } = node;
  const is = { ...rest, parents: [...parents].sort(), children: [...children].sort(), finding: doc.evidence[node.name] ?? null };
  return table === undefined ? { is } : { is, table: tableLook(table, !!defaultTable) };
}

/** Equal but for the order of fields, fields that are undefined, and what a 32-bit number loses. */
function same(a: unknown, b: unknown): boolean {
  if (typeof a === 'number' && typeof b === 'number') {
    return Math.abs(a - b) <= 1e-6 * Math.max(1, Math.abs(a), Math.abs(b));
  }
  if (a === null || b === null || typeof a !== 'object' || typeof b !== 'object') {
    return a === b;
  }
  if (Array.isArray(a) !== Array.isArray(b)) {
    return false;
  }
  const [x, y] = [a as Record<string, unknown>, b as Record<string, unknown>];
  return [...new Set([...Object.keys(x), ...Object.keys(y)])].every((k) => same(x[k], y[k]));
}

function sameLook(a: Look, b: Look): boolean {
  return same(a.is, b.is) && same(a.table?.rows, b.table?.rows) && !a.table === !b.table;
}

function setsFolders({ action, args }: Edit): boolean {
  const inner = action === 'batch' && Array.isArray(args?.actions) ? (args.actions as Edit[]) : [];
  return action === 'set_hierarchy' || inner.some((op) => !!op && setsFolders(op));
}

/** What the edit touches in {@code doc}, and the network after it; null if this page can't tell. */
export function touchedBy(doc: NetworkDoc, edit: Edit): { touched: Touched; after: NetworkDoc } | null {
  const applied = applyOp(doc, edit.action, edit.args);
  if (!applied.ok) {
    return null;
  }
  const after = applied.doc;
  const touched: Touched = {};
  // adding, renaming or removing a node also shows in the folders, but only set_hierarchy replaces them
  const all = [...new Set([...doc.nodes, ...after.nodes].map((n) => NODE + n.name)), NAME, ...(setsFolders(edit) ? [FOLDERS] : [])];
  for (const what of all) {
    const [was, is] = [look(doc, what), look(after, what)];
    if (!sameLook(was, is)) {
      touched[what] = [was, is];
    }
  }
  return { touched, after };
}

/** True if it looks now as it did before the edit. */
function asBefore([was, is]: [Look, Look], now: Look): boolean {
  if (!same(was.is, now.is)) {
    return false;
  }
  if (was.table && now.table) {
    return same(was.table.rows, now.table.rows);
  }
  if (!was.table && !now.table) {
    return true;
  }
  // One of the two tables is not known. It doesn't matter to an edit that leaves the table alone; to one that sets it,
  // nobody has set it since only if it is still the default one.
  const leaves = !was.table === !is.table && same(was.table?.rows, is.table?.rows);
  return leaves || (!!now.table && now.table.isDefault);
}

/** True if it looks now as it did right after the edit. */
function asAfter([, is]: [Look, Look], now: Look): boolean {
  // a table unknown after the edit is one the server worked out from it, so there is nothing to compare
  return same(is.is, now.is) && (!is.table || (!!now.table && same(is.table.rows, now.table.rows)));
}

/**
 * How many of the edits the server had when the sign-in ended. It takes them in order, so it has the first few or none: the
 * number that explains how the most things look now. Things that somebody changed since fit no number.
 */
function alreadyThere(now: NetworkDoc, edits: { touched?: Touched }[]): number {
  const everything = [...new Set(edits.flatMap((e) => Object.keys(e.touched ?? {})))].map((what) => ({
    is: look(now, what),
    history: edits.map((e) => e.touched?.[what]),
  }));
  let [best, most] = [0, -1];
  for (let had = 0; had <= edits.length; had++) {
    const fits = everything.filter(({ is, history }) => {
      const last = history.slice(0, had).reverse().find((l) => l !== undefined);
      return last ? asAfter(last, is) : asBefore(history.slice(had).find((l) => l !== undefined)!, is);
    }).length;
    if (fits >= most) {
      // where two numbers explain it equally well, the edits between them cancel out: the larger one sends less
      [best, most] = [had, fits];
    }
  }
  return best;
}

/**
 * What to do with each kept edit, in the order they were made. Those the server had stay there. Each of the others is
 * compared with the network after the ones before it, so a row of edits to one node goes through. An edit stored without
 * what it touches is not made, since nobody can tell.
 */
export function judge(now: NetworkDoc, edits: (Edit & { touched?: Touched })[]): Verdict[] {
  const had = alreadyThere(now, edits);
  let doc = now;
  const lost = (touched: Touched): Lost => {
    // a node that only an edit of the person's own made was not deleted by anybody
    const [gone] = Object.keys(touched).filter((what) => what.startsWith(NODE) && look(doc, what).is === null
      && edits.find((e) => e.touched?.[what])!.touched![what][0].is !== null);
    return gone ? { gone: gone.slice(NODE.length) } : 'changed';
  };
  return edits.map((edit, i) => {
    if (!edit.touched) {
      return 'changed';
    }
    const parts = Object.entries(edit.touched).map(([what, looks]): Verdict => {
      if (i < had) {
        const last = edits.slice(i, had).reverse().find((e) => e.touched?.[what])!.touched![what];
        return asAfter(last, look(now, what)) ? 'there' : 'changed';
      }
      const is = look(doc, what);
      return asAfter(looks, is) ? 'there' : asBefore(looks, is) ? 'make' : 'changed';
    });
    if (parts.includes('changed')) {
      return lost(edit.touched);
    }
    if (!parts.includes('make')) {
      return 'there';
    }
    const applied = applyOp(doc, edit.action, edit.args);
    if (!applied.ok) {
      return 'changed';
    }
    doc = applied.doc;
    return 'make';
  });
}
