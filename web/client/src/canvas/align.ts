// Align and distribute a selection (issue #964), like drawing tools do: one batch of move_node
// ops, so the whole change is one undo step. Positions on the canvas are node centres.

import type { NetworkDoc } from '../protocol/types';
import type { CanvasOp } from './graph';
import { moveOps } from './graph';

export type Arrangement =
  | 'left'
  | 'center'
  | 'right'
  | 'top'
  | 'middle'
  | 'bottom'
  | 'distributeHorizontally'
  | 'distributeVertically';

export const ALIGNMENTS: Arrangement[] = ['left', 'center', 'right', 'top', 'middle', 'bottom'];
export const DISTRIBUTIONS: Arrangement[] = ['distributeHorizontally', 'distributeVertically'];

/** A selected node: its centre and, once the canvas has measured it, its size (else 0). */
export interface Box {
  id: string;
  x: number;
  y: number;
  width: number;
  height: number;
}

/** How many nodes an arrangement needs: two to align, three to distribute. */
export function minimumFor(arrangement: Arrangement): number {
  return DISTRIBUTIONS.includes(arrangement) ? 3 : 2;
}

/** The new centres of the boxes; boxes that do not move keep their position. */
export function arrange(boxes: Box[], arrangement: Arrangement): { id: string; position: { x: number; y: number } }[] {
  const at = (b: Box, x: number, y: number) => ({ id: b.id, position: { x, y } });
  if (boxes.length < minimumFor(arrangement)) {
    return boxes.map((b) => at(b, b.x, b.y));
  }
  const left = Math.min(...boxes.map((b) => b.x - b.width / 2));
  const right = Math.max(...boxes.map((b) => b.x + b.width / 2));
  const top = Math.min(...boxes.map((b) => b.y - b.height / 2));
  const bottom = Math.max(...boxes.map((b) => b.y + b.height / 2));
  switch (arrangement) {
    case 'left':
      return boxes.map((b) => at(b, left + b.width / 2, b.y));
    case 'right':
      return boxes.map((b) => at(b, right - b.width / 2, b.y));
    case 'center':
      return boxes.map((b) => at(b, (left + right) / 2, b.y));
    case 'top':
      return boxes.map((b) => at(b, b.x, top + b.height / 2));
    case 'bottom':
      return boxes.map((b) => at(b, b.x, bottom - b.height / 2));
    case 'middle':
      return boxes.map((b) => at(b, b.x, (top + bottom) / 2));
    case 'distributeHorizontally':
      return spread(boxes, 'x');
    case 'distributeVertically':
      return spread(boxes, 'y');
  }
}

/**
 * Keeps the first and last box (by centre along the axis) where they are and spaces the others
 * so the gaps between neighbours are equal; ties keep the selection order.
 */
function spread(boxes: Box[], axis: 'x' | 'y'): { id: string; position: { x: number; y: number } }[] {
  const size = (b: Box) => (axis === 'x' ? b.width : b.height);
  const sorted = boxes.map((b, i) => ({ b, i })).sort((p, q) => p.b[axis] - q.b[axis] || p.i - q.i).map((p) => p.b);
  const first = sorted[0];
  const last = sorted[sorted.length - 1];
  const start = first[axis] - size(first) / 2;
  const end = last[axis] + size(last) / 2;
  const total = sorted.reduce((sum, b) => sum + size(b), 0);
  const gap = (end - start - total) / (sorted.length - 1);
  let edge = start;
  const placed = new Map<string, number>();
  for (const b of sorted) {
    placed.set(b.id, edge + size(b) / 2);
    edge += size(b) + gap;
  }
  return boxes.map((b) => {
    const c = placed.get(b.id) ?? b[axis];
    return { id: b.id, position: axis === 'x' ? { x: c, y: b.y } : { x: b.x, y: c } };
  });
}

/** The move_node ops for an arrangement (rounded; nodes already in place send nothing). */
export function arrangeOps(doc: NetworkDoc, boxes: Box[], arrangement: Arrangement): CanvasOp[] {
  return moveOps(doc, arrange(boxes, arrangement));
}
