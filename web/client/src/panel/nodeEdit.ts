// The node panel's pure parts (issue #797): a draft of a chance node's table that the user types
// into, its checks, and the ops that apply a table, states or a new name. The rules mirror the
// action layer (NetworkActions.NAME_PATTERN, StructureActions.checkStates, CptLayout.SUM_TOLERANCE).

import type { NetworkDoc, NetworkNode, NodeTable } from '../protocol/types';
import { asOne, type CanvasOp } from '../canvas/graph';

/** How far a row's sum may be from 1; the action layer's CptLayout.SUM_TOLERANCE. */
export const SUM_TOLERANCE = 1e-4;

/** A node or network name: letters, digits and _, starting with a letter or _, at most 64. */
const NAME = /^[A-Za-z_][A-Za-z0-9_]{0,63}$/;

/**
 * One row of the table being edited: the parents' states, the text in each cell, and each
 * cell's exact value while it still shows a value the grid computed (from the service or from
 * Normalize). Typing in a cell clears its exact value, so the cell then means what was typed.
 * Untouched cells keep their exact value, so applying a table does not round them.
 */
export interface DraftRow {
  given: Record<string, string>;
  cells: string[];
  exact: (number | null)[];
}

/** The table as text cells, in the order the service sends its rows. */
export function draftOf(table: NodeTable): DraftRow[] {
  return table.rows.map((row) => ({ given: { ...row.given }, cells: row.probabilities.map(format), exact: [...row.probabilities] }));
}

/**
 * A probability as the grid shows it: six significant digits, no trailing zeros. Small values
 * keep their digits (1e-9, not 0), since rounding them away would hide them.
 */
export function format(p: number): string {
  return p === 0 ? '0' : String(Number(p.toPrecision(6)));
}

/** A cell's value: its exact value if it has one, else what was typed (null if not a probability). */
export function cellValue(row: DraftRow, column: number): number | null {
  return row.exact[column] ?? parseCell(row.cells[column]);
}

/** The cell's value if it is a number >= 0 (a decimal comma is fine), else null. */
function parseWeight(text: string): number | null {
  const trimmed = text.trim().replace(',', '.');
  if (trimmed === '' || !/^[0-9]*\.?[0-9]*(e-?[0-9]+)?$/i.test(trimmed)) {
    return null;
  }
  const value = Number(trimmed);
  return Number.isFinite(value) ? value : null;
}

/** The cell's value, or null if it is not a number between 0 and 1. */
export function parseCell(text: string): number | null {
  const value = parseWeight(text);
  return value !== null && value <= 1 ? value : null;
}

/** The row's sum, or null if a cell is not a probability. */
export function rowSum(row: DraftRow): number | null {
  let sum = 0;
  for (let j = 0; j < row.cells.length; j++) {
    const value = cellValue(row, j);
    if (value === null) {
      return null;
    }
    sum += value;
  }
  return sum;
}

/** True if every cell is a probability and the row sums to 1. */
export function rowOk(row: DraftRow): boolean {
  const sum = rowSum(row);
  return sum !== null && Math.abs(sum - 1) <= SUM_TOLERANCE;
}

/**
 * The row divided by its sum, so weights such as counts (1 and 3) become probabilities (0.25
 * and 0.75). Unchanged if a cell is not a number >= 0 or the sum is 0.
 */
export function normalizeRow(row: DraftRow): DraftRow {
  const weights = row.cells.map((cell, j) => row.exact[j] ?? parseWeight(cell));
  if (weights.some((w) => w === null)) {
    return row;
  }
  const sum = (weights as number[]).reduce((a, b) => a + b, 0);
  if (sum === 0) {
    return row;
  }
  const values = (weights as number[]).map((w) => w / sum);
  return { ...row, cells: values.map(format), exact: values };
}

/** The draft with one cell typed in: that cell now means its text. */
export function setCell(draft: DraftRow[], row: number, column: number, text: string): DraftRow[] {
  return draft.map((r, i) =>
    i === row
      ? { ...r, cells: r.cells.map((c, j) => (j === column ? text : c)), exact: r.exact.map((e, j) => (j === column ? null : e)) }
      : r,
  );
}

