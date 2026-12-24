// Whether an edit kept while its person was signed out may still be made (issue #3376, docs/design/web-sign-in-ux.md §12).
// It is stored with how everything it touches looked before it and right after it. If something looks like neither when
// the person is back, somebody else changed it since, and the edit must not replace their work.
//
// Undo asks a similar question with exact texts (undo.ts), about a network this page followed all along. Here one side is
// what the page showed and the other is what the server says weeks later: it holds tables as 32-bit numbers and lists a
// node's fields in another order. So values are compared, and numbers as closely as 32 bits hold them.

import { applyOp } from './reducers';
import type { NetworkDoc, NodeTable } from './types';

/** How something looked: null if it was not there. A node's table is apart, null while it was being read again. */
interface Look {
  is: unknown;
  table?: { rows: unknown[]; isDefault: boolean } | null;
}

/**
 * What an edit touches, each as it looked before the edit and right after it. {@code true} at the end: the edit makes the
 * server work the node's table out again, also if this page did not know the table before.
 */
export type Touched = Record<string, [Look, Look, true?]>;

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
    // relative, since a probability can be smaller than any fixed tolerance
    return Math.fround(a) === Math.fround(b) || Math.abs(a - b) <= 1e-6 * Math.max(Math.abs(a), Math.abs(b));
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
    if (applied.stale.some((name) => NODE + name === what)) {
      touched[what] = [was, is, true];
    } else if (!sameLook(was, is)) {
      touched[what] = [was, is];
    }
  }
  return { touched, after };
}

/** Whether the edit sets the node's table, makes the server work it out again, or deletes it with its node. */
function changesTable([was, is, again]: Touched[string]): boolean {
  return !!again || is.is === null || !was.table !== !is.table || !same(was.table?.rows, is.table?.rows);
}

/**
 * True if it looks now as it did before the edit. {@code unread}: the server's table is not known now, so somebody may
 * have set it; a table that only the edits made before this one left unknown is no such case.
 */
function asBefore(looks: Touched[string], now: Look, unread: boolean): boolean {
  const [was] = looks;
  if (!same(was.is, now.is)) {
    return false;
  }
  if (was.table && now.table) {
    return same(was.table.rows, now.table.rows);
  }
  if (!changesTable(looks)) {
    return true;
  }
  // nothing to compare: nobody has set the table since only if it is still the default one
  return now.table ? now.table.isDefault : !was.table && !unread;
}

/**
 * Whether it looks now as it did right after the edit. 'maybe': all the edit changed here is a table that the server
 * works out, which this page never saw; only the rest of the edit can tell.
 */
function asAfter([was, is]: Touched[string], now: Look): 'yes' | 'maybe' | 'no' {
  if (!same(is.is, now.is)) {
    return 'no';
  }
  if (is.table) {
    return now.table && same(is.table.rows, now.table.rows) ? 'yes' : 'no';
  }
  return same(was.is, is.is) ? 'maybe' : 'yes';
}

type KeptEdit = Edit & { touched?: Touched };

/** The last of the edits that touched it. */
const lastOn = (edits: KeptEdit[], what: string) => edits.slice().reverse().find((e) => e.touched?.[what])?.touched?.[what];

/**
 * The edits in rows: each edit is in the row of the one before it that left something as this one found it. Edits that
 * share nothing are apart, since the server can have one without the other when they come from two tabs.
 */
function rowsOf(edits: KeptEdit[]): KeptEdit[][] {
  let rows: KeptEdit[][] = [];
  for (const edit of edits) {
    const follows = (row: KeptEdit[]) => Object.entries(edit.touched ?? {}).some(([what, [was]]) => {
      const left = lastOn(row, what)?.[1];
      return !!left && same(left.is, was.is) && (!left.table || !was.table || same(left.table.rows, was.table.rows));
    });
    const before = rows.filter(follows);
    // a row that this edit joins to another keeps the order in which the edits were made
    const joined = [...before.flat(), edit].sort((a, b) => edits.indexOf(a) - edits.indexOf(b));
    rows = [...rows.filter((row) => !before.includes(row)), joined];
  }
  return rows;
}

/**
 * How many edits of a row the server had when the sign-in ended. It takes them in order, so it has the first few or none:
 * the number that explains how the most things look now. Things that somebody changed since fit no number.
 */
function alreadyThere(now: NetworkDoc, row: KeptEdit[]): number {
  const everything = [...new Set(row.flatMap((e) => Object.keys(e.touched ?? {})))];
  let best = { had: 0, fits: -1, against: 0 };
  for (let had = 0; had <= row.length; had++) {
    let fits = 0;
    let against = 0;
    for (const what of everything) {
      const is = look(now, what);
      const last = lastOn(row.slice(0, had), what);
      if (last) {
        const after = asAfter(last, is);
        fits += after === 'yes' ? 1 : 0;
        against += after === 'no' ? 1 : 0;
      } else {
        const next = row.slice(had).find((e) => e.touched?.[what])!.touched![what];
        const before = asBefore(next, is, is.table === null);
        fits += before ? 1 : 0;
        against += before ? 0 : 1;
      }
    }
    // Where two numbers explain it equally well, the smaller one: the edits between them cancel out or don't show, and
    // making them again ends where the person left off either way.
    if (fits > best.fits || (fits === best.fits && against < best.against)) {
      best = { had, fits, against };
    }
  }
  return best.had;
}

/**
 * What to do with each kept edit, in the order they were made. Those the server had stay there. Each of the others is
 * compared with the network after the ones before it, so a row of edits to one node goes through. An edit stored without
 * what it touches is not made, since nobody can tell.
 */
export function judge(now: NetworkDoc, edits: KeptEdit[]): Verdict[] {
  /** For an edit the server had: the ones it had of the same row, from this edit on. */
  const had = new Map<KeptEdit, KeptEdit[]>();
  for (const row of rowsOf(edits)) {
    const there = row.slice(0, alreadyThere(now, row));
    there.forEach((edit, i) => had.set(edit, there.slice(i)));
  }
  let doc = now;
  const lost = (touched: Touched): Lost => {
    // a node that only an edit of the person's own made was not deleted by anybody
    const [gone] = Object.keys(touched).filter((what) => what.startsWith(NODE) && look(doc, what).is === null
      && edits.find((e) => e.touched?.[what])!.touched![what][0].is !== null);
    return gone ? { gone: gone.slice(NODE.length) } : 'changed';
  };
  return edits.map((edit) => {
    if (!edit.touched) {
      return 'changed';
    }
    const parts = Object.entries(edit.touched);
    const later = had.get(edit);
    if (later) {
      return parts.every(([what]) => asAfter(lastOn(later, what)!, look(now, what)) !== 'no') ? 'there' : lost(edit.touched);
    }
    const after = parts.map(([what, looks]) => asAfter(looks, look(doc, what)));
    if (!after.includes('no') && (after.includes('yes') || after.length === 0)) {
      return 'there';
    }
    if (!parts.every(([what, looks], i) => after[i] === 'yes' || asBefore(looks, look(doc, what), look(now, what).table === null))) {
      return lost(edit.touched);
    }
    const applied = applyOp(doc, edit.action, edit.args);
    if (!applied.ok) {
      return 'changed';
    }
    doc = applied.doc;
    return 'make';
  });
}
