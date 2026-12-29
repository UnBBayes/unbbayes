import { act } from '@testing-library/react';

import { connectedStore } from '../test/fakeSocket';
import { applyOp } from './reducers';
import type { NetworkDoc } from './types';
import { changedSince, footprint, inverseOf, leftOut, type Op } from './undo';

// Rain -> WetGrass, with a finding on WetGrass
const garden: NetworkDoc = {
  networkId: 'n1',
  version: 4,
  name: 'Garden',
  nodes: [
    {
      name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['WetGrass'], x: 100, y: 80, description: 'Rain today',
      table: { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false },
    },
    {
      name: 'WetGrass', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 100, y: 240,
      table: {
        rows: [
          { given: { Rain: 'yes' }, probabilities: [0.9, 0.1] },
          { given: { Rain: 'no' }, probabilities: [0.2, 0.8] },
        ],
        defaultTable: false,
      },
    },
  ],
  edges: [{ from: 'Rain', to: 'WetGrass' }],
  evidence: { WetGrass: 'wet' },
  defaultTables: [],
};

/** What the network looks like once {@code ops} ran in order. */
function run(doc: NetworkDoc, ...ops: Op[]): NetworkDoc {
  return ops.reduce((d, op) => {
    const applied = applyOp(d, op.action, op.args);
    expect(applied.ok).toBe(true);
    return applied.doc;
  }, doc);
}

/** The network without what the reducers alone can't know (default flags, stale markers). */
function shape(doc: NetworkDoc) {
  return {
    nodes: doc.nodes
      .map(({ defaultTable: _d, table, ...n }) => ({ ...n, parents: [...n.parents].sort(), children: [...n.children].sort(), rows: table?.rows }))
      .sort((a, b) => a.name.localeCompare(b.name)),
    edges: [...doc.edges].sort((a, b) => `${a.from}${a.to}`.localeCompare(`${b.from}${b.to}`)),
    evidence: doc.evidence,
  };
}