/** True if any cell's value differs from the table's. */
export function changed(draft: DraftRow[], table: NodeTable): boolean {
  return draft.some((row, i) => row.cells.some((_, j) => cellValue(row, j) !== table.rows[i]?.probabilities[j]));
}

/** Every row uniform, as the desktop's "Uniform" table function. */
export function uniformTable(draft: DraftRow[]): DraftRow[] {
  return draft.map((row) => {
    const values = row.cells.map(() => 1 / row.cells.length);
    return { ...row, cells: values.map(format), exact: values };
  });
}

/** Every row divided by its sum, as the desktop's "Normalize" table function. */
export function normalizeTable(draft: DraftRow[]): DraftRow[] {
  return draft.map(normalizeRow);
}

/**
 * The row with what it lacks to sum to 1 shared equally among its zero cells, as the desktop's
 * FillUniformTableFunction ("zeros → uniform"). Unchanged if a cell is not a probability, there
 * is no zero cell, or the other cells already sum to more than 1.
 */
export function fillZerosRow(row: DraftRow): DraftRow {
  const values = row.cells.map((_, j) => cellValue(row, j));
  if (values.some((v) => v === null)) {
    return row;
  }
  const zeros = values.filter((v) => v === 0).length;
  const rest = 1 - (values as number[]).reduce((a, b) => a + b, 0);
  if (zeros === 0 || rest < 0) {
    return row;
  }
  const filled = (values as number[]).map((v) => (v === 0 ? rest / zeros : v));
  return { ...row, cells: filled.map(format), exact: filled };
}

export function fillZerosTable(draft: DraftRow[]): DraftRow[] {
  return draft.map(fillZerosRow);
}

/**
 * A row's values as set_cpt gets them. A row with a typed cell that sums to 1 within the
 * tolerance is divided by its sum, so the service stores a row that sums to exactly 1; a row
 * the user did not type in goes exactly as it was.
 */
export function rowValues(row: DraftRow): number[] {
  const values = row.cells.map((_, j) => cellValue(row, j)!);
  if (row.exact.every((e) => e !== null)) {
    return values;
  }
  const sum = values.reduce((a, b) => a + b, 0);
  return sum > 0 && sum !== 1 ? values.map((v) => v / sum) : values;
}

/** A utility as typed (#908): any finite number, negative too; a decimal comma is fine. */
export function parseUtility(text: string): number | null {
  const trimmed = text.trim().replace(',', '.');
  if (trimmed === '' || !/^[-+]?([0-9]+\.?[0-9]*|\.[0-9]+)(e[-+]?[0-9]+)?$/i.test(trimmed)) {
    return null;
  }
  const value = Number(trimmed);
  return Number.isFinite(value) ? value : null;
}

/** A utility row's value: its exact value if untouched, else what was typed (null if not a number). */
export function utilityValue(row: DraftRow): number | null {
  return row.exact[0] ?? parseUtility(row.cells[0]);
}

/** The set_cpt op for a utility table: one value per row, no sum (#908). */
export function setUtilityOp(node: string, draft: DraftRow[]): CanvasOp {
  return { action: 'set_cpt', args: { node, rows: draft.map((r) => ({ given: r.given, probabilities: [utilityValue(r)!] })) } };
}

/** True if a cell of the utility draft differs from the table. */
export function utilityChanged(draft: DraftRow[], table: NodeTable): boolean {
  return draft.some((row, i) => utilityValue(row) !== table.rows[i]?.probabilities[0]);
}

/**
 * The set_cpt op for a draft whose rows all sum to 1, rows keyed by their parents' states.
 * Untouched cells go with their exact values, so only what was typed changes.
 */
export function setCptOp(node: string, draft: DraftRow[]): CanvasOp {
  return {
    action: 'set_cpt',
    args: { node, rows: draft.map((r) => ({ given: r.given, probabilities: rowValues(r) })) },
  };
}

/**
 * The table's columns in the desktop's layout: one column per combination of the parents'
 * states, and for each parent the header cells, where neighbours that share the same states
 * of this parent and the parents above it are merged into one cell.
 */
