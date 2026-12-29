// What a continuous node forbids is said by the page itself (#3742): nothing is sent, nothing leaves the canvas, and undo
// still takes back the change from before.
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import type { ReactFlowProps } from '@xyflow/react';
import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { messagesFor } from '../i18n';
import type { NetworkDoc } from '../protocol/types';
import { connectedStore } from '../test/fakeSocket';
import { Canvas } from './Canvas';

/** What the canvas gave React Flow last: jsdom measures nothing, so arcs are neither drawn nor clicked there. */
let flow: ReactFlowProps;
vi.mock('@xyflow/react', async (original) => {
  const real = await original<typeof import('@xyflow/react')>();
  return {
    ...real,
    ReactFlow: (props: ReactFlowProps) => {
      flow = props;
      return <real.ReactFlow {...props} />;
    },
  };
});

const table = { rows: [{ given: {}, probabilities: [0.5, 0.5] }], defaultTable: false };
// C -> X, and Z next to them
const hybrid: NetworkDoc = {
  networkId: 'n1', version: 3, name: 'Hybrid',
  nodes: [
    { name: 'C', type: 'chance', states: ['a', 'b'], parents: [], children: ['X'], x: 100, y: 80, table },
    { name: 'X', type: 'continuous', readOnly: true, states: [], parents: ['C'], children: [], x: 100, y: 240, distribution: { kind: 'normal', discreteParents: ['C'], continuousParents: [], functions: [] } },
    { name: 'Z', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 400, y: 80, table },
  ],
  edges: [{ from: 'C', to: 'X' }], evidence: {}, defaultTables: [],
};

const says = {
  en: {
    node: 'Nothing was deleted: X is a continuous node, and this page only shows those. You can delete it in the UnBBayes desktop app.',
    parent: 'Nothing was deleted: C is a parent of X, a continuous node, and this page only shows those. You can delete it in the UnBBayes desktop app.',
    arc: 'Nothing was deleted: the arc from C to X belongs to a continuous node, and this page only shows those. You can delete it in the UnBBayes desktop app.',
    draw: 'No arc was added: X is a continuous node, and this page only shows those. You can add it in the UnBBayes desktop app.',
    states: "The states weren't changed: C is a parent of X, a continuous node, and this page only shows those. You can change them in the UnBBayes desktop app.",
  },
  pt: {
    node: 'Nada foi removido: X é um nó contínuo, e esta página só mostra esses nós. Você pode removê-lo no aplicativo UnBBayes para computador.',
    parent: 'Nada foi removido: C é pai de X, um nó contínuo, e esta página só mostra esses nós. Você pode removê-lo no aplicativo UnBBayes para computador.',
    arc: 'Nada foi removido: o arco de C para X pertence a um nó contínuo, e esta página só mostra esses nós. Você pode removê-lo no aplicativo UnBBayes para computador.',
    draw: 'Nenhum arco foi criado: X é um nó contínuo, e esta página só mostra esses nós. Você pode criá-lo no aplicativo UnBBayes para computador.',
    states: 'Os estados não foram alterados: C é pai de X, um nó contínuo, e esta página só mostra esses nós. Você pode alterá-los no aplicativo UnBBayes para computador.',
  },
};

beforeAll(() => {
  globalThis.ResizeObserver = class { observe() {} unobserve() {} disconnect() {} } as unknown as typeof ResizeObserver;
  globalThis.DOMMatrixReadOnly = class { m22 = 1; } as unknown as typeof DOMMatrixReadOnly;
});
beforeEach(() => localStorage.setItem('unbbayes.leftPanel', 'closed'));

