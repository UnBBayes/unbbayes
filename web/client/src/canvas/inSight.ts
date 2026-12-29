// Where the canvas has to be so that the card of the chosen node is in sight beside or above its panel (issue #3745).

/** A rectangle, in the canvas's own pixels. */
export interface Box {
  left: number;
  top: number;
  right: number;
  bottom: number;
}

/** The smallest move along one side that brings `from..to` between `start` and `end`; what is longer shows its beginning. */
function along(from: number, to: number, start: number, end: number): number {
  return from < start || to - from > end - start ? start - from : Math.min(0, end - to);
}

const into = (card: Box, room: Box) => ({ x: along(card.left, card.right, room.left, room.right), y: along(card.top, card.bottom, room.top, room.bottom) });

/** What lies over the canvas, where a card isn't in sight either. */
export interface Covers {
  /** The view switch, at the top. */
  top?: Box | null;
  /** The minimap, in the bottom right corner. */
  corner?: Box | null;
}

/**
 * The smallest move of the network that brings the whole card into the room and out from under what covers it: none if it is in
 * sight already. A card with no place there shows its top left corner.
 */
export function moveInSight(card: Box, room: Box, { top, corner }: Covers = {}): { x: number; y: number } {
  const free = ({ x, y }: { x: number; y: number }) =>
    [top, corner].every((c) => !c || card.left + x >= c.right || card.right + x <= c.left || card.top + y >= c.bottom || card.bottom + y <= c.top);
  const fits = card.right - card.left <= room.right - room.left && card.bottom - card.top <= room.bottom - room.top;
  const tops = [room.top, ...(top ? [top.bottom] : [])];
  const sides = [{}, ...(corner ? [{ right: corner.left }, { bottom: corner.top }] : [])];
  const moves = tops
    .flatMap((from) => sides.map((side) => into(card, { ...room, top: from, ...side })))
    .filter((m) => free(m) && card.right + m.x <= room.right && card.bottom + m.y <= room.bottom)
    .sort((a, b) => Math.hypot(a.x, a.y) - Math.hypot(b.x, b.y));
  if (fits && moves.length > 0) {
    return moves[0];
  }
  const corners = into(card, room);
  return free(corners) || !top ? corners : into(card, { ...room, top: top.bottom });
}
