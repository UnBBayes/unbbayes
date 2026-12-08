import { fireEvent, render, screen, waitFor } from '@testing-library/react';

import { App } from './App';
import { messagesFor } from './i18n';

function answering(response: Response): typeof fetch {
  return (() => Promise.resolve(response)) as unknown as typeof fetch;
}

describe('App', () => {
  it('says how many actions the service offers', async () => {
    const info = { service: 'unbbayes-web-server', actions: ['query', 'add_node', 'set_evidence'], staticBuffersOff: true };
    render(<App messages={messagesFor('en')} fetcher={answering(Response.json(info))} />);

    expect(screen.getByRole('status').textContent).toBe('Connecting to the service…');
    expect(await screen.findByText('Connected to the service: 3 actions available.')).toBeTruthy();
  });

  it('says when the service cannot be reached', async () => {
    render(<App messages={messagesFor('en')} fetcher={answering(new Response('down', { status: 503 }))} />);

    expect(await screen.findByText(/The service cannot be reached/)).toBeTruthy();
  });

  it('speaks Portuguese', async () => {
    const failing = (() => Promise.reject(new Error('offline'))) as unknown as typeof fetch;
    render(<App messages={messagesFor('pt')} fetcher={failing} />);

    expect(screen.getByRole('heading').textContent).toBe('UnBBayes');
    expect(await screen.findByText(/Não foi possível acessar o serviço/)).toBeTruthy();
  });
});

describe('Home', () => {
  const info = { service: 'unbbayes-web-server', actions: ['query'], staticBuffersOff: true };

  /** A fetch that answers /api/info, and {@code other} for every other call, which it records. */
  function service(other: () => Response) {
    const calls: { url: string; init?: RequestInit }[] = [];
    const fetcher = ((url: string, init?: RequestInit) => {
      if (url === '/api/info') {
        return Promise.resolve(Response.json(info));
      }
      calls.push({ url, init });
      return Promise.resolve(other());
    }) as unknown as typeof fetch;
    return { calls, fetcher };
  }

  function choose(file: File, label = 'Open a file…') {
    fireEvent.change(screen.getByLabelText(label), { target: { files: [file] } });
  }

  it('starts a new network and opens it', async () => {
    const { calls, fetcher } = service(() => Response.json({ id: 'n1', version: 1 }, { status: 201 }));
    const open = vi.fn();
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={open} />);

    fireEvent.click(screen.getByRole('button', { name: 'New network' }));
    await waitFor(() => expect(open).toHaveBeenCalledWith('n1'));
    expect(calls[0].url).toBe('/api/networks');
    expect(JSON.parse(calls[0].init!.body as string)).toEqual({ name: 'Untitled' });
  });

  it('opens an imported file straight away when it has no warnings', async () => {
    const { calls, fetcher } = service(() => Response.json({ id: 'asia', version: 1, data: { warnings: [] } }, { status: 201 }));
    const open = vi.fn();
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={open} />);

    choose(new File(['net {}'], 'Asia.NET'));
    await waitFor(() => expect(open).toHaveBeenCalledWith('asia'));
    expect(calls[0].url).toBe('/api/networks/import');
  });

  it('shows the warnings of an import before opening it', async () => {
    const { fetcher } = service(() =>
      Response.json({ id: 'pf', version: 1, data: { warnings: ['row 3 of FOLLICLE sums to 0.9999'] } }, { status: 201 }),
    );
    const open = vi.fn();
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={open} />);

    choose(new File(['net {}'], 'Pathfinder.net'));
    expect(await screen.findByText('row 3 of FOLLICLE sums to 0.9999')).toBeTruthy();
    expect(screen.getByText('Pathfinder.net was opened, with these warnings:')).toBeTruthy();
    expect(open).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Open the network' }));
    expect(open).toHaveBeenCalledWith('pf');
  });

  it('refuses a file of another type without calling the service', async () => {
    const { calls, fetcher } = service(() => Response.json({}));
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={vi.fn()} />);

    choose(new File(['x'], 'model.bif'));
    expect((await screen.findByRole('alert')).textContent).toBe('model.bif is not a .net, .dne or .xml file.');
    expect(calls).toHaveLength(0);
  });

  it("shows the service's refusal, and says when the file is too large", async () => {
    let answer = Response.json({ code: 'parse_error', message: 'line 4: expected }', hint: 'Check the file.' }, { status: 400 });
    const { fetcher } = service(() => answer);
    render(<App messages={messagesFor('pt')} fetcher={fetcher} open={vi.fn()} />);

    choose(new File(['net {'], 'a.net'), 'Abrir um arquivo…');
    expect((await screen.findByRole('alert')).textContent).toBe('O serviço recusou: line 4: expected } Check the file.');

    answer = new Response('', { status: 413 });
    choose(new File(['net {}'], 'big.dne'), 'Abrir um arquivo…');
    await waitFor(() =>
      expect(screen.getByRole('alert').textContent).toBe('O arquivo é grande demais: o serviço aceita arquivos de até 5 MB.'),
    );
  });
});
