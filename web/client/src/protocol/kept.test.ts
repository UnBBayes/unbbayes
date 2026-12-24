import { describe, expect, it } from 'vitest';

import steps from './fixtures/garden-steps.json';
import { judge, touchedBy, type Touched, type Verdict } from './kept';
import { applyOp } from './reducers';
import type { NetworkDoc } from './types';

type Op = { action: string; args: Record<string, unknown> };
type Kept = Op & { touched?: Touched };

/** Each step of a session recorded from the real server (reducers.test.ts): the op and the state after it. */
const recorded = (steps as unknown as { action: string; args?: Record<string, unknown>; state: NetworkDoc }[]);

const garden: NetworkDoc = {
  networkId: 'n1',
  version: 4,
  name: 'Garden',
  nodes: [
    { name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['Wet'], x: 100, y: 80, table: { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false } },
    {
      name: 'Wet', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 100, y: 240,
      table: { rows: [{ given: { Rain: 'yes' }, probabilities: [0.9, 0.1] }, { given: { Rain: 'no' }, probabilities: [0.2, 0.8] }], defaultTable: false },
    },
    { name: 'Sun', type: 'chance', states: ['yes', 'no'], parents: [], children: [], x: 300, y: 80, table: { rows: [{ given: {}, probabilities: [0.5, 0.5] }], defaultTable: true } },
  ],
  edges: [{ from: 'Rain', to: 'Wet' }],
  evidence: {},
  defaultTables: ['Sun'],
};

const table = (node: string, p: number): Op => ({ action: 'set_cpt', args: { node, rows: [{ given: {}, probabilities: [p, 1 - p] }] } });
const move = (name: string, x: number): Op => ({ action: 'move_node', args: { name, x, y: 1 } });
const run = (doc: NetworkDoc, ...ops: Op[]) => ops.reduce((d, op) => {
  const applied = applyOp(d, op.action, op.args);
  expect(applied.ok).toBe(true);
  return applied.doc;
}, doc);

/** The edits as they are kept: each with what it touches. They pass through the storage's JSON. */
function keep(doc: NetworkDoc, ...ops: Op[]): Kept[] {
  let now = doc;
  const kept = ops.map((op) => {
    const step = touchedBy(now, op)!;
    now = step.after;
    return { ...op, touched: step.touched };
  });
  return JSON.parse(JSON.stringify(kept)) as Kept[];
}

