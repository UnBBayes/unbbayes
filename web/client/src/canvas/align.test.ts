import { describe, expect, it } from 'vitest';

import type { NetworkDoc } from '../protocol/types';
import { arrange, arrangeOps, type Box } from './align';

const box = (id: string, x: number, y: number, width = 0, height = 0): Box => ({ id, x, y, width, height });
const centres = (r: ReturnType<typeof arrange>) => Object.fromEntries(r.map((p) => [p.id, [p.position.x, p.position.y]]));

describe('arrange (#964)', () => {
  // centres; a is 100 wide and 40 tall, b 60 x 80, c 20 x 20
  const boxes = [box('a', 100, 100, 100, 40), box('b', 300, 50, 60, 80), box('c', 200, 300, 20, 20)];

  it('aligns edges and centres', () => {
    // left edge = 50 (a), right edge = 330 (b), top = 10 (b), bottom = 310 (c)
    expect(centres(arrange(boxes, 'left'))).toEqual({ a: [100, 100], b: [80, 50], c: [60, 300] });
    expect(centres(arrange(boxes, 'right'))).toEqual({ a: [280, 100], b: [300, 50], c: [320, 300] });
    expect(centres(arrange(boxes, 'center'))).toEqual({ a: [190, 100], b: [190, 50], c: [190, 300] });
    expect(centres(arrange(boxes, 'top'))).toEqual({ a: [100, 30], b: [300, 50], c: [200, 20] });
    expect(centres(arrange(boxes, 'bottom'))).toEqual({ a: [100, 290], b: [300, 270], c: [200, 300] });
    expect(centres(arrange(boxes, 'middle'))).toEqual({ a: [100, 160], b: [300, 160], c: [200, 160] });
  });

  it('distributes with equal gaps, keeping the outer nodes', () => {
    // x: a spans 50-150, c 190-210, b 270-330; total 180 of 280, so gaps of 50
    expect(centres(arrange(boxes, 'distributeHorizontally'))).toEqual({ a: [100, 100], b: [300, 50], c: [210, 300] });
    // y: b spans 10-90, a 80-120, c 290-310; total 140 of 300, so gaps of 80
    expect(centres(arrange(boxes, 'distributeVertically'))).toEqual({ a: [100, 190], b: [300, 50], c: [200, 300] });
  });

  it('spaces centres evenly before the canvas has measured the nodes', () => {
    const r = arrange([box('a', 0, 0), box('b', 10, 0), box('c', 90, 0), box('d', 30, 0)], 'distributeHorizontally');
    expect(centres(r)).toEqual({ a: [0, 0], b: [30, 0], c: [90, 0], d: [60, 0] });
  });

  it('needs two nodes to align and three to distribute', () => {
    expect(centres(arrange([box('a', 1, 2)], 'left'))).toEqual({ a: [1, 2] });
    const two = [box('a', 0, 0), box('b', 50, 9)];
    expect(centres(arrange(two, 'distributeHorizontally'))).toEqual({ a: [0, 0], b: [50, 9] });
  });

  it('sends rounded moves for the nodes that change only', () => {
    const table = { rows: [], defaultTable: true };
    const doc = {
      nodes: [
        { name: 'a', type: 'chance', states: [], parents: [], children: [], x: 0, y: 0, table },
        { name: 'b', type: 'chance', states: [], parents: [], children: [], x: 33, y: 7, table },
      ],
    } as unknown as NetworkDoc;
    expect(arrangeOps(doc, [box('a', 0, 0), box('b', 33, 7)], 'middle')).toEqual([
      { action: 'move_node', args: { name: 'a', x: 0, y: 4 } },
      { action: 'move_node', args: { name: 'b', x: 33, y: 4 } },
    ]);
  });
});
