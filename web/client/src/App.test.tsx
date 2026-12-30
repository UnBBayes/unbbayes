import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';

import { App } from './App';
import { messagesFor } from './i18n';

function answering(response: Response): typeof fetch {
  return (() => Promise.resolve(response)) as unknown as typeof fetch;
}

describe('App', () => {
  it('says how many actions the service offers', async () => {
    const info = { service: 'unbbayes-web-server', actions: ['query', 'add_node', 'set_evidence'], staticBuffersOff: true };
    render(<App messages={messagesFor('en')} fetcher={answering(Response.json(info))} />);

    expect(screen.getByText('Connecting to the service…').closest('[role=status]')).toBeTruthy();
    expect(await screen.findByText('Connected to the service: 3 actions available.')).toBeTruthy();
  });

  it('says when the service cannot be reached', async () => {
    render(<App messages={messagesFor('en')} fetcher={answering(new Response('down', { status: 503 }))} />);

    expect(await screen.findByText(/The service cannot be reached/)).toBeTruthy();
  });

  it('speaks Portuguese', async () => {
    const failing = (() => Promise.reject(new Error('offline'))) as unknown as typeof fetch;
    render(<App messages={messagesFor('pt')} fetcher={failing} />);

    expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('UnBBayes');
    expect(screen.getByRole('heading', { name: 'Redes bayesianas, no navegador' })).toBeTruthy();
    expect(await screen.findByText(/Não foi possível acessar o serviço/)).toBeTruthy();
  });
});