describe('inverseOf', () => {
  const edits: [string, Op][] = [
    ['add_node', { action: 'add_node', args: { name: 'Sun', states: ['up', 'down'], x: 300, y: 80 } }],
    ['remove_node', { action: 'remove_node', args: { name: 'Rain' } }],
    ['add_edge', { action: 'batch', args: { actions: [{ action: 'add_node', args: { name: 'Sun', states: ['up', 'down'], x: 1, y: 1 } }, { action: 'add_edge', args: { from: 'Sun', to: 'WetGrass' } }] } }],
    ['remove_edge', { action: 'remove_edge', args: { from: 'Rain', to: 'WetGrass' } }],
    ['move_node', { action: 'move_node', args: { name: 'Rain', x: 5, y: 6 } }],
    ['rename_node', { action: 'rename_node', args: { name: 'Rain', new_name: 'Storm', description: 'A storm' } }],
    ['set_states (resize)', { action: 'set_states', args: { name: 'Rain', states: ['yes', 'no', 'maybe'] } }],
    ['set_states (rename)', { action: 'set_states', args: { name: 'WetGrass', states: ['soaked', 'dry'] } }],
    ['set_cpt', { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] } }],
    ['set_evidence', { action: 'set_evidence', args: { evidence: { Rain: 'no', WetGrass: 'dry' } } }],
    ['clear_evidence', { action: 'clear_evidence', args: {} }],
    ['set_explanation', { action: 'set_explanation', args: { name: 'Rain', explanation: true, description: 'Why', phrases: [{ node: 'WetGrass', type: 'trigger', phrase: 'Wet grass' }] } }],
  ];

  it.each(edits)('takes back %s', (_name, op) => {
    const inverse = inverseOf(garden, op);
    expect(inverse).not.toBeNull();
    const after = run(garden, op);
    expect(shape(after)).not.toEqual(shape(garden));
    // tables a resize made stale come back from the inverse's set_cpt
    expect(shape(run(after, inverse!))).toEqual(shape(garden));
  });

  it('takes back removing a decision or a utility node, with its type and table (#908)', () => {
    const id: NetworkDoc = {
      ...garden,
      nodes: [
        { name: 'Go', type: 'decision', states: ['yes', 'no'], parents: [], children: ['Pay'], x: 0, y: 0 },
        { name: 'Pay', type: 'utility', states: ['Utility'], parents: ['Go'], children: [], x: 0, y: 100, table: { rows: [{ given: { Go: 'yes' }, probabilities: [10] }, { given: { Go: 'no' }, probabilities: [-2] }], defaultTable: false } },
      ],
      edges: [{ from: 'Go', to: 'Pay' }],
      evidence: {},
      defaultTables: [],
    };
    for (const name of ['Go', 'Pay']) {
      const op: Op = { action: 'remove_node', args: { name } };
      const inverse = inverseOf(id, op);
      expect(inverse, name).not.toBeNull();
      expect(shape(run(run(id, op), inverse!))).toEqual(shape(id));
    }
  });

  it('puts back the finding of a removed node', () => {
    const inverse = inverseOf(garden, { action: 'remove_node', args: { name: 'WetGrass' } })!;
    const actions = (inverse.args.actions as Op[]).map((a) => a.action);
    expect(actions).toEqual(['add_node', 'add_edge', 'set_cpt', 'set_evidence']);
  });

  it('takes back an explanation, and puts it back with a removed node (#970)', () => {
    const explained = run(garden, { action: 'set_explanation', args: { name: 'Rain', explanation: true, description: 'Why', phrases: [{ node: 'WetGrass', type: 'necessary', phrase: 'Wet' }] } });
    expect(inverseOf(explained, { action: 'set_explanation', args: { name: 'Rain', explanation: false } })).toEqual({
      action: 'set_explanation',
      args: { name: 'Rain', explanation: true, description: 'Why', phrases: [{ node: 'WetGrass', type: 'necessary', phrase: 'Wet' }] },
    });
    const remove: Op = { action: 'remove_node', args: { name: 'Rain' } };
    const inverse = inverseOf(explained, remove)!;
    expect((inverse.args.actions as Op[]).map((a) => a.action)).toContain('set_explanation');
    expect(shape(run(run(explained, remove), inverse))).toEqual(shape(explained));
  });

  it('takes back a hierarchy, and puts a removed node or an explanation node back in its folder (#969)', () => {
    const grouped = run(garden, { action: 'set_hierarchy', args: { hierarchy: [{ folder: 'Weather', items: ['Rain'] }] } });
    expect(inverseOf(grouped, { action: 'set_hierarchy', args: { hierarchy: [] } })).toEqual({
      action: 'set_hierarchy',
      args: { hierarchy: [{ folder: 'Weather', items: ['Rain'] }, 'WetGrass'] },
    });
    expect(inverseOf(garden, { action: 'set_hierarchy', args: { hierarchy: [{ folder: 'W', items: ['Rain'] }] } })).toEqual({ action: 'set_hierarchy', args: { hierarchy: [] } });
    for (const op of [
      { action: 'remove_node', args: { name: 'Rain' } },
      { action: 'set_explanation', args: { name: 'Rain', explanation: true } },
    ]) {
      const inverse = inverseOf(grouped, op)!;
      expect(shape(run(run(grouped, op), inverse)), op.action).toEqual(shape(grouped));
      expect(run(run(grouped, op), inverse).hierarchy, op.action).toEqual(grouped.hierarchy);
    }
  });

  it('takes back a move with one move_node', () => {
    expect(inverseOf(garden, { action: 'move_node', args: { name: 'Rain', x: 5, y: 6 } })).toEqual({ action: 'move_node', args: { name: 'Rain', x: 100, y: 80 } });
  });

  it('takes a rename of the network back to the name it had (#1262)', () => {
    expect(inverseOf(garden, { action: 'rename_network', args: { name: 'Jardim' } })).toEqual({
      action: 'rename_network',
      args: { name: garden.name },
    });
    // a network that has no name yet has nothing to go back to
    expect(inverseOf({ ...garden, name: null }, { action: 'rename_network', args: { name: 'Jardim' } })).toBeNull();
  });

  it('takes back a colour, to the default when there was none (#964)', () => {
    expect(inverseOf(garden, { action: 'set_node_color', args: { name: 'Rain', color: '#336699' } })).toEqual({
      action: 'set_node_color',
      args: { name: 'Rain', color: null },
    });
    const coloured = { ...garden, nodes: [{ ...garden.nodes[0], color: '#112233' }, garden.nodes[1]] };
    expect(inverseOf(coloured, { action: 'set_node_color', args: { name: 'Rain' } })).toEqual({
      action: 'set_node_color',
      args: { name: 'Rain', color: '#112233' },
    });
    // a removed node gets its colour back
    const inverse = inverseOf(coloured, { action: 'remove_node', args: { name: 'Rain' } })!;
    expect((inverse.args.actions as Op[])[1]).toEqual({ action: 'set_node_color', args: { name: 'Rain', color: '#112233' } });
  });

  it('gives up on what it cannot take back', () => {
    expect(inverseOf(garden, { action: 'compile', args: {} })).toBeNull();
    expect(inverseOf(garden, { action: 'remove_node', args: { name: 'Nope' } })).toBeNull();
    // a table it never saw can't be put back
    const stale = { ...garden, nodes: [{ ...garden.nodes[0], table: null }, garden.nodes[1]] };
    expect(inverseOf(stale, { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] } })).toBeNull();
  });
});

