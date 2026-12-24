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
    ['a move there and back', [move('Rain', 5), { action: 'move_node', args: { name: 'Rain', x: 100, y: 80 } }], [], ['make', 'make']],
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

const act = (action: string, args: Record<string, unknown>): Op => ({ action, args });
const wetTable = (p: number) => act('set_cpt', { node: 'Wet', rows: ['yes', 'no'].map((Rain) => ({ given: { Rain }, probabilities: [p, 1 - p] })) });
const arc = act('add_edge', { from: 'Rain', to: 'Sun' });

/** The network with every table the page can't know worked out, as the server does: here as the default one. */
function served(doc: NetworkDoc): NetworkDoc {
  const given = (parents: string[]): Record<string, string>[] => parents.reduce<Record<string, string>[]>(
    (all, p) => all.flatMap((g) => doc.nodes.find((n) => n.name === p)!.states.map((s) => ({ ...g, [p]: s }))), [{}]);
  return { ...doc, nodes: doc.nodes.map((n) => (n.table === null
    ? { ...n, defaultTable: true, table: { rows: given(n.parents).map((g) => ({ given: g, probabilities: n.states.map(() => 1 / n.states.length) })), defaultTable: true } } : n)) };
}
/** Somebody else sets the node's table, whatever its size is by now. */
function setBySomebody(doc: NetworkDoc, name: string): NetworkDoc {
  return { ...doc, nodes: doc.nodes.map((n) => (n.name === name
    ? { ...n, defaultTable: false, table: { rows: n.table!.rows.map((r) => ({ ...r, probabilities: n.states.map((_s, i) => (i === 0 ? 0.77 : 0.23 / (n.states.length - 1))) })), defaultTable: false } } : n)) };
}