describe('what happens to the edits kept while signed out (#3376)', () => {
  const both = [table('Rain', 0.3), table('Rain', 0.4)];
  const cases: [string, Op[], Op[], Verdict[]][] = [
    ['nothing changed', [table('Rain', 0.3)], [], ['make']],
    ['somebody set the same table', [table('Rain', 0.3)], [table('Rain', 0.6)], ['changed']],
    ['somebody changed another node', [table('Rain', 0.3)], [table('Sun', 0.6), move('Wet', 9)], ['make']],
    ['two edits to one table', both, [], ['make', 'make']],
    ['two edits to one table that somebody set', both, [table('Rain', 0.6)], ['changed', 'changed']],
    ['the server has the edit', [table('Rain', 0.3)], [table('Rain', 0.3)], ['there']],
    ['the server has the first of two', both, [both[0]], ['there', 'make']],
    ['the server has both', both, both, ['there', 'there']],
    ['a node added, used and removed', [
      { action: 'add_node', args: { name: 'B', states: ['x', 'y'] } }, { action: 'add_edge', args: { from: 'B', to: 'Sun' } }, { action: 'remove_edge', args: { from: 'B', to: 'Sun' } }, move('Sun', 7),
    ], [], ['make', 'make', 'make', 'make']],
    ['a move there and back', [move('Rain', 5), { action: 'move_node', args: { name: 'Rain', x: 100, y: 80 } }], [], ['there', 'there']],
    ['the node is gone', [move('Rain', 5)], [{ action: 'remove_node', args: { name: 'Rain' } }], [{ gone: 'Rain' }]],
    ['somebody added a node of that name', [{ action: 'add_node', args: { name: 'B', states: ['x', 'y'] } }], [{ action: 'add_node', args: { name: 'B', states: ['p', 'q'] } }], ['changed']],
    ['an edit that needs one that is not made', [{ action: 'rename_node', args: { name: 'Rain', new_name: 'R' } }, move('R', 5), move('Sun', 5)], [table('Rain', 0.6)], ['changed', 'changed', 'make']],
    ['somebody renamed the network', [{ action: 'rename_network', args: { name: 'Mine' } }], [{ action: 'rename_network', args: { name: 'Theirs' } }], ['changed']],
    ['somebody made other folders', [{ action: 'set_hierarchy', args: { hierarchy: [{ folder: 'A', items: ['Rain'] }] } }], [{ action: 'set_hierarchy', args: { hierarchy: [{ folder: 'B', items: ['Sun'] }] } }], ['changed']],
    ['a new node and somebody\'s folders', [{ action: 'add_node', args: { name: 'B', states: ['x', 'y'] } }], [{ action: 'set_hierarchy', args: { hierarchy: [{ folder: 'F', items: ['Sun'] }] } }], ['make']],
    ['an edit that changed nothing, and somebody set the table', [table('Rain', 0.2)], [table('Rain', 0.6)], ['there']],
  ];
  it.each(cases)('%s', (_name, mine, theirs, verdicts) => {
    expect(judge(run(garden, ...theirs), keep(garden, ...mine))).toEqual(verdicts);
  });

  it('is careful with a table it did not know', () => {
    // the new arc makes the server work Sun's table out, so the page does not know it when it sets it
    const arc: Op = { action: 'add_edge', args: { from: 'Rain', to: 'Sun' } };
    const rows = (p: number) => ['yes', 'no'].map((Rain) => ({ given: { Rain }, probabilities: [p, 1 - p] }));
    const kept = keep(garden, arc, { action: 'set_cpt', args: { node: 'Sun', rows: rows(0.3) } });
    const withArc = (p: number, defaultTable: boolean): NetworkDoc => {
      const doc = run(garden, arc);
      return { ...doc, nodes: doc.nodes.map((n) => (n.name === 'Sun' ? { ...n, defaultTable, table: { rows: rows(p), defaultTable } } : n)) };
    };
    expect(judge(garden, kept)).toEqual(['make', 'make']);
    expect(judge(withArc(0.5, true), kept)).toEqual(['there', 'make']);
    expect(judge(withArc(0.6, false), kept)).toEqual(['there', 'changed']);
    expect(judge(withArc(0.3, false), kept)).toEqual(['there', 'there']);
  });

  it('does not make an edit stored without what it touches', () => {
    expect(judge(garden, [move('Rain', 5)])).toEqual(['changed']);
    expect(touchedBy(garden, move('Nobody', 5))).toBeNull();
  });

  it('takes the numbers a server stores with 32 bits for the same', () => {
    const rounded = (doc: NetworkDoc) => JSON.parse(JSON.stringify(doc), (_k, v) => (typeof v === 'number' ? Math.fround(v) : v)) as NetworkDoc;
    const mine = keep(garden, table('Rain', 0.123456789));
    expect(judge(rounded(garden), mine)).toEqual(['make']);
    expect(judge(rounded(run(garden, table('Rain', 0.123456789))), mine)).toEqual(['there']);
    expect(judge(run(garden, table('Rain', 0.1234)), mine)).toEqual(['changed']);
  });
});

describe('against states recorded from the real server', () => {
  it.each(recorded.slice(2).map((step, i) => [i + 2, step.action] as const))('step %i: %s', (i) => {
    const { action, args = {}, state } = recorded[i];
    const before = recorded[i - 1].state;
    const [kept] = keep(before, { action, args });
    const changes = Object.keys(kept.touched!).length > 0;
    expect(judge(before, [kept])).toEqual([changes ? 'make' : 'there']);
    expect(judge(state, [kept])).toEqual(['there']);
  });

  it('knows a whole session again, wherever the server stopped', () => {
    const all = recorded.slice(2);
    let doc = recorded[1].state;
    const kept: Kept[] = all.map(({ action, args = {} }) => {
      const step = touchedBy(doc, { action, args })!;
      doc = step.after;
      return { action, args, touched: step.touched };
    });
    for (let had = 0; had <= all.length; had++) {
      const now = recorded[had + 1].state;
      const verdicts = judge(now, kept);
      expect(verdicts, `after ${had} edits`).not.toContain('changed');
      // and making the ones it asks for ends where the person left off
      const end = run(now, ...kept.filter((_e, i) => verdicts[i] === 'make'));
      expect(end.nodes.map((n) => [n.name, n.states, n.x, n.y]), `after ${had} edits`).toEqual(doc.nodes.map((n) => [n.name, n.states, n.x, n.y]));
      expect(end.edges).toEqual(doc.edges);
    }
  });
});
