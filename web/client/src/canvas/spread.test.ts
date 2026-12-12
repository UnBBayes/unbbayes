import { SPREAD_CAP, SPREAD_MARGIN, cardSize, cappedSpread, fromView, overlaps, spreadFactor, spreadFor, toView, type Box } from './spread';
import type { NetworkNode } from '../protocol/types';

const node = (name: string, x: number, y: number, states = ['yes', 'no']): NetworkNode =>
  ({ name, type: 'chance', states, parents: [], children: [], x, y, table: { rows: [], defaultTable: true } }) as NetworkNode;

/** The nodes' cards at the spread's positions. */
function placed(nodes: NetworkNode[], view: 'beliefs' | 'compact', spread: ReturnType<typeof spreadFor>): Box[] {
  return nodes.map((n) => {
    const p = spread ? toView(spread, n) : n;
    return { ...p, ...cardSize(n, view) };
  });
}

// the Sprinkler example as the desktop draws it: four small ovals close together
const sprinkler = [node('Cloudy', 150, 50), node('Sprinkler', 100, 120), node('Rain', 200, 120), node('Wet', 150, 190)];

describe('spread', () => {
  it('leaves a network whose cards do not overlap alone', () => {
    const far = [node('A', 100, 80), node('B', 500, 80), node('C', 100, 400)];
    expect(spreadFor(far, 'beliefs')).toEqual({ factor: 1, cx: 0, cy: 0 });
    expect(spreadFactor(placed(far, 'beliefs', null))).toBe(1);
  });

  it('spreads the Sprinkler network until no two cards overlap, in both views', () => {
    for (const view of ['beliefs', 'compact'] as const) {
      expect(overlaps(placed(sprinkler, view, null))).toBe(true); // at the desktop's positions
      const spread = spreadFor(sprinkler, view);
      expect(spread).not.toBeNull();
      expect(overlaps(placed(sprinkler, view, spread), SPREAD_MARGIN - 1)).toBe(false);
    }
  });

  it('uses the smallest factor: a little less overlaps again', () => {
    const spread = spreadFor(sprinkler, 'beliefs');
    expect(spread).not.toBeNull();
    expect(spread!.factor).toBeGreaterThan(1);
    expect(spread!.factor).toBeLessThanOrEqual(SPREAD_CAP);
    const tighter = { ...spread!, factor: spread!.factor * 0.97 };
    expect(overlaps(placed(sprinkler, 'beliefs', tighter), SPREAD_MARGIN)).toBe(true);
  });

  it('keeps the shape: the order of x and of y does not change', () => {
    const spread = spreadFor(sprinkler, 'beliefs')!;
    const order = (values: number[]) => values.map((v, i) => values.filter((w) => w < v).length + i / 100);
    const before = sprinkler.map((n) => n.x);
    const after = sprinkler.map((n) => toView(spread, n).x);
    expect(order(after).map(Math.floor)).toEqual(order(before).map(Math.floor));
    const beforeY = sprinkler.map((n) => n.y);
    const afterY = sprinkler.map((n) => toView(spread, n).y);
    expect(order(afterY).map(Math.floor)).toEqual(order(beforeY).map(Math.floor));
    // and it scales about the centre of the positions' bounding box, which stays where it is
    expect(spread.cx).toBe(150);
    expect(spread.cy).toBe(120);
    expect(toView(spread, { x: 150, y: 120 })).toEqual({ x: 150, y: 120 });
  });

  it('gives back the file position from a canvas position', () => {
    const spread = spreadFor(sprinkler, 'beliefs')!;
    for (const n of sprinkler) {
      expect(fromView(spread, toView(spread, n))).toEqual({ x: n.x, y: n.y });
    }
  });

  it('gives up (null) when the cap is not enough, as with two nodes at one point', () => {
    expect(spreadFor([node('A', 10, 10), node('B', 10, 10)], 'beliefs')).toBeNull();
    expect(spreadFor([node('A', 10, 10), node('B', 14, 12)], 'beliefs')).toBeNull();
    expect(cappedSpread([node('A', 0, 0), node('B', 100, 50)])).toEqual({ factor: SPREAD_CAP, cx: 50, cy: 25 });
  });

  it('sizes a card by its rows in beliefs and as a pill in compact', () => {
    expect(cardSize(node('A', 0, 0, ['a', 'b', 'c', 'd']), 'beliefs').height).toBeGreaterThan(cardSize(node('A', 0, 0), 'beliefs').height);
    expect(cardSize(node('A', 0, 0, ['a', 'b', 'c', 'd']), 'compact').height).toBe(cardSize(node('A', 0, 0), 'compact').height);
    expect(cardSize(node('A_long_name_here', 0, 0), 'compact').width).toBeGreaterThan(cardSize(node('A', 0, 0), 'compact').width);
  });

  it('leaves one node, or none, alone', () => {
    expect(spreadFor([], 'beliefs')?.factor).toBe(1);
    expect(spreadFor([node('A', 1, 1)], 'beliefs')?.factor).toBe(1);
  });
});
