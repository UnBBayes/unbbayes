// Spreading a network's positions so the web editor's cards do not overlap (issue #1257).
//
// A file's node positions are in the desktop's units, sized for its small ovals. The web editor's
// cards (name plus one row per state) are several times larger, so a network drawn compactly on
// the desktop would stack its cards. The fix is a VIEW change: every position is scaled about the
// centre of the network by the smallest factor that clears the overlaps, so the author's
// arrangement keeps its shape. The factor is not an edit: it is not in the log or in undo, and the
// saved file keeps its own positions until the user moves a node (then the moved node is written
// back through `fromView`, the inverse of the scaling).

import type { NetworkNode } from '../protocol/types';
import type { NodeView } from './BeliefNode';

/** Space kept between two cards, in pixels. */
export const SPREAD_MARGIN = 24;
/** The largest factor tried; a network that still overlaps falls back to Auto layout. */
export const SPREAD_CAP = 4;

/** A card's centre and size, in the units of the file. */
export interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

/** A scaling about a centre. Factor 1 leaves every position as it is. */
export interface Spread {
  factor: number;
  cx: number;
  cy: number;
}

/** The identity: no spreading. */
export const NO_SPREAD: Spread = { factor: 1, cx: 0, cy: 0 };

// The card's CSS (canvas.css, tokens.css): header 28 px, 20 px per row, 3 + 5 px of padding around
// the rows, a 1 px border; at least 176 px wide. A compact pill is 32 px high. Text is estimated at
// 7.5 px a character, which is wide on purpose: the margin covers the rest.
const CHAR = 7.5;
const HEADER = 28;
const ROW = 20;
const PILL = 32;

/**
 * The size of a node's card in a view, estimated from its text and rows (the real size is known
 * only after the browser lays the card out, and tests have no layout).
 */
export function cardSize(node: Pick<NetworkNode, 'name' | 'type' | 'states'>, view: NodeView): { width: number; height: number } {
  const title = node.name.length * CHAR + 56;
  if (view === 'compact') {
    return { width: Math.max(60, title - 6), height: PILL + 2 };
  }
  const rows = node.type === 'utility' || node.type === 'continuous' ? 0 : node.states.length;
  const widest = node.states.reduce((m, s) => Math.max(m, s.length), 0);
  const rowWidth = Math.max(widest, 4) * CHAR + 46 + 66 + 12 + 12 + 12;
  return { width: Math.max(176, title, rowWidth), height: HEADER + 2 + (rows > 0 ? rows * ROW + 8 : 0) };
}

/**
 * The smallest factor (at least 1) that scales the boxes' centres apart until no two boxes come
 * within {@code margin} of each other, or null if more than {@code cap} would be needed. Two boxes
 * are clear on an axis once their centres are further apart than half the sum of their sizes plus
 * the margin; the pair needs the smaller of its two axes' factors, the network the largest of its
 * pairs'. Two boxes with the same centre can never be cleared.
 */
export function spreadFactor(boxes: Box[], margin = SPREAD_MARGIN, cap = SPREAD_CAP): number | null {
  let factor = 1;
  for (let i = 0; i < boxes.length; i++) {
    for (let j = i + 1; j < boxes.length; j++) {
      const a = boxes[i];
      const b = boxes[j];
      const dx = Math.abs(a.x - b.x);
      const dy = Math.abs(a.y - b.y);
      const needX = (a.width + b.width) / 2 + margin;
      const needY = (a.height + b.height) / 2 + margin;
      const pair = Math.min(dx > 0 ? needX / dx : Infinity, dy > 0 ? needY / dy : Infinity);
      if (!Number.isFinite(pair)) {
        return null;
      }
      factor = Math.max(factor, pair);
    }
  }
  // a hair above the exact value, so a pair exactly at the margin is clear after rounding
  factor = factor > 1 ? factor * 1.001 : 1;
  return factor > cap ? null : factor;
}

/** True if any two boxes are closer than {@code margin}. */
export function overlaps(boxes: Box[], margin = SPREAD_MARGIN): boolean {
  return spreadFactor(boxes, margin, Infinity) !== 1;
}

/**
 * The spread for a network in a view: the factor that clears its cards, about the centre of its
 * positions' bounding box; {@link NO_SPREAD} if they do not overlap; null if even the capped factor
 * leaves overlaps (the caller then lays the network out).
 */
export function spreadFor(nodes: NetworkNode[], view: NodeView): Spread | null {
  if (nodes.length < 2) {
    return NO_SPREAD;
  }
  const boxes = nodes.map((n) => ({ x: n.x, y: n.y, ...cardSize(n, view) }));
  const factor = spreadFactor(boxes);
  if (factor === null) {
    return null;
  }
  if (factor === 1) {
    return NO_SPREAD;
  }
  const xs = boxes.map((b) => b.x);
  const ys = boxes.map((b) => b.y);
  return { factor, cx: (Math.min(...xs) + Math.max(...xs)) / 2, cy: (Math.min(...ys) + Math.max(...ys)) / 2 };
}

/** A position of the file as the canvas shows it. */
export function toView(spread: Spread, p: { x: number; y: number }): { x: number; y: number } {
  return { x: spread.cx + (p.x - spread.cx) * spread.factor, y: spread.cy + (p.y - spread.cy) * spread.factor };
}

/** A position on the canvas as the file keeps it, rounded to whole pixels as move_node takes it. */
export function fromView(spread: Spread, p: { x: number; y: number }): { x: number; y: number } {
  return { x: Math.round(spread.cx + (p.x - spread.cx) / spread.factor), y: Math.round(spread.cy + (p.y - spread.cy) / spread.factor) };
}

/**
 * The spread at the cap, for a network that overlaps even then and that nobody may lay out (a
 * viewer): the cards still overlap somewhat, but less than at the file's positions.
 */
export function cappedSpread(nodes: NetworkNode[]): Spread {
  const xs = nodes.map((n) => n.x);
  const ys = nodes.map((n) => n.y);
  return { factor: SPREAD_CAP, cx: (Math.min(...xs) + Math.max(...xs)) / 2, cy: (Math.min(...ys) + Math.max(...ys)) / 2 };
}
