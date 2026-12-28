import { act, fireEvent, render, screen } from '@testing-library/react';

import { messagesFor } from '../i18n';
import type { NetworkDoc } from '../protocol/types';
import { connectedStore } from '../test/fakeSocket';
import { NodePanel } from './NodePanel';

// Rain -> WetGrass
const garden: NetworkDoc = {
  networkId: 'n1',
  version: 4,
  name: 'Garden',
  nodes: [
    {
      name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['WetGrass'], x: 100, y: 80,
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
  evidence: {},
  defaultTables: [],
};

const en = messagesFor('en');
const button = (name: string) => screen.getByRole('button', { name }) as HTMLButtonElement;
const cell = (state: string, row: number) => screen.getByLabelText(`P(${state}), row ${row}`) as HTMLInputElement;

describe('NodePanel', () => {
  // these tests read the table one row per parent combination; the desktop layout is below
  beforeEach(() => localStorage.setItem('unbbayes.cptLayout', 'rows'));
  afterEach(() => localStorage.clear());

  function setup(doc: NetworkDoc = garden, node = 'WetGrass') {
    const { store, socket, join } = connectedStore();
    render(<NodePanel store={store} messages={en} node={node} />);
    join(doc);
    return { store, socket };
  }

  it.each([4401, 4403, 4410])('cannot be typed in once no edit can be made any more, and keeps what was typed (%i, #3075)', (code) => {
    const { store, socket } = setup();
    fireEvent.change(cell('wet', 1), { target: { value: '0.7' } });
    const fields = () => [...document.querySelectorAll<HTMLElement>('.node-panel input, .node-panel textarea, .node-panel select, .node-panel button')];
    expect(cell('wet', 1).matches(':disabled')).toBe(false);
    act(() => socket().onclose?.({ code }));
    act(() => socket().onclose?.({ code }));
    expect(store.status).toBe('closed');
    expect(fields().length).toBeGreaterThan(7);
    expect(fields().filter((f) => !f.matches(':disabled'))).toEqual([]);
    expect(document.querySelectorAll('[draggable="true"]')).toHaveLength(0);
    expect(cell('wet', 1).value).toBe('0.7');
  });

  it('shows the table with a column per parent and per state, and each row sum', () => {
    setup();
    const headers = screen.getAllByRole('columnheader').map((h) => h.textContent);
    expect(headers).toEqual(['Rain', 'wet', 'dry', 'Sum', '']);
    const rows = screen.getAllByRole('row').slice(1).map((r) => r.textContent);
    expect(rows[0]).toContain('yes');
    expect(cell('wet', 1).value).toBe('0.9');
    expect(cell('dry', 2).value).toBe('0.8');
    expect(screen.getAllByText('1.0000')).toHaveLength(2);
    expect(button('Apply table').disabled).toBe(true); // nothing changed yet
  });

  it('applies a table only when every row sums to 1, and sends it as set_cpt', () => {
    const { socket, store } = setup();
    fireEvent.change(cell('wet', 1), { target: { value: '0.7' } });
    expect(button('Apply table').disabled).toBe(true);
    expect(screen.getByText('Each row must sum to 1 before the table can be applied.')).toBeTruthy();

    fireEvent.change(cell('dry', 1), { target: { value: '0.3' } });
    expect(button('Apply table').disabled).toBe(false);
    fireEvent.click(button('Apply table'));

    expect(socket().ops()).toEqual([
      expect.objectContaining({
        action: 'set_cpt',
        args: {
          node: 'WetGrass',
          rows: [
            { given: { Rain: 'yes' }, probabilities: [0.7, 0.3] },
            { given: { Rain: 'no' }, probabilities: [0.2, 0.8] },
          ],
        },
      }),
    ]);
    // shown at once
    expect(store.view()?.nodes[1].table?.rows[0].probabilities).toEqual([0.7, 0.3]);
  });

  it('shows tiny probabilities and sends untouched cells exactly as they were', () => {
    const exact = {
      ...garden,
      nodes: [
        garden.nodes[0],
        {
          ...garden.nodes[1],
          table: {
            rows: [
              { given: { Rain: 'yes' }, probabilities: [1e-9, 1 - 1e-9] },
              { given: { Rain: 'no' }, probabilities: [1 / 3, 2 / 3] },
            ],
            defaultTable: false,
          },
        },
      ],
    };
    const { socket } = setup(exact);
    expect(cell('wet', 1).value).toBe('1e-9');
    expect(cell('wet', 2).value).toBe('0.333333');

    // change one cell of row 2 (and its partner so the row sums to 1): row 1 must not move
    fireEvent.change(cell('wet', 2), { target: { value: '0.5' } });
    fireEvent.change(cell('dry', 2), { target: { value: '0.5' } });
    fireEvent.click(button('Apply table'));
    expect(socket().ops()[0].args).toEqual({
      node: 'WetGrass',
      rows: [
        { given: { Rain: 'yes' }, probabilities: [1e-9, 1 - 1e-9] },
        { given: { Rain: 'no' }, probabilities: [0.5, 0.5] },
      ],
    });
  });

  it('sends the other cells of an edited row exactly', () => {
    const exact = {
      ...garden,
      nodes: [
        garden.nodes[0],
        { ...garden.nodes[1], table: { rows: [{ given: { Rain: 'yes' }, probabilities: [0.9, 0.1] }, { given: { Rain: 'no' }, probabilities: [1 / 3, 2 / 3] }], defaultTable: false } },
      ],
    };
    const { socket } = setup(exact);
    fireEvent.change(cell('wet', 1), { target: { value: '0.8' } });
    fireEvent.change(cell('dry', 1), { target: { value: '0.2' } });
    fireEvent.click(button('Apply table'));
    expect((socket().ops()[0].args as { rows: { probabilities: number[] }[] }).rows[1].probabilities).toEqual([1 / 3, 2 / 3]);
  });

  it('normalizes a row typed as weights', () => {
    setup();
    fireEvent.change(cell('wet', 2), { target: { value: '1' } });
    fireEvent.change(cell('dry', 2), { target: { value: '3' } });
    fireEvent.click(button('Normalize row 2'));
    expect([cell('wet', 2).value, cell('dry', 2).value]).toEqual(['0.25', '0.75']);
    expect(button('Apply table').disabled).toBe(false);
  });

  it('resets the draft to the table', () => {
    setup();
    fireEvent.change(cell('wet', 1), { target: { value: '0.5' } });
    fireEvent.click(button('Reset'));
    expect(cell('wet', 1).value).toBe('0.9');
  });

  it('keeps what is being typed when an unrelated op arrives, and takes a new table when one does', () => {
    const { socket } = setup();
    fireEvent.change(cell('wet', 1), { target: { value: '0.55' } });
    socket().push({ type: 'op', networkId: 'n1', version: 5, author: 'bob', clientOpId: 'b1', action: 'move_node', args: { name: 'Rain', x: 1, y: 2 } });
    expect(cell('wet', 1).value).toBe('0.55');

    socket().push({
      type: 'op', networkId: 'n1', version: 6, author: 'bob', clientOpId: 'b2', action: 'set_cpt',
      args: { node: 'WetGrass', probabilities: [[0.6, 0.4], [0.1, 0.9]] },
    });
    expect(cell('wet', 1).value).toBe('0.6');
  });

  it('says the table is loading while it is read again', () => {
    const stale = { ...garden, nodes: [garden.nodes[0], { ...garden.nodes[1], table: null }] };
    setup(stale);
    expect(screen.getByRole('status').textContent).toBe('Loading the table…');
  });

  it('edits the states and refuses what the service would refuse', () => {
    const { socket } = setup(garden, 'Rain');
    expect(button('Remove state yes').disabled).toBe(true); // two is the least

    fireEvent.click(button('Add state'));
    const third = screen.getByLabelText('State 3') as HTMLInputElement;
    expect(third.value).toBe('state3');
    expect(screen.getByText(/resizes this table/)).toBeTruthy();

    fireEvent.change(third, { target: { value: 'no' } });
    expect(button('Apply states').disabled).toBe(true);
    expect(screen.getByText('Each state needs a different name.')).toBeTruthy();

    fireEvent.change(third, { target: { value: 'maybe' } });
    fireEvent.click(button('Apply states'));
    expect(socket().ops()).toEqual([expect.objectContaining({ action: 'set_states', args: { name: 'Rain', states: ['yes', 'no', 'maybe'] } })]);
  });

  it('renames with a valid name only', () => {
    const { socket } = setup(garden, 'Rain');
    const name = screen.getByLabelText('Name') as HTMLInputElement;
    fireEvent.change(name, { target: { value: 'Heavy rain' } });
    expect(button('Save').disabled).toBe(true);
    expect(screen.getByText(/Use letters, digits and _ only/)).toBeTruthy();

    fireEvent.change(name, { target: { value: 'Storm' } });
    fireEvent.click(button('Save'));
    expect(socket().ops()).toEqual([expect.objectContaining({ action: 'rename_node', args: { name: 'Rain', new_name: 'Storm' } })]);
  });

  it('shows the node type and saves a description', () => {
    const { socket, store } = setup(garden, 'Rain');
    expect(screen.getByText('Chance node')).toBeTruthy();
    const description = screen.getByLabelText('Description') as HTMLTextAreaElement;
    expect(description.value).toBe(''); // the description is just the name
    expect(button('Save').disabled).toBe(true);

    fireEvent.change(description, { target: { value: 'Rain in the last hour' } });
    fireEvent.click(button('Save'));
    expect(socket().ops()).toEqual([
      expect.objectContaining({ action: 'rename_node', args: { name: 'Rain', new_name: 'Rain', description: 'Rain in the last hour' } }),
    ]);
    expect(store.view()?.nodes[0].description).toBe('Rain in the last hour');
    expect(button('Save').disabled).toBe(true);

    // emptied, the description is the name again
    fireEvent.change(description, { target: { value: '' } });
    fireEvent.click(button('Save'));
    expect(socket().ops()[1].args).toEqual({ name: 'Rain', new_name: 'Rain', description: 'Rain' });
    expect(store.view()?.nodes[0].description).toBeUndefined();
  });

  it('moves a node into a folder, new or existing (#969)', () => {
    const { socket, store } = setup(garden, 'Rain');
    const folder = screen.getByLabelText('Folder') as HTMLInputElement;
    expect(folder.value).toBe('');
    expect(button('Move to folder').disabled).toBe(true);
    fireEvent.change(folder, { target: { value: 'WetGrass' } });
    expect(button('Move to folder').disabled).toBe(true); // a node's name
    fireEvent.change(folder, { target: { value: 'Weather / Sky' } });
    fireEvent.click(button('Move to folder'));
    expect(socket().ops()).toEqual([
      expect.objectContaining({ action: 'set_hierarchy', args: { hierarchy: [{ folder: 'Weather', items: [{ folder: 'Sky', items: ['Rain'] }] }] } }),
    ]);
    expect(store.view()?.hierarchy).toEqual([{ folder: 'Weather', items: [{ folder: 'Sky', items: ['Rain'] }] }, 'WetGrass']);
    expect(folder.value).toBe('Weather / Sky');
    fireEvent.change(folder, { target: { value: '' } });
    fireEvent.click(button('Move to folder'));
    expect(store.view()?.hierarchy).toBeUndefined();
  });

  it('makes a node an explanation node with a phrase, and back (#970)', () => {
    const { socket, store } = setup(garden, 'Rain');
    expect(button('Save explanation').disabled).toBe(true);
    fireEvent.click(screen.getByLabelText('Explanation node'));
    fireEvent.change(screen.getByLabelText('Explanation text'), { target: { value: 'It rained' } });
    fireEvent.click(button('Add phrase'));
    expect((screen.getByLabelText('Evidence node') as HTMLSelectElement).value).toBe('WetGrass');
    expect(button('Add phrase').disabled).toBe(true); // WetGrass is the only other chance node
    fireEvent.change(screen.getByLabelText('Evidence type'), { target: { value: 'necessary' } });
    fireEvent.change(screen.getByLabelText('Phrase for WetGrass'), { target: { value: 'The grass is wet' } });
    fireEvent.click(button('Save explanation'));
    expect(socket().ops()).toEqual([
      expect.objectContaining({
        action: 'set_explanation',
        args: { name: 'Rain', explanation: true, description: 'It rained', phrases: [{ node: 'WetGrass', type: 'necessary', phrase: 'The grass is wet' }] },
      }),
    ]);
    expect(store.view()?.nodes[0].explanation?.description).toBe('It rained');
    expect(button('Save explanation').disabled).toBe(true);

    fireEvent.click(screen.getByLabelText('Remove the phrase for WetGrass'));
    fireEvent.click(screen.getByLabelText('Explanation node'));
    fireEvent.click(button('Save explanation'));
    expect(socket().ops()[1].args).toEqual({ name: 'Rain', explanation: false });
    expect(store.view()?.nodes[0].explanation).toBeUndefined();
  });

  it('reorders states with Alt+arrow and keeps each probability with its state, here and in the children', () => {
    const { socket, store } = setup(garden, 'Rain');
    fireEvent.keyDown(screen.getByLabelText('State 2'), { key: 'ArrowLeft', altKey: true });
    expect((screen.getByLabelText('State 1') as HTMLInputElement).value).toBe('no');
    expect(screen.getByText(/keeps every probability with its state/)).toBeTruthy();
    fireEvent.click(button('Apply states'));

    expect(socket().ops()).toEqual([
      expect.objectContaining({
        action: 'batch',
        args: {
          actions: [
            { action: 'set_states', args: { name: 'Rain', states: ['no', 'yes'] } },
            { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.8, 0.2] }] } },
            {
              action: 'set_cpt',
              args: {
                node: 'WetGrass',
                rows: [
                  { given: { Rain: 'yes' }, probabilities: [0.9, 0.1] },
                  { given: { Rain: 'no' }, probabilities: [0.2, 0.8] },
                ],
              },
            },
          ],
        },
      }),
    ]);
    const [rain, wet] = store.view()!.nodes;
    expect(rain.table?.rows[0].probabilities).toEqual([0.8, 0.2]);
    // the child's rows now come in the parent's new order, each with its own probabilities
    expect(wet.table?.rows).toEqual([
      { given: { Rain: 'no' }, probabilities: [0.2, 0.8] },
      { given: { Rain: 'yes' }, probabilities: [0.9, 0.1] },
    ]);
  });

  it('reorders states by dragging a chip, and reverts', () => {
    setup(garden, 'Rain');
    const chips = screen.getAllByRole('listitem');
    fireEvent.dragStart(chips[0]);
    fireEvent.dragOver(chips[1]);
    fireEvent.drop(chips[1]);
    expect((screen.getByLabelText('State 2') as HTMLInputElement).value).toBe('yes');
    fireEvent.click(button('Revert'));
    expect((screen.getByLabelText('State 1') as HTMLInputElement).value).toBe('yes');
    expect(button('Apply states').disabled).toBe(true);
  });

  it('does not reorder while a child table is still loading', () => {
    const stale = { ...garden, nodes: [garden.nodes[0], { ...garden.nodes[1], table: null }] };
    setup(stale, 'Rain');
    fireEvent.keyDown(screen.getByLabelText('State 1'), { key: 'ArrowRight', altKey: true });
    expect(button('Apply states').disabled).toBe(true);
    expect(screen.getByText(/can be reordered once every table/)).toBeTruthy();
  });

  it('normalizes a typed row that sums to 1 within the tolerance before sending it', () => {
    const { socket } = setup();
    fireEvent.change(cell('wet', 1), { target: { value: '0.99995' } });
    fireEvent.change(cell('dry', 1), { target: { value: '0' } });
    fireEvent.click(button('Apply table'));
    const rows = (socket().ops()[0].args as { rows: { probabilities: number[] }[] }).rows;
    expect(rows[0].probabilities).toEqual([1, 0]);
    expect(rows[1].probabilities).toEqual([0.2, 0.8]); // untouched rows go exactly as they were
  });

  it('runs the desktop table functions: uniform, normalize table, zeros to uniform', () => {
    setup();
    fireEvent.click(button('Uniform'));
    expect([cell('wet', 1).value, cell('dry', 2).value]).toEqual(['0.5', '0.5']);

    fireEvent.change(cell('wet', 1), { target: { value: '2' } });
    fireEvent.change(cell('dry', 1), { target: { value: '6' } });
    fireEvent.click(button('Normalize table'));
    expect([cell('wet', 1).value, cell('dry', 1).value]).toEqual(['0.25', '0.75']);

    fireEvent.change(cell('wet', 2), { target: { value: '0.4' } });
    fireEvent.change(cell('dry', 2), { target: { value: '0' } });
    fireEvent.click(button('Zeros → uniform'));
    expect(cell('dry', 2).value).toBe('0.6');
    expect(button('Apply table').disabled).toBe(false);
  });

  it('speaks Portuguese', () => {
    const { store, join } = connectedStore();
    render(<NodePanel store={store} messages={messagesFor('pt')} node="WetGrass" />);
    join(garden);
    expect(screen.getByRole('button', { name: 'Aplicar tabela' })).toBeTruthy();
    expect(screen.getByLabelText('P(wet), linha 1')).toBeTruthy();
  });
});