describe.each(['en', 'pt'] as const)('what a continuous node forbids (#3742), in %s', (locale) => {
  const words = messagesFor(locale);

  /** Opens the network, with one change made and another one taken back, so that undo and redo both have a step. */
  function open(maxMessage?: number) {
    const { store, socket, join } = connectedStore();
    render(<Canvas store={store} messages={words} />);
    join(hybrid);
    if (maxMessage) {
      socket().push({ type: 'ready', networkId: 'n1', version: 3, maxMessage });
    }
    act(() => void store.edit('move_node', { name: 'Z', x: 1, y: 1 }));
    socket().answer('accepted', socket().ops()[0], 4);
    act(() => void store.edit('move_node', { name: 'Z', x: 2, y: 2 }));
    socket().answer('accepted', socket().ops()[1], 5);
    act(() => void store.undo());
    socket().answer('accepted', socket().ops()[2], 6);
    const shown = store.view();
    return {
      store,
      /** The sentence is there, and nothing else happened. */
      check: (text: string) => {
        expect(screen.getByText(text).closest('[role="alert"]')).toBeTruthy();
        expect(socket().ops()).toHaveLength(3);
        expect(store.view()).toBe(shown);
        expect(screen.queryByRole('alertdialog')).toBeNull();
        for (const name of ['C', 'X', 'Z']) {
          expect(screen.getByTestId(`node-${name}`)).toBeTruthy();
        }
        expect(store.history).toMatchObject({ undo: 1, redo: 1, undoReady: true, redoReady: true, resets: 0 });
        fireEvent.click(screen.getAllByRole('button', { name: words.undo })[0]);
        expect(socket().ops().at(-1)).toMatchObject({ action: 'move_node', args: { name: 'Z', x: 400, y: 80 } });
      },
    };
  }
  const select = (name: string) => fireEvent.click(screen.getByTestId(`node-${name}`).querySelector('.belief-title')!);
  const selected = (name: string) => screen.getByTestId(`node-${name}`).className.includes('selected');
  const pressDelete = async () => {
    await act(async () => void fireEvent.keyDown(document.body, { key: 'Delete', code: 'Delete' }));
    await act(async () => void fireEvent.keyUp(document.body, { key: 'Delete', code: 'Delete' }));
  };
  function cut(): string {
    let text = '';
    const event = new Event('cut', { bubbles: true, cancelable: true });
    Object.defineProperty(event, 'clipboardData', { value: { setData: (_: string, value: string) => (text = value) } });
    act(() => void window.dispatchEvent(event));
    return text;
  }

  it('says it for a continuous node, and deletes nothing of a selection with one', async () => {
    const { check } = open();
    fireEvent.keyDown(window, { key: 'a', ctrlKey: true });
    await pressDelete();
    expect(['C', 'X', 'Z'].every(selected)).toBe(true);
    check(says[locale].node);
  });

  it('says it for a parent of one, before the question of a large delete', async () => {
    const { store, check } = open(400); // too little to put a node back
    expect(store.undoTooLarge('remove_node', { name: 'C' })).toBe(true);
    select('C');
    await pressDelete();
    expect(selected('C')).toBe(true);
    // what undo sends is small enough
    check(says[locale].parent);
  });

  it('says it for a cut with a parent, and the clipboard has the nodes', () => {
    const { check } = open();
    fireEvent.keyDown(window, { key: 'a', ctrlKey: true });
    const clip = JSON.parse(cut()) as { nodes: { name: string }[] };
    expect(clip.nodes.map((n) => n.name)).toEqual(['C', 'Z']);
    expect(['C', 'X', 'Z'].every(selected)).toBe(true);
    check(says[locale].parent);
  });

  it('says it for an arc of one', async () => {
    const { check } = open();
    let goesOn: unknown;
    await act(async () => {
      goesOn = await flow.onBeforeDelete!({ nodes: [], edges: [{ id: 'C->X', source: 'C', target: 'X' }] });
    });
    expect(goesOn).toBe(false);
    check(says[locale].arc);
  });

  it.each([['Z', 'X'], ['X', 'Z']])('says it for a new arc from %s to %s', (source, target) => {
    const { check } = open();
    act(() => flow.onConnect!({ source, target, sourceHandle: null, targetHandle: null }));
    check(says[locale].draw);
  });

  it.each(['renamed', 'in another order'])('says it for states of a parent, %s, and keeps what was typed', (how) => {
    const { check } = open();
    select('C');
    const field = (i: number) => screen.getByLabelText(words.stateLabel(i)) as HTMLInputElement;
    if (how === 'renamed') {
      fireEvent.change(field(1), { target: { value: 'typed' } });
    } else {
      fireEvent.keyDown(field(1), { key: 'ArrowDown', altKey: true });
    }
    fireEvent.click(screen.getByRole('button', { name: words.applyStates }));
    expect([field(1).value, field(2).value]).toEqual(how === 'renamed' ? ['typed', 'b'] : ['b', 'a']);
    expect(screen.queryByText(words.reorderNeedsTables)).toBeNull();
    check(says[locale].states);
  });
});

// React Flow runs onDelete with what it took before the question, so only its two callbacks can show a yes left over
describe('a yes to the question before a large delete (#3791)', () => {
  it('is not carried over to the next delete when the first one never ran', async () => {
    const words = messagesFor('en');
    const { store, socket, join } = connectedStore();
    const edit = vi.spyOn(store, 'edit');
    render(<Canvas store={store} messages={words} />);
    const large = { ...table, rows: [{ given: {}, probabilities: Array.from({ length: 1000 }, () => 0.001) }] };
    join({ ...hybrid, nodes: hybrid.nodes.map((n) => (n.name === 'C' ? { ...n, table: large } : n)) });
    socket().push({ type: 'ready', networkId: 'n1', version: 3, maxMessage: 3000 }); // too little to put C back, enough for Z
    const only = (id: string) => ({ nodes: [{ id }], edges: [] }) as unknown as Parameters<NonNullable<typeof flow.onBeforeDelete>>[0];
    // a parent of a continuous node is refused before any question, so it loses its child first
    act(() => socket().push({ type: 'op', networkId: 'n1', version: 4, clientOpId: 'o1', author: 'bob', action: 'remove_node', args: { name: 'X' }, result: { ok: true } }));
    expect([store.undoTooLarge('remove_node', { name: 'C' }), store.undoTooLarge('remove_node', { name: 'Z' })]).toEqual([true, false]);
    let goesOn: unknown;
    await act(async () => {
      void Promise.resolve(flow.onBeforeDelete!(only('C'))).then((yes) => (goesOn = yes));
    });
    await act(async () => void fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: words.deleteStep })));
    expect(goesOn).toBe(true);
    await act(async () => void (await flow.onBeforeDelete!(only('Z'))));
    expect(screen.queryByRole('alertdialog')).toBeNull();
    act(() => flow.onDelete!(only('Z')));
    expect(edit.mock.calls).toEqual([['remove_node', { name: 'Z' }, false]]);
  });
});
