import { describe, expect, it } from 'vitest';

import { treeRows, type JunctionTreeData } from './junctionTree';

describe('junction tree rows (#965)', () => {
  it('nests each clique under the one it shares a separator with', () => {
    const data: JunctionTreeData = {
      log: '',
      logTruncated: false,
      cliques: [
        { index: 0, nodes: ['A', 'B'], entries: 4 },
        { index: 1, nodes: ['B', 'C'], entries: 4 },
        { index: 2, nodes: ['C', 'D'], entries: 4 },
        { index: 3, nodes: ['E'], entries: 2 },
      ],
      separators: [
        { from: 1, to: 2, nodes: ['C'], entries: 2 },
        { from: 0, to: 1, nodes: ['B'], entries: 2 },
      ],
    };
    const rows = treeRows(data);
    expect(rows.map((r) => [r.clique.index, r.depth, r.separator?.nodes ?? null])).toEqual([
      [0, 0, null],
      [1, 1, ['B']],
      [2, 2, ['C']],
      [3, 0, null],
    ]);
  });
});