describe('NodePanel in the desktop layout', () => {
  beforeEach(() => localStorage.clear());
  afterEach(() => localStorage.clear());

  const given = (state: string, parents: string) => screen.getByLabelText(`P(${state} | ${parents})`) as HTMLInputElement;

  it('is the default: states as rows, a column per parent combination, parents as header rows', () => {
    const { store, join } = connectedStore();
    render(<NodePanel store={store} messages={en} node="WetGrass" />);
    join(garden);
    expect(button('States as rows').getAttribute('aria-pressed')).toBe('true');
    const rows = screen.getAllByRole('row').map((r) => Array.from(r.children).map((c) => c.textContent));
    expect(rows[0]).toEqual(['Rain', 'yes', 'no']);
    expect(rows[1][0]).toBe('wet');
    expect(rows[2][0]).toBe('dry');
    expect(rows[3]).toEqual(['Sum', '1.0000', '1.0000']);
    expect(given('wet', 'Rain = yes').value).toBe('0.9');
    expect(given('dry', 'Rain = no').value).toBe('0.8');
  });

  it('merges header cells of a parent above another, and flags a column that does not sum to 1', () => {
    const doc: NetworkDoc = {
      ...garden,
      nodes: [
        { name: 'A', type: 'chance', states: ['a1', 'a2'], parents: [], children: ['C'], x: 0, y: 0, table: { rows: [{ given: {}, probabilities: [0.5, 0.5] }], defaultTable: false } },
        { name: 'B', type: 'chance', states: ['b1', 'b2'], parents: [], children: ['C'], x: 0, y: 0, table: { rows: [{ given: {}, probabilities: [0.5, 0.5] }], defaultTable: false } },
        {
          name: 'C', type: 'chance', states: ['c1', 'c2'], parents: ['A', 'B'], children: [], x: 0, y: 0,
          table: {
            rows: [
              { given: { A: 'a1', B: 'b1' }, probabilities: [0.1, 0.9] },
              { given: { A: 'a1', B: 'b2' }, probabilities: [0.2, 0.8] },
              { given: { A: 'a2', B: 'b1' }, probabilities: [0.3, 0.7] },
              { given: { A: 'a2', B: 'b2' }, probabilities: [0.4, 0.6] },
            ],
            defaultTable: false,
          },
        },
      ],
      edges: [{ from: 'A', to: 'C' }, { from: 'B', to: 'C' }],
    };
    const { store, join } = connectedStore();
    render(<NodePanel store={store} messages={en} node="C" />);
    join(doc);
    const [a, b] = screen.getAllByRole('row');
    expect(Array.from(a.children).map((c) => [c.textContent, (c as HTMLTableCellElement).colSpan])).toEqual([['A', 1], ['a1', 2], ['a2', 2]]);
    expect(Array.from(b.children).map((c) => c.textContent)).toEqual(['B', 'b1', 'b2', 'b1', 'b2']);

    fireEvent.change(given('c1', 'A = a2, B = b1'), { target: { value: '0.5' } });
    expect(screen.getByText('Each column must sum to 1 before the table can be applied.')).toBeTruthy();
    expect(screen.getByText('1.2000').className).toContain('bad');
    expect(button('Apply table').disabled).toBe(true);
  });

  it('remembers the layout chosen', () => {
    const first = connectedStore();
    const { unmount } = render(<NodePanel store={first.store} messages={en} node="WetGrass" />);
    first.join(garden);
    fireEvent.click(button('States as columns'));
    expect(screen.getAllByRole('columnheader').map((h) => h.textContent)).toEqual(['Rain', 'wet', 'dry', 'Sum', '']);
    unmount();

    const second = connectedStore();
    render(<NodePanel store={second.store} messages={en} node="WetGrass" />);
    second.join(garden);
    expect(button('States as columns').getAttribute('aria-pressed')).toBe('true');
  });

  it('shows a node without parents as one column', () => {
    const { store, join } = connectedStore();
    render(<NodePanel store={store} messages={en} node="Rain" />);
    join(garden);
    expect(screen.getByLabelText('P(yes)')).toBeTruthy();
    expect(Array.from(screen.getAllByRole('row')[0].children).map((c) => c.textContent)).toEqual(['Rain', 'Probability']);
  });

  describe('a continuous node (#1207)', () => {
    const hybrid: NetworkDoc = {
      ...garden,
      nodes: [
        { name: 'C', type: 'chance', states: ['a', 'b'], parents: [], children: ['Y'], x: 0, y: 0, table: { rows: [{ given: {}, probabilities: [0.5, 0.5] }], defaultTable: false } },
        { name: 'X', type: 'continuous', readOnly: true, states: [], parents: [], children: ['Y'], x: 100, y: 0, distribution: { kind: 'normal', discreteParents: [], continuousParents: [], functions: [{ given: {}, mean: 10, variance: 4, constants: [] }] } },
        {
          name: 'Y', type: 'continuous', readOnly: true, states: [], parents: ['C', 'X'], children: [], x: 100, y: 100,
          distribution: {
            kind: 'normal', discreteParents: ['C'], continuousParents: ['X'],
            functions: [
              { given: { C: 'a' }, mean: 1, variance: 2, constants: [0.5] },
              { given: { C: 'b' }, mean: 3, variance: 4, constants: [0.25] },
            ],
          },
        },
      ],
      edges: [],
    };

    function setup(doc: NetworkDoc, node: string) {
      const { store, join } = connectedStore();
      render(<NodePanel store={store} messages={en} node={node} />);
      join(doc);
    }

    it('shows the distribution, one block per combination of discrete parents, and offers no states or table to edit', () => {
      setup(hybrid, 'Y');
      expect(screen.getByText('Continuous node')).toBeTruthy();
      expect(screen.getByText('~ k1 * X + N(mean, variance)')).toBeTruthy();
      const blocks = screen.getAllByTestId('distribution-function');
      expect(blocks).toHaveLength(2);
      expect(blocks[0].textContent).toContain('Given C = a');
      expect(blocks[0].querySelector('.distribution-mean')!.textContent).toBe('1');
      expect(blocks[0].querySelector('.distribution-constant')!.textContent).toBe('0.5');
      expect(blocks[1].querySelector('.distribution-variance')!.textContent).toBe('4');
      // name and description are greyed out: the service would refuse the edit (#1208)
      expect((screen.getByLabelText('Name') as HTMLInputElement).disabled).toBe(true);
      expect((screen.getByLabelText('Description') as HTMLTextAreaElement).disabled).toBe(true);
      expect(screen.queryByRole('heading', { name: 'States' })).toBeNull();
      expect(screen.queryByRole('button', { name: /apply (table|states)|normalize/i })).toBeNull();
    });

    it('shows a node without parents as always N(mean, variance)', () => {
      setup(hybrid, 'X');
      expect(screen.getByText('Always')).toBeTruthy();
      expect(screen.getByText('~ N(mean, variance)')).toBeTruthy();
    });
  });
});