describe('footprint', () => {
  it('notices a change by someone else to a node the edit touched, and nothing else', () => {
    const op = { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] } };
    const after = run(garden, op);
    const print = footprint(garden, after);
    expect(Object.keys(print.nodes)).toEqual(['Rain']);
    expect(changedSince(print, after)).toBeNull();
    expect(changedSince(print, run(after, { action: 'move_node', args: { name: 'WetGrass', x: 1, y: 1 } }))).toBeNull();
    expect(changedSince(print, run(after, { action: 'set_evidence', args: { evidence: { Rain: 'yes' } } }))).toBe('Rain');
  });

  it('leaves out a table that is being read again', () => {
    const op = { action: 'set_states', args: { name: 'WetGrass', states: ['soaked', 'dry'] } };
    const after = run(garden, op);
    expect(after.nodes[1].table).toBeNull(); // stale until read again
    const print = footprint(garden, after);
    const read = { ...after, nodes: [after.nodes[0], { ...after.nodes[1], table: garden.nodes[1].table }] };
    expect(changedSince(print, read)).toBeNull();
  });
});

describe('NetworkStore undo and redo', () => {
  function setup() {
    const { store, socket, join } = connectedStore();
    join(garden);
    const sent = () => socket().ops().map((o) => ({ action: o.action, args: o.args }));
    return { store, socket, sent };
  }

  it('sends the inverse as a normal edit, and redo sends the edit again', () => {
    const { store, socket, sent } = setup();
    void store.edit('move_node', { name: 'Rain', x: 5, y: 6 });
    expect(store.history).toMatchObject({ undo: 1, redo: 0 });
    socket().answer('accepted', socket().ops()[0], 5);

    act(() => expect(store.undo()).toBeNull());
    expect(sent()[1]).toEqual({ action: 'move_node', args: { name: 'Rain', x: 100, y: 80 } });
    expect(store.view()!.nodes[0].x).toBe(100);
    expect(store.history).toMatchObject({ undo: 0, redo: 1 });
    socket().answer('accepted', socket().ops()[1], 6);

    act(() => expect(store.redo()).toBeNull());
    expect(sent()[2]).toEqual({ action: 'move_node', args: { name: 'Rain', x: 5, y: 6 } });
    expect(store.history).toMatchObject({ undo: 1, redo: 0 });
  });

  it('undoes with the inverse the server sent, for the four actions that return one (#1395)', () => {
    const { store, socket, sent } = setup();
    void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] });
    const serverInverse = { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.25, 0.75] }] } };
    socket().answer('accepted', socket().ops()[0], 5, { result: { ok: true, action: 'set_cpt', inverse: serverInverse } });
    act(() => expect(store.undo()).toBeNull());
    expect(sent()[1]).toEqual(serverInverse);
    // redo sends the original edit again, and that answer's inverse is the next undo's
    socket().answer('accepted', socket().ops()[1], 6);
    act(() => expect(store.redo()).toBeNull());
    expect(sent()[2].action).toBe('set_cpt');
    const second = { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.1, 0.9] }] } };
    socket().answer('accepted', socket().ops()[2], 7, { result: { ok: true, action: 'set_cpt', inverse: second } });
    act(() => expect(store.undo()).toBeNull());
    expect(sent()[3]).toEqual(second);
  });

  it('keeps its own inverse when the server sent none, or for an action that does not return one', () => {
    const { store, socket, sent } = setup();
    void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] });
    socket().answer('accepted', socket().ops()[0], 5, { result: { ok: true, action: 'set_cpt' } });
    act(() => expect(store.undo()).toBeNull());
    expect(sent()[1]).toEqual({ action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.2, 0.8] }] } });
    socket().answer('accepted', socket().ops()[1], 6);

    void store.edit('move_node', { name: 'Rain', x: 5, y: 6 });
    socket().answer('accepted', socket().ops()[2], 7, { result: { ok: true, action: 'move_node', inverse: { action: 'add_edge', args: {} } } });
    act(() => expect(store.undo()).toBeNull());
    expect(sent()[3].action).toBe('move_node');
  });

  it('undoes in reverse order and a new edit clears redo', () => {
    const { store, socket, sent } = setup();
    void store.edit('move_node', { name: 'Rain', x: 5, y: 6 });
    void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] });
    socket().ops().forEach((op, i) => socket().answer('accepted', op, 5 + i));
    act(() => void store.undo());
    expect(sent()[2]).toEqual({ action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.2, 0.8] }] } });
    expect(store.history).toMatchObject({ undo: 1, redo: 1 });
    void store.edit('move_node', { name: 'WetGrass', x: 1, y: 1 });
    expect(store.history).toMatchObject({ undo: 2, redo: 0 });
    expect(store.redo()).toEqual({ kind: 'nothing' });
  });

  it('refuses to undo over another author\'s change to the same node', () => {
    const { store, socket, sent } = setup();
    void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] });
    socket().answer('accepted', socket().ops()[0], 5);
    socket().push({ type: 'op', networkId: 'n1', version: 6, author: 'bob', clientOpId: 'b1', action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.3, 0.7] }] } });
    let problem: unknown;
    act(() => {
      problem = store.undo();
    });
    expect(problem).toEqual({ kind: 'changed', node: 'Rain' });
    expect(sent()).toHaveLength(1);
    expect(store.history).toMatchObject({ undo: 0, redo: 0 });
  });

  it('still undoes when someone else changed only other nodes', () => {
    const { store, socket, sent } = setup();
    void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] });
    socket().answer('accepted', socket().ops()[0], 5);
    socket().push({ type: 'op', networkId: 'n1', version: 6, author: 'bob', clientOpId: 'b1', action: 'move_node', args: { name: 'WetGrass', x: 0, y: 0 } });
    act(() => expect(store.undo()).toBeNull());
    expect(sent()[1].action).toBe('set_cpt');
  });

  it('forgets an edit the service refused', () => {
    const { store, socket } = setup();
    void store.edit('add_node', { name: 'Sun', states: ['up', 'down'] });
    socket().answer('rejected', socket().ops()[0], 4, { error: { code: 'too_large', message: 'too many nodes', hint: null } });
    expect(store.history).toMatchObject({ undo: 0, redo: 0 });
  });

  it('keeps undoing the latest edit while an unrelated table is being read again (#941 review)', () => {
    const { store, socket, sent } = setup();
    // WetGrass's table goes stale until get_cpt answers
    void store.edit('set_states', { name: 'Rain', states: ['yes', 'no', 'maybe'] });
    void store.edit('set_evidence', { evidence: { Rain: 'yes' } });
    socket().ops().forEach((op, i) => socket().answer('accepted', op, 5 + i));
    expect(store.view()!.nodes[1].table).toBeNull();
    expect(store.history).toMatchObject({ undo: 2 });
    act(() => expect(store.undo()).toBeNull());
    // the finding just set is what comes back, not the states
    expect(sent()[sent().length - 1]).toEqual({ action: 'clear_evidence', args: { nodes: ['Rain'] } });
  });

  it('empties the undo stack, and says so, once the server has made an edit it cannot take back', () => {
    const { store, socket } = setup();
    void store.edit('move_node', { name: 'Rain', x: 5, y: 6 });
    // the table it would overwrite is not known, so this set_cpt has no inverse
    void store.edit('set_states', { name: 'WetGrass', states: ['a', 'b', 'c'] });
    socket().ops().forEach((op, i) => socket().answer('accepted', op, 5 + i));
    void store.edit('set_cpt', { node: 'WetGrass', rows: [{ given: { Rain: 'yes' }, probabilities: [0.2, 0.3, 0.5] }, { given: { Rain: 'no' }, probabilities: [0.2, 0.3, 0.5] }] });
    expect(store.history).toMatchObject({ undoReady: false, resets: 0 });
    socket().answer('accepted', socket().ops().at(-1)!, 7);
    expect(store.history).toMatchObject({ undo: 0, resets: 1 });
  });

  describe('an edit without a way back (#3742)', () => {
    // nobody has read WetGrass's table yet, so the page can't put it back; Rain is in a folder
    const unread: NetworkDoc = {
      ...garden,
      nodes: [garden.nodes[0], { ...garden.nodes[1], table: null }, { ...garden.nodes[0], name: 'Sun', children: [], x: 400 }],
      evidence: {},
      hierarchy: [{ folder: 'Weather', items: ['Rain'] }, 'WetGrass', 'Sun'],
    };
    const A = { name: 'Sun', x: 1, y: 1 };
    const C = { name: 'Sun', x: 2, y: 2 };
    const back = {
      action: 'batch',
      args: { actions: [{ action: 'add_node', args: { name: 'Rain', states: ['yes', 'no'], x: 100, y: 80 } }, { action: 'add_edge', args: { from: 'Rain', to: 'WetGrass' } }] },
    };
    const refusal = { error: { code: 'unsupported_node', message: 'no', hint: null } };

    function made() {
      const { store, socket, join } = connectedStore();
      join(unread);
      let version = 4;
      const edits = () => socket().ops().filter((o) => o.action !== 'get_cpt');
      const accept = (i: number, extra: Record<string, unknown> = {}) => socket().answer('accepted', edits()[i], ++version, extra);
      const refuse = (i: number) => socket().answer('rejected', edits()[i], version, refusal);
      const b = () => act(() => void store.edit('remove_node', { name: 'Rain' }));
      const move = (args: Record<string, unknown>) => act(() => void store.edit('move_node', args));
      const undo = () => {
        let problem: unknown;
        act(() => {
          problem = store.undo();
        });
        return problem;
      };
      move(A);
      accept(0);
      return { store, socket, edits, accept, refuse, b, move, undo };
    }

    it('stops undo until the answer, also with a later edit; refused, only it goes', () => {
      const { store, edits, accept, refuse, b, move, undo } = made();
      b();
      expect(store.history).toMatchObject({ undoReady: false, resets: 0 });
      expect(undo()).toEqual({ kind: 'pending' });
      move(C);
      expect(store.history).toMatchObject({ undoReady: false });
      expect(undo()).toEqual({ kind: 'pending' });
      expect(edits()).toHaveLength(3);
      refuse(1);
      accept(2);
      expect(store.history).toMatchObject({ undo: 2, redo: 0, undoReady: true, resets: 0 });
      expect(undo()).toBeNull();
      expect(edits()[3].args).toEqual(A);
      accept(3);
      expect(undo()).toBeNull();
      expect(edits()[4].args).toEqual({ name: 'Sun', x: 400, y: 80 });
    });

    it('made without a way back, takes the steps before it along and leaves the later one', () => {
      const { store, edits, accept, b, move, undo } = made();
      b();
      move(C);
      expect(store.history.resets).toBe(0);
      accept(1);
      expect(store.history).toMatchObject({ undo: 1, resets: 1 });
      accept(2);
      expect(undo()).toBeNull();
      expect(edits()[3].args).toEqual(A);
      accept(3);
      expect(undo()).toEqual({ kind: 'nothing' });
    });

    it('is a normal step with the way back of the server, and the node returns to its folder', () => {
      const { store, edits, accept, b, undo } = made();
      b();
      accept(1, { result: { ok: true, action: 'remove_node', inverse: back } });
      expect(store.history).toMatchObject({ undo: 2, undoReady: true, resets: 0 });
      expect(undo()).toBeNull();
      expect((edits()[2].args as { actions: Op[] }).actions).toEqual([...back.args.actions, { action: 'set_hierarchy', args: { hierarchy: unread.hierarchy } }]);
      expect(store.view()!.hierarchy).toEqual(unread.hierarchy);
      accept(2);
      expect(undo()).toBeNull();
      expect(edits()[3].args).toEqual({ name: 'Sun', x: 400, y: 80 });
    });

    it('takes the way back of the server for a delete of several nodes too', () => {
      const { store, edits, accept, undo } = made();
      const actions = ['Rain', 'WetGrass'].map((name) => ({ action: 'remove_node', args: { name } }));
      act(() => void store.edit('batch', { actions }));
      accept(1, { result: { ok: true, action: 'batch', inverse: back } });
      expect(store.history).toMatchObject({ undo: 2, resets: 0 });
      expect(undo()).toBeNull();
      expect((edits()[2].args as { actions: Op[] }).actions.at(-1)).toEqual({ action: 'set_hierarchy', args: { hierarchy: unread.hierarchy } });
    });

    it('stops undo in the same way when redo makes it again', () => {
      const { store, accept, refuse, b, undo } = made();
      b();
      accept(1, { result: { ok: true, action: 'remove_node', inverse: { action: 'add_node', args: { name: 'Rain', states: ['yes', 'no'], x: 100, y: 80 } } } });
      undo();
      accept(2);
      expect(store.history).toMatchObject({ undo: 1, redo: 1 });
      act(() => void store.redo());
      expect(store.history).toMatchObject({ undoReady: false, resets: 0 });
      expect(undo()).toEqual({ kind: 'pending' });
      refuse(3);
      expect(store.history).toMatchObject({ undo: 1, undoReady: true, resets: 0 });
    });

    it('starts undo again when its answer was lost with the connection, but it was made', () => {
      const { store, socket, edits, b } = made();
      b();
      const { clientOpId } = edits()[1];
      socket().push({ type: 'op', networkId: 'n1', version: 6, author: 'ana', clientOpId, action: 'remove_node', args: { name: 'Rain' } });
      expect(store.pending).toEqual([]);
      expect(store.history).toMatchObject({ undo: 0, resets: 1 });
    });

    it.each(['with', 'without'])('gives redo back what it had when the last edit, one %s a way back, is refused', (kind) => {
      const { store, edits, accept, refuse, b, move, undo } = made();
      undo();
      accept(1);
      expect(store.history).toMatchObject({ undo: 0, redo: 1 });
      if (kind === 'with') {
        move(C);
      } else {
        b();
      }
      expect(store.history).toMatchObject({ redo: 0 });
      refuse(2);
      expect(store.history).toMatchObject({ undo: 0, redo: 1, redoReady: true, resets: 0 });
      act(() => expect(store.redo()).toBeNull());
      expect(edits()[3].args).toEqual(A);
    });

    it('leaves redo empty when something was edited after the refused edit', () => {
      const { store, accept, refuse, b, move, undo } = made();
      undo();
      accept(1);
      b();
      move(C);
      refuse(2);
      expect(store.history).toMatchObject({ redo: 0 });
      accept(3);
      expect(store.history).toMatchObject({ undo: 1, redo: 0 });
    });

    it('remembers no folder for a node that is in none', () => {
      const op = { action: 'remove_node', args: { name: 'Sun' } };
      expect(leftOut(unread, run(unread, op), op)).toEqual([]);
    });
  });

  describe("what the server's way back leaves out (#3742)", () => {
    // Sun is an explanation node, so it is in no folder; Rain is in one
    const phrases = [{ node: 'Rain', type: 'trigger' as const, phrase: 'a shower' }];
    const read: NetworkDoc = {
      ...garden,
      nodes: [{ ...garden.nodes[0], color: '#00ff00' }, garden.nodes[1], { ...garden.nodes[0], name: 'Sun', children: [], x: 400, color: '#ff0000', explanation: { description: 'Sunny', phrases } }],
      evidence: { Rain: { likelihood: [0.8, 0.2] }, Sun: 'yes', WetGrass: 'wet' },
      hierarchy: [{ folder: 'Weather', items: ['Rain'] }, 'WetGrass'],
    };
    const unread: NetworkDoc = { ...read, nodes: read.nodes.map((n) => ({ ...n, table: null })) };
    const add = (name: string, x: number): Op => ({ action: 'add_node', args: { name, states: ['yes', 'no'], x, y: 80, description: 'Rain today' } });
    const rain = [add('Rain', 100), { action: 'add_edge', args: { from: 'Rain', to: 'WetGrass' } }];
    const sun = [add('Sun', 400)];
    const remove = (name: string): Op => ({ action: 'remove_node', args: { name } });
    const both: Op = { action: 'batch', args: { actions: [remove('Rain'), remove('Sun')] } };

    it.each<[string, NetworkDoc, Op, Op[]]>([
      ['a node, its table read', read, remove('Sun'), sun],
      ['a node, its table not read', unread, remove('Sun'), sun],
      ['a node in a folder, its tables read', read, remove('Rain'), rain],
      ['a node in a folder, its tables not read', unread, remove('Rain'), rain],
      ['several nodes, their tables read', read, both, [...sun, ...rain]],
      ['several nodes, their tables not read', unread, both, [...sun, ...rain]],
    ])('comes back with undo, redo and undo again: %s', (_what, doc, op, actions) => {
      const { store, socket, join } = connectedStore();
      join(doc);
      let version = 4;
      const accept = (extra = {}) => socket().answer('accepted', socket().ops().filter((o) => o.action !== 'get_cpt').at(-1)!, ++version, extra);
      const made = { result: { ok: true, action: op.action, inverse: { action: 'batch', args: { actions } } } };
      const now = () => {
        const { nodes, evidence, hierarchy } = store.view()!;
        const looks = nodes.map(({ name, color, explanation }) => ({ name, color, explanation })).sort((a, b) => a.name.localeCompare(b.name));
        return { looks, evidence, hierarchy };
      };
      const before = now();
      act(() => void store.edit(op.action, op.args));
      expect(now()).not.toEqual(before);
      accept(made);
      act(() => expect(store.undo()).toBeNull());
      accept();
      expect(now()).toEqual(before);
      act(() => expect(store.redo()).toBeNull());
      expect(now()).not.toEqual(before);
      accept(made);
      expect(store.history).toMatchObject({ undo: 1, redo: 0, resets: 0 });
      act(() => expect(store.undo()).toBeNull());
      accept();
      expect(now()).toEqual(before);
    });

    it.each([
      ['colour', { action: 'set_node_color', args: { name: 'Sun', color: '#ff0000' } }],
      ['explanation', { action: 'set_explanation', args: { name: 'Sun', explanation: true, description: 'Sunny', phrases } }],
      ['finding', { action: 'set_evidence', args: { evidence: { Sun: 'yes' } } }],
    ])('has the %s of a deleted node', (_what, op) => {
      expect(leftOut(unread, run(unread, remove('Sun')), remove('Sun'))).toContainEqual(op);
    });

    it('has the finding that a change of states drops', () => {
      const op = { action: 'set_states', args: { name: 'Sun', states: ['up', 'down'] } };
      expect(leftOut(read, run(read, op), op)).toEqual([{ action: 'set_evidence', args: { evidence: { Sun: 'yes' } } }]);
    });
  });

  it('does not count a different arc order after undoing a remove_node as someone else\'s change (#941 review)', () => {
    // Rain -> Wet <- Sun, every table known
    const two: NetworkDoc = {
      ...garden,
      nodes: [
        { ...garden.nodes[0], children: ['Wet'] },
        { name: 'Sun', type: 'chance', states: ['up', 'down'], parents: [], children: ['Wet'], x: 300, y: 80, table: { rows: [{ given: {}, probabilities: [0.5, 0.5] }], defaultTable: false } },
        {
          name: 'Wet', type: 'chance', states: ['w', 'd'], parents: ['Rain', 'Sun'], children: [], x: 200, y: 240,
          table: {
            rows: [
              { given: { Rain: 'yes', Sun: 'up' }, probabilities: [0.9, 0.1] },
              { given: { Rain: 'yes', Sun: 'down' }, probabilities: [0.8, 0.2] },
              { given: { Rain: 'no', Sun: 'up' }, probabilities: [0.3, 0.7] },
              { given: { Rain: 'no', Sun: 'down' }, probabilities: [0.1, 0.9] },
            ],
            defaultTable: false,
          },
        },
      ],
      edges: [{ from: 'Rain', to: 'Wet' }, { from: 'Sun', to: 'Wet' }],
      evidence: {},
    };
    const { store, socket, join } = connectedStore();
    join(two);
    let version = 4;
    const answer = () => socket().answer('accepted', socket().ops()[socket().ops().length - 1], ++version);
    void store.edit('set_evidence', { evidence: { Wet: 'w' } });
    answer();
    void store.edit('remove_node', { name: 'Rain' });
    answer();
    act(() => expect(store.undo()).toBeNull());
    answer();
    expect(store.view()!.nodes.find((n) => n.name === 'Wet')!.parents).toEqual(['Sun', 'Rain']);
    act(() => expect(store.undo()).toBeNull());
    expect(socket().ops()[socket().ops().length - 1]).toMatchObject({ action: 'clear_evidence', args: { nodes: ['Wet'] } });
  });

  it('waits for an edit\'s answer before undoing it, so a refused edit is never taken back (#941 review)', () => {
    const { store, socket, sent } = setup();
    void store.edit('add_node', { name: 'Sun', states: ['up', 'down'] });
    expect(store.history).toMatchObject({ undo: 1, undoReady: false });
    expect(store.undo()).toEqual({ kind: 'pending' });
    expect(sent()).toHaveLength(1);
    socket().answer('rejected', socket().ops()[0], 4, { error: { code: 'duplicate_name', message: 'there is already a node named Sun', hint: null } });
    expect(store.history).toMatchObject({ undo: 0, redo: 0 });
    expect(store.undo()).toEqual({ kind: 'nothing' });
    expect(sent()).toHaveLength(1);
  });
});