describe('never over somebody\'s work, and no edit lost for nothing (review of #3452)', () => {
  it.each([['more', ['yes', 'no', 'maybe']], ['other', ['a', 'b']]])('%s states, and somebody set the child\'s table', (_name, states) => {
    const states3 = act('set_states', { name: 'Rain', states });
    const now = run(garden, wetTable(0.6));
    expect(judge(now, keep(garden, act('rename_network', { name: 'Mine' }), states3))).toEqual(['make', 'changed']);
    expect(judge(now, keep(garden, states3))).toEqual(['changed']);
    expect(judge(served(run(garden, states3)), keep(garden, states3))).toEqual(['there']);
  });

  it.each([
    act('remove_node', { name: 'Sun' }), act('remove_edge', { from: 'Rain', to: 'Sun' }), act('set_states', { name: 'Sun', states: ['a', 'b', 'c'] }),
  ])('$action on a table the page did not know, and somebody set it', (edit) => {
    const withArc = served(run(garden, arc));
    const kept = keep(garden, arc, edit);
    expect(judge(setBySomebody(withArc, 'Sun'), kept)).toEqual(['there', 'changed']);
    expect(judge(withArc, kept)).toEqual(['there', 'make']);
    // the network was opened while Sun's table is still being read
    expect(judge(run(garden, arc), kept)).toEqual(['there', 'changed']);
  });

  it('states of a node whose child\'s table the page did not know', () => {
    const kept = keep(garden, arc, act('set_states', { name: 'Rain', states: ['a', 'b', 'c'] }));
    expect(judge(setBySomebody(served(run(garden, arc)), 'Sun'), kept)).toEqual(['there', 'changed']);
  });

  it('a move of a node whose table the page did not know goes through', () => {
    expect(judge(setBySomebody(served(run(garden, arc)), 'Sun'), keep(garden, arc, move('Sun', 9)))).toEqual(['there', 'make']);
  });

  it('two tabs: the server had the edits of one of them', () => {
    const [a, b] = [keep(garden, table('Rain', 0.3)), keep(garden, move('Sun', 9))];
    expect(judge(run(garden, move('Sun', 9)), [...a, ...b])).toEqual(['make', 'there']);
    // also when it had more edits of the other tab
    const more = keep(garden, move('Sun', 9), move('Wet', 9), act('rename_network', { name: 'Mine' }));
    expect(judge(run(garden, move('Sun', 9), move('Wet', 9), act('rename_network', { name: 'Mine' })), [...a, ...more])).toEqual(['make', 'there', 'there', 'there']);
  });

  it('two tabs with an edit to the same node: the one that was not made is listed', () => {
    const [a, b] = [keep(garden, move('Sun', 5)), keep(garden, table('Sun', 0.3))];
    expect(judge(run(garden, table('Sun', 0.3)), [...a, ...b])).toEqual(['changed', 'there']);
  });

  it('somebody made the second edit too', () => {
    const finding = (name: string) => act('set_evidence', { evidence: { [name]: 'yes' } });
    expect(judge(run(garden, finding('Sun')), keep(garden, finding('Rain'), finding('Sun')))).toEqual(['make', 'there']);
    // in one row: the arc joins the two nodes
    const moved = keep(garden, act('rename_node', { name: 'Rain', new_name: 'R' }), move('R', 5), move('Wet', 5));
    expect(judge(garden, moved)).toEqual(['make', 'make', 'make']);
  });

  it('an arc made and removed again, and then the table, with nobody else there', () => {
    const doc = run(garden, table('Sun', 0.4));
    expect(judge(doc, keep(doc, arc, act('remove_edge', { from: 'Rain', to: 'Sun' }), table('Sun', 0.3)))).toEqual(['make', 'make', 'make']);
  });

  it('states changed and changed back, which the server had', () => {
    const there = act('set_states', { name: 'Rain', states: ['a', 'b', 'c'] });
    const back = act('set_states', { name: 'Rain', states: ['yes', 'no'] });
    expect(judge(served(run(served(run(garden, there)), back)), keep(garden, there, back))).toEqual(['there', 'there']);
  });

  it('very small probabilities', () => {
    const small = run(garden, table('Rain', 1e-7));
    expect(judge(small, keep(small, table('Rain', 6e-7)))).toEqual(['make']);
    expect(judge(run(small, table('Rain', 9e-7)), keep(small, table('Rain', 0.3)))).toEqual(['changed']);
    expect(judge(run(small, table('Rain', Math.fround(6e-7))), keep(small, table('Rain', 6e-7)))).toEqual(['there']);
  });

  it('every pair of edits, wherever the server stopped, with and without somebody\'s table', () => {
    const pool = [
      table('Sun', 0.3), move('Sun', 9), wetTable(0.4), arc, act('remove_edge', { from: 'Rain', to: 'Wet' }), act('remove_edge', { from: 'Rain', to: 'Sun' }),
      act('set_states', { name: 'Rain', states: ['a', 'b', 'c'] }), act('set_states', { name: 'Sun', states: ['a', 'b', 'c'] }),
      act('remove_node', { name: 'Rain' }), act('remove_node', { name: 'Sun' }), act('rename_node', { name: 'Rain', new_name: 'R' }), act('rename_network', { name: 'Mine' }),
    ];
    let checked = 0;
    for (const pair of pool.flatMap((a) => pool.map((b) => [a, b]))) {
      const first = applyOp(garden, pair[0].action, pair[0].args);
      if (!first.ok || !applyOp(first.doc, pair[1].action, pair[1].args).ok) {
        continue;
      }
      const kept = keep(garden, ...pair);
      const end = run(garden, ...pair);
      for (let had = 0; had <= 2; had++) {
        const server = pair.slice(0, had).reduce((d, op) => served(run(d, op)), garden);
        const what = `${JSON.stringify(pair)}, the server had ${had}`;
        const verdicts = judge(server, kept);
        expect(verdicts.every((v) => v === 'make' || v === 'there'), `${what}: ${JSON.stringify(verdicts)}`).toBe(true);
        const rest = (doc: NetworkDoc, vs: Verdict[]) => run(doc, ...pair.filter((_op, i) => vs[i] === 'make'));
        const made = rest(server, verdicts);
        expect([made.name, made.edges, made.nodes.map((n) => [n.name, n.states, n.x])], what).toEqual([end.name, end.edges, end.nodes.map((n) => [n.name, n.states, n.x])]);
        for (const { name } of server.nodes) {
          const theirs = setBySomebody(server, name);
          const after = rest(theirs, judge(theirs, kept));
          // a renamed node keeps its table
          const node = after.nodes.find((n) => n.name === name);
          expect(node?.table?.rows[0].probabilities[0], `${what}, and somebody set ${name}'s table`).toBe(0.77);
          checked++;
        }
      }
    }
    expect(checked).toBeGreaterThan(500);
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
