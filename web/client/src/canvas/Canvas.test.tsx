import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';

import { messagesFor } from '../i18n';
import { NetworkStore } from '../protocol/store';
import { FakeSocket } from '../test/fakeSocket';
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

  it('opens the panel of the one selected node, and keeps it open across a rename', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    expect(screen.queryByRole('complementary')).toBeNull();

    fireEvent.click(screen.getByTestId('node-Rain'));
    expect(screen.getByRole('complementary', { name: 'Node Rain' })).toBeTruthy();

    fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'Storm' } });
    fireEvent.click(screen.getByRole('button', { name: 'Rename' }));
    expect(socket.ops()).toEqual([expect.objectContaining({ action: 'rename_node', args: { name: 'Rain', new_name: 'Storm' } })]);
    expect(screen.getByRole('complementary', { name: 'Node Storm' })).toBeTruthy();
  });

  describe('with measured nodes (150 x 80)', () => {
    const sizes: PropertyDescriptor[] = [];
    beforeEach(() => {
      sizes.push(Object.getOwnPropertyDescriptor(HTMLElement.prototype, 'offsetWidth')!);
      sizes.push(Object.getOwnPropertyDescriptor(HTMLElement.prototype, 'offsetHeight')!);
      Object.defineProperty(HTMLElement.prototype, 'offsetWidth', { configurable: true, get: () => 150 });
      Object.defineProperty(HTMLElement.prototype, 'offsetHeight', { configurable: true, get: () => 80 });
      // report each observed element at once, so React Flow measures the nodes
      globalThis.ResizeObserver = class {
        constructor(private readonly callback: ResizeObserverCallback) {}
        observe(target: Element) {
          this.callback([{ target } as ResizeObserverEntry], this as unknown as ResizeObserver);
        }
        unobserve() {}
        disconnect() {}
      } as unknown as typeof ResizeObserver;
    });
    afterEach(() => {
      globalThis.ResizeObserver = NoResize as unknown as typeof ResizeObserver;
      Object.defineProperty(HTMLElement.prototype, 'offsetHeight', sizes.pop()!);
      Object.defineProperty(HTMLElement.prototype, 'offsetWidth', sizes.pop()!);
    });

    it("places a node by its centre, as the core stores it", () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      const rain = screen.getByTestId('node-Rain').closest('.react-flow__node') as HTMLElement;
      // Rain's centre is (100, 80): its top-left corner is half the size up and to the left
      expect(rain.style.transform).toBe('translate(25px, 40px)');
    });

    it('sends the centre where a dragged node is dropped, and draws it centred there', async () => {
      render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
      join();
      const rain = screen.getByTestId('node-Rain').closest('.react-flow__node') as HTMLElement;
      // d3-drag reads event.view, which jsdom will not take in the MouseEvent constructor here
      const mouse = (type: string, target: Element, x: number, y: number) => {
        const event = new MouseEvent(type, { bubbles: true, cancelable: true, clientX: x, clientY: y, button: 0, buttons: 1 });
        Object.defineProperty(event, 'view', { value: window });
        fireEvent(target, event);
      };
      await act(async () => {
        mouse('mousedown', rain, 100, 80);
        mouse('mousemove', document.body, 130, 100);
        mouse('mousemove', document.body, 150, 110);
        mouse('mouseup', document.body, 150, 110);
      });
      // grabbed at its centre (100, 80); React Flow starts the drag at the first move past its
      // threshold (130, 100), so the node moves by (20, 10) and its new centre is (120, 90)
      const moves = socket.ops().filter((op) => op.action === 'move_node');
      expect(moves).toEqual([expect.objectContaining({ args: { name: 'Rain', x: 120, y: 90 } })]);
      // and it is drawn centred there: top-left corner at (120 - 75, 90 - 40)
      expect(rain.style.transform).toBe('translate(45px, 50px)');
      // after a drag, d3-drag swallows the next click until a 0 ms timer runs; let it run
      await act(() => new Promise((resolve) => setTimeout(resolve, 0)));
    });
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
