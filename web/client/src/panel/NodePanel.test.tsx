import { fireEvent, render, screen } from '@testing-library/react';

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
  function setup(doc: NetworkDoc = garden, node = 'WetGrass') {
    const { store, socket, join } = connectedStore();
    render(<NodePanel store={store} messages={en} node={node} />);
    join(doc);
    return { store, socket };
  }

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
    expect(button('Rename').disabled).toBe(true);
    expect(screen.getByText(/Use letters, digits and _ only/)).toBeTruthy();

    fireEvent.change(name, { target: { value: 'Storm' } });
    fireEvent.click(button('Rename'));
    expect(socket().ops()).toEqual([expect.objectContaining({ action: 'rename_node', args: { name: 'Rain', new_name: 'Storm' } })]);
  });

  it('speaks Portuguese', () => {
    const { store, join } = connectedStore();
    render(<NodePanel store={store} messages={messagesFor('pt')} node="WetGrass" />);
    join(garden);
    expect(screen.getByRole('button', { name: 'Aplicar tabela' })).toBeTruthy();
    expect(screen.getByLabelText('P(wet), linha 1')).toBeTruthy();
  });
});
