// The node panel's pure parts (issue #797): a draft of a chance node's table that the user types
// into, its checks, and the ops that apply a table, states or a new name. The rules mirror the
// action layer (NetworkActions.NAME_PATTERN, StructureActions.checkStates, CptLayout.SUM_TOLERANCE).

import type { NetworkNode, NodeTable } from '../protocol/types';
import type { CanvasOp } from '../canvas/graph';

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

/**
 * The set_cpt op for a draft whose rows all sum to 1, rows keyed by their parents' states.
 * Untouched cells go with their exact values, so only what was typed changes.
 */
export function setCptOp(node: string, draft: DraftRow[]): CanvasOp {
  return {
    action: 'set_cpt',
    args: { node, rows: draft.map((r) => ({ given: r.given, probabilities: r.cells.map((_, j) => cellValue(r, j)!) })) },
  };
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

export function renameOp(node: NetworkNode, newName: string): CanvasOp {
  return { action: 'rename_node', args: { name: node.name, new_name: newName } };
}