describe('Home', () => {
  const info = { service: 'unbbayes-web-server', actions: ['query'], staticBuffersOff: true };

  /**
   * A fetch that answers /api/info and the list of networks, and {@code other} for every other
   * call, which it records.
   */
  function service(other: () => Response, networks: () => Response = () => Response.json([]), served: Record<string, unknown> = info) {
    const calls: { url: string; init?: RequestInit }[] = [];
    const fetcher = ((url: string, init?: RequestInit) => {
      if (url === '/api/info') {
        return Promise.resolve(Response.json(served));
      }
      if (url.startsWith('/api/networks?')) {
        return Promise.resolve(networks());
      }
      if (url === '/api/gallery') {
        return Promise.resolve(new Response('', { status: 404 })); // the gallery is off
      }
      calls.push({ url, init });
      return Promise.resolve(other());
    }) as unknown as typeof fetch;
    return { calls, fetcher };
  }

  function choose(file: File, label = 'Open a file…') {
    fireEvent.change(screen.getByLabelText(label), { target: { files: [file] } });
  }

  it('the hosted copy, and only it, says what it counts and stores (#2137)', async () => {
    // a copy that counts visits (the server gives an analytics endpoint) shows the line, linked to the docs
    const hosted = service(() => Response.json({}), () => Response.json([]), { ...info, analytics: 'https://unbbayes-web.goatcounter.com/count' });
    const view = render(<App messages={messagesFor('en')} fetcher={hosted.fetcher} />);
    const link = await screen.findByRole('link', { name: 'What it counts and stores' });
    expect(link.getAttribute('href')).toBe('https://unbbayes.org/unbbayes/user-guide/web-editor/#privacy');
    expect(screen.getByText(/GoatCounter, which uses no cookies/)).toBeTruthy();
    expect(screen.getByText(/one technical cookie/)).toBeTruthy();
    expect(screen.getByText(/keys to edit the ones you created/)).toBeTruthy();
    view.unmount();

    // the same line in Portuguese
    const pt = service(() => Response.json({}), () => Response.json([]), { ...info, analytics: 'https://unbbayes-web.goatcounter.com/count' });
    const ptView = render(<App messages={messagesFor('pt')} fetcher={pt.fetcher} />);
    expect((await screen.findByRole('link', { name: 'O que ele conta e guarda' })).getAttribute('href')).toBe(
      'https://unbbayes.org/unbbayes/pt/editor-web/#privacidade',
    );
    ptView.unmount();

    // a local or self-hosted copy counts nothing, so it says nothing
    let infoCalls = 0;
    const plain = service(() => Response.json({})).fetcher;
    const local = ((url: string, init?: RequestInit) => {
      if (url === '/api/info') {
        infoCalls += 1;
      }
      return plain(url, init);
    }) as typeof fetch;
    render(<App messages={messagesFor('en')} fetcher={local} />);
    await screen.findByRole('button', { name: /New network/ });
    // the page has asked the server (so the line was decided on its answer) before the absence is asserted
    await waitFor(() => expect(infoCalls).toBeGreaterThanOrEqual(1));
    await new Promise((resolve) => setTimeout(resolve, 50));
    expect(screen.queryByRole('link', { name: 'What it counts and stores' })).toBeNull();
    expect(screen.queryByText(/GoatCounter/)).toBeNull();
  });

  it('a page restored from the back/forward cache is not stuck on "Working…" (#2162)', async () => {
    // Opening a network navigates away; Back then restores this page as it was left, without a reload
    const assign = vi.fn();
    const original = window.location;
    Object.defineProperty(window, 'location', { configurable: true, value: { ...original, assign } });
    try {
      const { fetcher } = service(() => Response.json({ id: 'n1', version: 1 }));
      render(<App messages={messagesFor('en')} fetcher={fetcher} />);
      fireEvent.click(await screen.findByRole('button', { name: /New network/ }));
      await waitFor(() => expect(assign).toHaveBeenCalled());
      // the page left for the editor in its busy state
      expect(screen.getByText('Working…')).toBeTruthy();
      expect((screen.getByRole('button', { name: /New network/ }) as HTMLButtonElement).disabled).toBe(true);

      // a normal pageshow (first load) leaves it alone; one with persisted=true is a bfcache restore
      window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: false }));
      expect(screen.queryByText('Working…')).not.toBeNull();
      window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true }));
      await waitFor(() => expect(screen.queryByText('Working…')).toBeNull());
      expect((screen.getByRole('button', { name: /New network/ }) as HTMLButtonElement).disabled).toBe(false);
    } finally {
      Object.defineProperty(window, 'location', { configurable: true, value: original });
    }
  });

  it("says the list is this browser's own when the server lists nothing, and is empty (#1918)", async () => {
    const { fetcher } = service(() => Response.json({}), () => Response.json([]));
    render(<App messages={messagesFor('en')} fetcher={fetcher} />);
    expect(await screen.findByRole('heading', { name: 'Your recent networks (this browser)' })).toBeTruthy();
    expect(screen.getByText(/This list is kept in this browser only/)).toBeTruthy();
    expect(screen.queryByText('Networks on this server')).toBeNull();
  });

  it('with networks this browser opened, the heading and a note say they are kept here only (#1918)', async () => {
    localStorage.setItem('unbbayes.recent', JSON.stringify([{ id: 'mine', name: 'My model', openedAt: '2026-12-11T10:00:00.000Z' }]));
    const { fetcher } = service(() => Response.json({}), () => Response.json([]));
    render(<App messages={messagesFor('pt')} fetcher={fetcher} />);
    expect(await screen.findByRole('heading', { name: 'Suas redes recentes (neste navegador)' })).toBeTruthy();
    expect(screen.getByText(/Guardadas só neste navegador/)).toBeTruthy();
    localStorage.clear();
  });

  it('a server that lists its networks keeps the heading "Networks on this server" (#1918)', async () => {
    const listed = [{ id: 'x', name: 'Listed', version: 2, created: '2026-12-11T08:00:00Z', lastChange: '2026-12-11T08:00:00Z' }];
    const { fetcher } = service(() => Response.json({}), () => Response.json(listed));
    render(<App messages={messagesFor('en')} fetcher={fetcher} />);
    expect(await screen.findByRole('heading', { name: 'Networks on this server' })).toBeTruthy();
    expect(screen.queryByText(/kept in this browser only/i)).toBeNull();
  });

  it("lists this browser's own networks when the server lists none, and shows each once (#1332)", async () => {
    // a public server lists only its gallery; what this browser opened comes from local storage
    localStorage.setItem(
      'unbbayes.recent',
      JSON.stringify([
        { id: 'mine', name: 'My model', openedAt: '2026-12-11T10:00:00.000Z' },
        { id: 'both', name: 'Stale name', openedAt: '2026-12-11T09:00:00.000Z' },
      ]),
    );
    const listed = [{ id: 'both', name: 'Gallery copy', version: 1, created: '2026-12-11T08:00:00Z', lastChange: '2026-12-11T08:00:00Z' }];
    const { fetcher } = service(() => Response.json({}), () => Response.json(listed));
    render(<App messages={messagesFor('en')} fetcher={fetcher} />);

    expect(await screen.findByText('My model')).toBeTruthy();
    // a network on both lists keeps the server's row, once
    expect(screen.getAllByText('Gallery copy')).toHaveLength(1);
    expect(screen.queryByText('Stale name')).toBeNull();
    // the rows are links to their editors, and a local-only row shows no edit count it can't know
    expect(screen.getByText('My model').closest('a')?.getAttribute('href')).toContain('mine');
    localStorage.clear();
  });

  it('forgets a deleted network, so a reload does not list it again, and remembers it once restored (#1332)', async () => {
    localStorage.setItem('unbbayes.owner.mine', 'token');
    localStorage.setItem('unbbayes.recent', JSON.stringify([{ id: 'mine', name: 'My model', openedAt: '2026-12-11T10:00:00.000Z' }]));
    const { fetcher } = service(() => new Response(null, { status: 204 }), () => Response.json([]), { ...info, deleteAllowed: true });
    render(<App messages={messagesFor('en')} fetcher={fetcher} />);

    fireEvent.click(await screen.findByRole('button', { name: 'Delete: My model' }));
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Delete' }));
    await screen.findByText(/was deleted/);
    expect(JSON.parse(localStorage.getItem('unbbayes.recent') ?? '[]')).toEqual([]);

    fireEvent.click(screen.getByRole('button', { name: 'Restore' }));
    await waitFor(() => expect(JSON.parse(localStorage.getItem('unbbayes.recent') ?? '[]')[0]?.id).toBe('mine'));
    localStorage.clear();
  });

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
      Response.json({ id: 'pf', version: 1, data: { warnings: [{ message: 'row 3 of FOLLICLE sums to 0.9999' }] } }, { status: 201 }),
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
    expect((await screen.findByRole('alert')).textContent).toBe('model.bif is not a .net, .net.gz, .dne or .xml file.');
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

    // creating too fast (#1263): the wait the service gives, in the user's language
    answer = Response.json({ code: 'rate_limited', message: 'too many networks', hint: 'Try again in 6 s.' },
      { status: 429, headers: { 'Retry-After': '6' } });
    choose(new File(['net {}'], 'c.net'), 'Abrir um arquivo…');
    await waitFor(() =>
      expect(screen.getByRole('alert').textContent).toBe('Muitas redes iniciadas daqui no último minuto. Tente de novo em 6 s.'),
    );
  });

  it('lists the networks on the server, each a link to its editor', async () => {
    const listed = [
      { id: 'a b', name: 'Chest-clinic', version: 12, created: '2026-12-08T09:00:00Z', lastChange: new Date(Date.now() - 3 * 60_000).toISOString() },
      { id: 'n2', name: null, version: 1, created: '2026-12-01T09:00:00Z', lastChange: '2026-12-01T09:00:00Z' },
    ];
    const { fetcher } = service(() => Response.json({}), () => Response.json(listed));
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={vi.fn()} />);

    const first = await screen.findByRole('link', { name: /Chest-clinic/ });
    expect(first.getAttribute('href')).toBe('?network=a%20b');
    expect(first.textContent).toContain('12 edits');
    expect(first.textContent).toContain('3 minutes ago');
    expect(screen.getByRole('link', { name: /Untitled/ }).textContent).toContain('1 edit');
  });

  it('deletes a network this browser made after asking, then restores it (#1261, #1283)', async () => {
    const listed = [
      { id: 'n1', name: 'Doomed', version: 3, created: '2026-12-08T09:00:00Z', lastChange: '2026-12-08T09:00:00Z' },
      { id: 'n2', name: 'Kept', version: 1, created: '2026-12-08T09:00:00Z', lastChange: '2026-12-08T09:00:00Z' },
      { id: 'n3', name: 'Elsewhere', version: 1, created: '2026-12-08T09:00:00Z', lastChange: '2026-12-08T09:00:00Z' },
    ];
    localStorage.setItem('unbbayes.owner.n1', 'token-1');
    localStorage.setItem('unbbayes.owner.n2', 'token-2');
    let answer = () => new Response(null, { status: 204 });
    const { calls, fetcher } = service(() => answer(), () => Response.json(listed), { ...info, deleteAllowed: true });
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={vi.fn()} />);

    fireEvent.click(await screen.findByRole('button', { name: 'Delete: Kept' }));
    expect(screen.getByRole('alertdialog').textContent).toContain('Delete “Kept”?');
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(calls).toHaveLength(0);
    // a network made in another browser offers no Delete: this one holds no token for it
    expect(screen.queryByRole('button', { name: 'Delete: Elsewhere' })).toBeNull();

    answer = () => Response.json({ code: 'example_copy', message: 'unedited', hint: null }, { status: 403 });
    fireEvent.click(screen.getByRole('button', { name: 'Delete: Doomed' }));
    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    expect(await screen.findByText(/an example's copy that you have not edited/)).toBeTruthy();

    answer = () => new Response(null, { status: 204 });
    fireEvent.click(screen.getByRole('button', { name: 'Delete: Doomed' }));
    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    expect(await screen.findByText(/“Doomed” was deleted/)).toBeTruthy();
    expect(screen.queryByRole('link', { name: /Doomed/ })).toBeNull();

    answer = () => Response.json({ id: 'n1', version: 3 });
    fireEvent.click(screen.getByRole('button', { name: 'Restore' }));
    expect(await screen.findByRole('link', { name: /Doomed/ })).toBeTruthy();

    expect(calls.map((c) => [c.url, c.init?.method, (c.init?.headers as Record<string, string>)['X-Owner-Token']])).toEqual([
      ['/api/networks/n1', 'DELETE', 'token-1'],
      ['/api/networks/n1', 'DELETE', 'token-1'],
      ['/api/networks/n1/restore', 'POST', 'token-1'],
    ]);
    localStorage.clear();
  });

  it('hides Delete when the server does not allow it (#1261)', async () => {
    const listed = [{ id: 'n1', name: 'Kept', version: 1, created: '2026-12-08T09:00:00Z', lastChange: '2026-12-08T09:00:00Z' }];
    const { fetcher } = service(() => Response.json({}), () => Response.json(listed), { ...info, deleteAllowed: false });
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={vi.fn()} />);
    expect(await screen.findByRole('link', { name: /Kept/ })).toBeTruthy();
    // let the info answer arrive, then check: no Delete on any row
    await new Promise((resolve) => setTimeout(resolve, 20));
    expect(screen.queryByRole('button', { name: /Delete/ })).toBeNull();
  });

  it('says when there are no networks yet, or the list cannot be read', async () => {
    const empty = service(() => Response.json({}));
    const { unmount } = render(<App messages={messagesFor('en')} fetcher={empty.fetcher} open={vi.fn()} />);
    expect(await screen.findByText(/Nothing here yet.*kept in this browser only/)).toBeTruthy();
    unmount();

    const down = service(() => Response.json({}), () => new Response('', { status: 500 }));
    render(<App messages={messagesFor('pt')} fetcher={down.fetcher} open={vi.fn()} />);
    expect(await screen.findByText('Não foi possível ler a lista de redes.')).toBeTruthy();
  });

  it('opens an example by importing its file from the repository', async () => {
    const { calls, fetcher } = service(() => Response.json({ id: 'asia', version: 1, data: { warnings: [] } }, { status: 201 }));
    const open = vi.fn();
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={open} />);

    expect(screen.getByText('37 nodes · monitoring')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Chest clinic (Asia)' }));
    await waitFor(() => expect(open).toHaveBeenCalledWith('asia'));
    expect(calls[0].url).toBe('/api/networks/import');
    const file = (calls[0].init!.body as FormData).get('file') as File;
    expect(file.name).toBe('asia.net');
    expect(await file.text()).toContain('Dyspnoea');
    // marked as the example's copy, so this browser can reopen it (#1260, #1879)
    expect((calls[0].init!.body as FormData).get('example')).toBe('asia');
  });

  it('opening an example again reopens this browser\'s own unedited copy, not another import (#1879)', async () => {
    localStorage.clear(); // the test above opened this example too
    const { calls, fetcher } = service(() => Response.json({ id: 'asia-1', version: 1, ownerToken: 'tok', data: { warnings: [] } }, { status: 201 }));
    const open = vi.fn();
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={open} />);
    fireEvent.click(screen.getByRole('button', { name: 'Chest clinic (Asia)' }));
    await waitFor(() => expect(open).toHaveBeenCalledWith('asia-1'));
    expect(calls.filter((c) => c.url === '/api/networks/import')).toHaveLength(1);

    // the same browser comes back to the start page: the copy is asked for (version 1) and reopened; nothing is imported
    cleanup();
    render(<App messages={messagesFor('en')} fetcher={fetcher} open={open} />);
    fireEvent.click(screen.getByRole('button', { name: 'Chest clinic (Asia)' }));
    await waitFor(() => expect(open).toHaveBeenCalledTimes(2));
    expect(open).toHaveBeenLastCalledWith('asia-1');
    expect(calls.filter((c) => c.url === '/api/networks/import')).toHaveLength(1);
    expect(calls.some((c) => c.url === '/api/networks/asia-1')).toBe(true);
  });

  it('opens a new copy when this browser\'s copy has been edited, or this browser has none (#1879)', async () => {
    localStorage.clear(); // the test above left its own copy
    localStorage.setItem('unbbayes.recent', JSON.stringify([{ id: 'old', name: null, openedAt: '2026-12-15T10:00:00.000Z' }]));
    localStorage.setItem('unbbayes.example.old', 'asia');
    const { calls, fetcher } = service((): Response => Response.json({ id: 'fresh', version: 1, data: { warnings: [] } }, { status: 201 }));
    // GET /api/networks/old answers version 5: edited
    const edited = ((url: string, init?: RequestInit) =>
      url === '/api/networks/old' ? Promise.resolve(Response.json({ id: 'old', version: 5 })) : fetcher(url, init)) as unknown as typeof fetch;
    const open = vi.fn();
    render(<App messages={messagesFor('en')} fetcher={edited} open={open} />);
    fireEvent.click(screen.getByRole('button', { name: 'Chest clinic (Asia)' }));
    await waitFor(() => expect(open).toHaveBeenCalledWith('fresh'));
    expect(calls.filter((c) => c.url === '/api/networks/import')).toHaveLength(1);
    localStorage.clear();
  });

  it('a file dropped or picked is not marked as an example', async () => {
    const { calls, fetcher } = service(() => Response.json({ id: 'w', version: 1, data: { warnings: [] } }, { status: 201 }));
    const { container } = render(<App messages={messagesFor('en')} fetcher={fetcher} open={vi.fn()} />);
    const page = container.querySelector('.home-page')!;
    fireEvent.drop(page, { dataTransfer: { files: [new File(['net {}'], 'asia.net')] } });
    await waitFor(() => expect(calls).toHaveLength(1));
    expect((calls[0].init!.body as FormData).get('example')).toBeNull();
  });

  it('imports a file dropped anywhere on the page', async () => {
    const { calls, fetcher } = service(() => Response.json({ id: 'w', version: 1, data: { warnings: [] } }, { status: 201 }));
    const open = vi.fn();
    const { container } = render(<App messages={messagesFor('en')} fetcher={fetcher} open={open} />);

    const page = container.querySelector('.home-page')!;
    const file = new File(['net {}'], 'WetGrass.xml');
    fireEvent.dragOver(page, { dataTransfer: { files: [file] } });
    expect(page.className).toContain('dropping');
    fireEvent.drop(page, { dataTransfer: { files: [file] } });
    await waitFor(() => expect(open).toHaveBeenCalledWith('w'));
    expect(calls[0].url).toBe('/api/networks/import');
    expect(page.className).not.toContain('dropping');
  });
});
