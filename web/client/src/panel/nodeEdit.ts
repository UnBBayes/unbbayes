// The node panel's pure parts (issue #797): a draft of a chance node's table that the user types
// into, its checks, and the ops that apply a table, states or a new name. The rules mirror the
// action layer (NetworkActions.NAME_PATTERN, StructureActions.checkStates, CptLayout.SUM_TOLERANCE).

import type { NetworkNode, NodeTable } from '../protocol/types';
import type { CanvasOp } from '../canvas/graph';

/** How far a row's sum may be from 1; the action layer's CptLayout.SUM_TOLERANCE. */
export const SUM_TOLERANCE = 1e-4;

/** A node or network name: letters, digits and _, starting with a letter or _, at most 64. */
const NAME = /^[A-Za-z_][A-Za-z0-9_]{0,63}$/;

/** One row of the table being edited: the parents' states and the text in each cell. */
export interface DraftRow {
  given: Record<string, string>;
  cells: string[];
}

/** The table as text cells, in the order the service sends its rows. */
export function draftOf(table: NodeTable): DraftRow[] {
  return table.rows.map((row) => ({ given: { ...row.given }, cells: row.probabilities.map(format) }));
}

/** A probability as the grid shows it: at most 6 decimals, no trailing zeros. */
export function format(p: number): string {
  return String(Number(p.toFixed(6)));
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
  for (const cell of row.cells) {
    const value = parseCell(cell);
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
  const weights = row.cells.map(parseWeight);
  if (weights.some((w) => w === null)) {
    return row;
  }
  const sum = (weights as number[]).reduce((a, b) => a + b, 0);
  if (sum === 0) {
    return row;
  }
  return { ...row, cells: (weights as number[]).map((w) => format(w / sum)) };
}

/** The draft with one cell changed. */
export function setCell(draft: DraftRow[], row: number, column: number, text: string): DraftRow[] {
  return draft.map((r, i) => (i === row ? { ...r, cells: r.cells.map((c, j) => (j === column ? text : c)) } : r));
}

/** True if the draft differs from the table by more than the six-decimal rounding of format(). */
export function changed(draft: DraftRow[], table: NodeTable): boolean {
  return draft.some((row, i) =>
    row.cells.some((cell, j) => {
      const value = parseCell(cell);
      const was = table.rows[i]?.probabilities[j];
      return value === null || was === undefined || Math.abs(value - was) > 5e-7;
    }),
  );
}

/**
 * The set_cpt op for a draft whose rows all sum to 1. Rows go by their parents' states, and
 * `normalize` takes off the rounding left by six decimals (within the tolerance, nothing else).
 */
export function setCptOp(node: string, draft: DraftRow[]): CanvasOp {
  return {
    action: 'set_cpt',
    args: { node, rows: draft.map((r) => ({ given: r.given, probabilities: r.cells.map((c) => parseCell(c)!) })), normalize: true },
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