export function parentHeaders(parents: string[], draft: DraftRow[]): { parent: string; cells: { state: string; span: number }[] }[] {
  return parents.map((parent, k) => {
    const cells: { state: string; span: number }[] = [];
    let last = '';
    draft.forEach((row) => {
      const key = JSON.stringify(parents.slice(0, k + 1).map((p) => row.given[p]));
      if (cells.length > 0 && key === last) {
        cells[cells.length - 1].span++;
      } else {
        cells.push({ state: row.given[parent], span: 1 });
      }
      last = key;
    });
    return { parent, cells };
  });
}

/** Why a list of states would be refused, or null if it is fine. */
export type StatesProblem = 'tooFew' | 'empty' | 'invalid' | 'duplicate';

export function statesProblem(states: string[]): StatesProblem | null {
  if (states.length < 2) {
    return 'tooFew';
  }
  if (states.some((s) => s === '')) {
    return 'empty';
  }
  if (states.some((s) => s.includes('"') || s.length > 64 || s.trim() !== s)) {
    return 'invalid';
  }
  if (new Set(states).size !== states.length) {
    return 'duplicate';
  }
  return null;
}

export function setStatesOp(node: NetworkNode, states: string[]): CanvasOp {
  return { action: 'set_states', args: { name: node.name, states } };
}

/** True if {@code name} can be a node's name. */
export function validName(name: string): boolean {
  return NAME.test(name);
}

/** A node's description as the panel shows it: empty when it is just the name. */
export function descriptionOf(node: NetworkNode): string {
  return node.description === undefined || node.description === node.name ? '' : node.description;
}

/**
 * The rename_node op for a new name and description. The description goes only if it changed;
 * an emptied one becomes the new name again, which is what the desktop shows for "none".
 */
export function renameOp(node: NetworkNode, newName: string, description?: string): CanvasOp {
  const args: Record<string, unknown> = { name: node.name, new_name: newName };
  if (description !== undefined && description !== descriptionOf(node)) {
    args.description = description === '' ? newName : description;
  }
  return { action: 'rename_node', args };
}

/** A state in the list being edited: its name, and the position it had in the node (null if new). */
export interface DraftState {
  name: string;
  from: number | null;
}

export function draftStatesOf(states: string[]): DraftState[] {
  return states.map((name, i) => ({ name, from: i }));
}

/** The list with the state at {@code from} moved to {@code to}. */
export function moveState(draft: DraftState[], from: number, to: number): DraftState[] {
  if (from === to || to < 0 || to >= draft.length) {
    return draft;
  }
  const next = [...draft];
  const [moved] = next.splice(from, 1);
  next.splice(to, 0, moved);
  return next;
}

/** True if the draft keeps every state of the node but in another order (renames allowed). */
export function isReorder(draft: DraftState[], count: number): boolean {
  return draft.length === count && draft.every((s) => s.from !== null) && draft.some((s, i) => s.from !== i);
}

/**
 * The ops that apply a list of states. set_states matches states by position, so a new order
 * alone would rename states and leave the probabilities where they were. A reorder therefore
 * goes as one batch: set_states, then this node's table with its columns moved and each child's
 * table with its rows relabelled, so every probability stays with its state. Null if a table it
 * needs is not loaded. A decision child has no table to relabel; a utility child's rows are.
 */
export function statesOps(doc: NetworkDoc, node: NetworkNode, draft: DraftState[]): CanvasOp | null {
  const names = draft.map((s) => s.name);
  const set = setStatesOp(node, names);
  if (!isReorder(draft, node.states.length)) {
    return set;
  }
  const ops: CanvasOp[] = [set];
  if (node.type === 'chance') {
    if (!node.table) {
      return null;
    }
    ops.push({
      action: 'set_cpt',
      args: { node: node.name, rows: node.table.rows.map((r) => ({ given: r.given, probabilities: draft.map((s) => r.probabilities[s.from!]) })) },
    });
  }
  const renamed = new Map(draft.map((s) => [node.states[s.from!], s.name]));
  for (const childName of node.children) {
    const child = doc.nodes.find((n) => n.name === childName);
    if (child?.type === 'decision') {
      continue; // an informational arc: no table to relabel
    }
    if (!child || !child.table) {
      return null;
    }
    ops.push({
      action: 'set_cpt',
      args: {
        node: child.name,
        rows: child.table.rows.map((r) => ({ given: { ...r.given, [node.name]: renamed.get(r.given[node.name])! }, probabilities: r.probabilities })),
      },
    });
  }
  return asOne(ops);
}
