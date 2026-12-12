import { describe, expect, it } from 'vitest';

import { folderOf, folderPaths, moveTo, normalize, parsePath, renameIn, without } from './hierarchy';
import type { HierarchyItem, NetworkDoc } from './types';

const doc: NetworkDoc = {
  networkId: 'n1',
  version: 1,
  name: 'X',
  nodes: [
    { name: 'A', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
    { name: 'B', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
    { name: 'C', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0, explanation: { description: '', phrases: [] } },
    { name: 'D', type: 'decision', states: ['go', 'stay'], parents: [], children: [], x: 0, y: 0 },
  ],
  edges: [],
  evidence: {},
  defaultTables: [],
};
const tree: HierarchyItem[] = [{ folder: 'P', items: ['A', { folder: 'Q', items: [] }] }];

describe('hierarchy helpers (#969)', () => {
  it('shows what the service shows: no empty folders, the other members at the end, nothing without folders', () => {
    expect(normalize(doc, tree)).toEqual([{ folder: 'P', items: ['A'] }, 'B']);
    expect(normalize(doc, ['A', 'B'])).toBeUndefined();
    expect(normalize(doc, [{ folder: 'P', items: ['C', 'D'] }])).toBeUndefined(); // not members
  });

  it('finds, moves, renames and drops nodes', () => {
    expect(folderOf(tree, 'A')).toEqual(['P']);
    expect(folderOf(tree, 'B')).toBeNull();
    expect(folderPaths(tree)).toEqual([['P'], ['P', 'Q']]);
    expect(moveTo(tree, 'B', ['P', 'Q'])).toEqual([{ folder: 'P', items: ['A', { folder: 'Q', items: ['B'] }] }]);
    expect(moveTo(tree, 'A', ['New'])).toEqual([{ folder: 'P', items: [{ folder: 'Q', items: [] }] }, { folder: 'New', items: ['A'] }]);
    expect(moveTo(tree, 'A', [])).toEqual([{ folder: 'P', items: [{ folder: 'Q', items: [] }] }, 'A']);
    expect(renameIn(tree, 'A', 'Z')).toEqual([{ folder: 'P', items: ['Z', { folder: 'Q', items: [] }] }]);
    expect(without(tree, 'A')).toEqual([{ folder: 'P', items: [{ folder: 'Q', items: [] }] }]);
    expect(parsePath(' Patient / Body /  ')).toEqual(['Patient', 'Body']);
  });
});
