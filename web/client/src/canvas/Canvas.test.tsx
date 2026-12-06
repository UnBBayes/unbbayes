import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';

import { messagesFor } from '../i18n';
import { NetworkStore, type SocketLike } from '../protocol/store';
import type { NetworkDoc } from '../protocol/types';
import { Canvas } from './Canvas';

// React Flow measures with ResizeObserver and DOMMatrixReadOnly, which jsdom lacks.
class NoResize {
  observe() {}
  unobserve() {}
  disconnect() {}
}

class Matrix {
  m22: number;
  constructor(transform?: string) {
    const scale = transform?.match(/scale\(([0-9.]+)\)/);
    this.m22 = scale ? Number(scale[1]) : 1;
  }
}

beforeAll(() => {
  globalThis.ResizeObserver = NoResize as unknown as typeof ResizeObserver;
  globalThis.DOMMatrixReadOnly = Matrix as unknown as typeof DOMMatrixReadOnly;
});

class FakeSocket implements SocketLike {
  sent: Record<string, unknown>[] = [];
  onopen: ((event: unknown) => void) | null = null;
  onmessage: ((event: { data: unknown }) => void) | null = null;
  onclose: ((event: { code: number; reason?: string }) => void) | null = null;

  send(data: string) {
    this.sent.push(JSON.parse(data));
  }

  close() {}

  push(message: Record<string, unknown>) {
    act(() => this.onmessage?.({ data: JSON.stringify(message) }));
  }

  ops() {
    return this.sent.filter((m) => m.type === 'op');
  }
}

const table = { rows: [], defaultTable: true };

const garden: NetworkDoc = {
  networkId: 'n1',
  version: 3,
  name: 'Garden',
  nodes: [
    { name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['WetGrass'], x: 100, y: 80, table },
    { name: 'WetGrass', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 100, y: 240, table },
  ],
  edges: [{ from: 'Rain', to: 'WetGrass' }],
  evidence: {},
  defaultTables: [],
};

describe('Canvas', () => {
  let socket: FakeSocket;
  let store: NetworkStore;

  beforeEach(() => {
    let ids = 0;
    store = new NetworkStore({
      networkId: 'n1',
      author: 'ana',
      url: () => 'ws://test',
      socketFactory: () => (socket = new FakeSocket()),
      newId: () => `id${++ids}`,
    });
    store.connect();
  });

  function join() {
    socket.push({ type: 'state', ...garden });
    socket.push({ type: 'ready', networkId: 'n1', version: 3 });
    socket.push({
      type: 'beliefs',
      networkId: 'n1',
      version: 3,
      posteriors: [
        { node: 'Rain', states: ['yes', 'no'], probabilities: [0.2, 0.8] },
        { node: 'WetGrass', states: ['wet', 'dry'], probabilities: [0.35, 0.65] },
      ],
    });
  }

  it('shows the network with its belief bars and the connection status', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    expect(screen.getByRole('status').textContent).toBe('Connecting…');
    join();

    expect(screen.getByRole('heading').textContent).toBe('Garden');
    expect(screen.getByRole('status').textContent).toBe('Connected');
    const rain = screen.getByTestId('node-Rain');
    expect(rain.textContent).toContain('20.0%');
    expect(rain.textContent).toContain('80.0%');
    expect(screen.getByTestId('node-WetGrass').textContent).toContain('65.0%');
  });

  it('adds a node where the empty canvas is double-clicked', () => {
    const { container } = render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    fireEvent.doubleClick(container.querySelector('.react-flow__pane')!, { clientX: 400, clientY: 300 });
    const [op] = socket.ops();
    expect(op).toMatchObject({ action: 'add_node', args: { name: 'Node1', states: ['yes', 'no'] } });
    expect(typeof (op.args as { x: unknown }).x).toBe('number');
    // shown at once, before the service answers
    expect(screen.getByTestId('node-Node1')).toBeTruthy();
  });

  it('names and fills new nodes in Portuguese', () => {
    const { container } = render(<Canvas store={store} messages={messagesFor('pt')} />);
    join();

    fireEvent.doubleClick(container.querySelector('.react-flow__pane')!, { clientX: 10, clientY: 10 });
    expect(socket.ops()[0]).toMatchObject({ args: { name: 'No1', states: ['sim', 'não'] } });
  });

  it('does not add a node when a node is double-clicked', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    fireEvent.doubleClick(screen.getByTestId('node-Rain'));
    expect(socket.ops()).toHaveLength(0);
  });

  it('deletes the selected node with the Delete key and rolls it back when refused', async () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    fireEvent.click(screen.getByTestId('node-WetGrass'));
    // React Flow deletes asynchronously
    await act(async () => {
      fireEvent.keyDown(document.body, { key: 'Delete', code: 'Delete' });
    });
    await waitFor(() => expect(socket.ops()).toHaveLength(1));
    const [op] = socket.ops();
    expect(op).toMatchObject({ action: 'remove_node', args: { name: 'WetGrass' } });
    expect(screen.queryByTestId('node-WetGrass')).toBeNull();

    socket.push({
      type: 'rejected',
      networkId: 'n1',
      version: 3,
      clientOpId: op.clientOpId,
      logged: false,
      duplicate: false,
      error: { code: 'busy_node', message: 'no', hint: null },
    });
    expect(screen.getByTestId('node-WetGrass')).toBeTruthy();
    expect(screen.getByRole('alert').textContent).toBe('The service refused remove_node: no');
  });
});
