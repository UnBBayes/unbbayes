// Opening gallery models and files at any address (#1800). The sources are mocked; e2e/gallery.e2e.ts uses the real server.
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { AccountProvider } from '../account/AccountProvider';
import { App } from '../App';
import { openedUrl } from '../api';
import { messagesFor } from '../i18n';
import { FetchError, GALLERY, checkPicked, checkSha256, credit, fetchBytes, fileNameOf, findModel, isHttps, origin } from './gallery';
import { GalleryDialog } from './GalleryDialog';
import { readOpened } from './OpenedToast';

const repo = (file: string) => new Uint8Array(readFileSync(`../../${file}`));
const water = findModel('water')!;
const asia = findModel('asia')!;
const text = (s: string) => new TextEncoder().encode(s) as Uint8Array<ArrayBuffer>;
const hash = (b: Uint8Array) => createHash('sha256').update(b).digest('hex');

/** A model whose pins are these bytes', so a test needs no copy of a file we may not keep. */
const pinned = (packed: string, unpacked: string) => ({ ...water, sha256: hash(text(packed)), sha256Unpacked: hash(text(unpacked)) });

type Answer = () => Response | Promise<Response>;
/** The service (imports work) and one outside source. */
function web(source: Answer, imported: Answer = () => Response.json({ id: 'n1', version: 1 })) {
  const calls: { url: string; init?: RequestInit }[] = [];
  const fetcher = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    calls.push({ url, init });
    if (url === '/api/networks/import') return imported();
    if (url.startsWith('/api/')) return Response.json(url === '/api/info' ? { service: 's', actions: [] } : []);
    return source();
  }) as unknown as typeof fetch;
  return { fetcher, calls, names: () => calls.filter((c) => c.init?.method === 'PATCH').map((c) => JSON.parse(String(c.init!.body)).name), files: () => calls.filter((c) => c.url === '/api/networks/import').map((c) => (c.init!.body as FormData).get('file') as File) };
}
const refuse = () => Promise.reject(new TypeError('Failed to fetch'));
/** Ten bytes, and then the connection is lost. */
const cut = () => {
  let sent = false;
  return new Response(
    new ReadableStream({
      pull(controller) {
        if (sent) controller.error(new TypeError('network error'));
        else controller.enqueue(new Uint8Array(10));
        sent = true;
      },
    }),
  );
};

function show(w: ReturnType<typeof web>, model: typeof water | null = null, locale: 'en' | 'pt' = 'en') {
  const onOpened = vi.fn();
  const onClose = vi.fn();
  const view = render(<GalleryDialog messages={messagesFor(locale)} fetcher={w.fetcher} model={model} onOpened={onOpened} onClose={onClose} />);
  const pick = (file: File) => fireEvent.change(view.container.querySelector('input[type="file"]')!, { target: { files: [file] } });
  return { ...view, onOpened, onClose, pick };
}

afterEach(cleanup);

describe('the catalogue in the client', () => {
  it('offers our own copy of the seven models we may share, each the file its SHA-256 names', () => {
    const ours = GALLERY.filter((m) => origin(m).ours);
    expect(ours.map((m) => m.id).sort()).toEqual(['alarm', 'asia', 'child', 'hailfinder', 'insurance', 'sachs', 'win95pts']);
    for (const model of ours) {
      expect(hash(repo(model.copy!.file)), model.id).toBe(origin(model).sha256);
    }
  });

  it('sends the four we only link to to their source', () => {
    const linked = GALLERY.filter((m) => !origin(m).ours);
    expect(linked.map((m) => m.id).sort()).toEqual(['andes', 'hepar2', 'mildew', 'water']);
    for (const model of linked) {
      expect(origin(model)).toEqual({ url: model.url, sha256: model.sha256, fileName: `${model.id}.net.gz`, ours: false });
      expect(new URL(model.url).host).toBe('www.bnlearn.com');
    }
  });
});

describe('fetchBytes', () => {
  it('sends the source no cookie and no referrer', async () => {
    const w = web(() => new Response('net {}'));
    await fetchBytes('https://x.org/a.net', { fetcher: w.fetcher, maxBytes: 100 });
    expect(w.calls[0].init).toMatchObject({ credentials: 'omit', referrerPolicy: 'no-referrer' });
  });

  it.each([
    ['no answer the page can read', refuse, true, { kind: 'blocked' }],
    ['a browser that is offline', refuse, false, { kind: 'offline' }],
    ['a connection lost part-way', cut, true, { kind: 'broken' }],
    ['a browser that goes offline part-way', cut, false, { kind: 'offline' }],
    ['an error status', () => new Response('', { status: 404 }), true, { kind: 'down', status: 404 }],
    ['more than the limit', () => new Response('x'.repeat(101)), true, { kind: 'too-large' }],
  ] as const)('tells %s', async (_, source, online, problem) => {
    const w = web(source as Answer);
    const connected = vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(online);
    const error = await fetchBytes('https://x.org/a.net', { fetcher: w.fetcher, maxBytes: 100 }).catch((e: unknown) => e);
    expect(error).toBeInstanceOf(FetchError);
    expect((error as FetchError).problem).toEqual(problem);
    connected.mockRestore();
  });
});

describe('the checks', () => {
  it('passes the expected bytes and refuses any other', async () => {
    await checkSha256(text('abc'), hash(text('abc')));
    await expect(checkSha256(text('abd'), hash(text('abc')))).rejects.toMatchObject({ problem: { kind: 'mismatch' } });
  });

  it('takes a picked file packed or unpacked, by its content and not its name', async () => {
    const model = pinned('packed', 'unpacked');
    expect(await checkPicked(text('packed'), model)).toBe('water.net.gz');
    expect(await checkPicked(text('unpacked'), model)).toBe('water.net');
    await expect(checkPicked(text('other'), model)).rejects.toMatchObject({ problem: { kind: 'mismatch' } });
  });

  it('refuses when the browser cannot compute a SHA-256', async () => {
    vi.stubGlobal('crypto', {});
    await expect(checkSha256(text('abc'), '')).rejects.toMatchObject({ problem: { kind: 'cannot-check' } });
    vi.unstubAllGlobals();
  });

  it('reads the file name and the scheme of an address', () => {
    expect(fileNameOf('https://x.org/a/My%20net.NET.gz?raw=1')).toBe('My net.NET.gz');
    expect(fileNameOf('https://x.org/a.pdf')).toBeNull();
    expect(fileNameOf('nonsense')).toBeNull();
    expect([isHttps('https://x.org/a.net'), isHttps('http://x.org/a.net'), isHttps('javascript:alert(1)')]).toEqual([true, false, false]);
  });
});

describe('the dialog', () => {
  it.each([
    ['offline', refuse, false, "You're offline. Connect and try again."],
    ['cut off part-way', cut, true, 'The connection was lost before the whole file arrived. Try again.'],
  ] as const)('a download that is %s can be tried again', async (_, fails, online, message) => {
    let up = false;
    const w = web(() => (up ? new Response('packed') : fails()));
    const model = pinned('packed', 'unpacked');
    const connected = vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(online);
    const { onOpened } = show(w, model);
    fireEvent.click(screen.getByRole('button', { name: 'Open model' }));
    expect((await screen.findByRole('alert')).textContent).toBe(message);
    connected.mockRestore();
    up = true;
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    await waitFor(() => expect(onOpened).toHaveBeenCalledWith('n1', model));
  });

  it('says whose copy opens before it says how "this copy" differs', () => {
    show(web(refuse), GALLERY.find((m) => m.id === 'win95pts')!);
    const own = screen.getByText(/UnBBayes's own copy/);
    const differs = screen.getByText(/^This copy comes from bnlearn/);
    expect(own.compareDocumentPosition(differs) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('shows the licence and credit first, and fetches nothing until Open model', async () => {
    const w = web(() => new Response(repo('examples/bn/net/asia.net')));
    const { onOpened } = show(w, asia);
    expect(screen.getByRole('dialog', { name: 'Open "Asia (chest clinic)"' })).toBeTruthy();
    expect(screen.getByText(/Spiegelhalter/)).toBeTruthy();
    expect(screen.getByText("UnBBayes's own file, LGPL")).toBeTruthy();
    expect(screen.getByText(/This model comes with UnBBayes/)).toBeTruthy();
    expect(screen.getByRole('link', { name: /UnBBayes's own example/ }).getAttribute('href')).toBe('https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/asia.net');
    expect(screen.queryByText(/downloads the file from the source/)).toBeNull();
    const go = screen.getByRole('button', { name: 'Open model' });
    // the dialog moves the focus in an effect, which can run just after the button shows (#3453)
    await waitFor(() => expect(document.activeElement).toBe(go));
    expect(w.calls).toEqual([]);
    fireEvent.click(go);
    await waitFor(() => expect(onOpened).toHaveBeenCalledWith('n1', asia));
    expect(w.files()[0].name).toBe('asia.net');
    expect(w.names()).toEqual(['Asia (chest clinic)']);
  });

  it('says that our own copy is damaged, or did not load', async () => {
    let answer: Answer = refuse;
    const w = web(() => answer());
    show(w, asia);
    fireEvent.click(screen.getByRole('button', { name: 'Open model' }));
    expect(screen.getByText('Opening…')).toBeTruthy();
    expect((await screen.findByRole('alert')).textContent).toContain("couldn't load its copy");
    expect(screen.queryByRole('button', { name: 'Open a file…' })).toBeNull();
    answer = () => new Response('net { changed }');
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    await waitFor(() => expect(screen.getByRole('alert').textContent).toContain('is damaged'));
    expect(screen.getByRole('link', { name: /Report it/ })).toBeTruthy();
    expect(screen.queryByRole('link', { name: /View source/ })).toBeNull();
    expect(w.files()).toEqual([]);
  });

  it('does not import a file that fails its check, and offers the source and a report', async () => {
    const w = web(() => new Response('net { changed }'));
    const { onOpened } = show(w, water);
    fireEvent.click(screen.getByRole('button', { name: 'Open model' }));
    expect((await screen.findByRole('alert')).textContent).toContain("isn't the one we expected");
    expect(screen.getByRole('link', { name: /View source/ }).getAttribute('href')).toBe(water.sourcePage);
    expect(screen.getByRole('link', { name: /Report it/ }).getAttribute('href')).toContain('github.com/UnBBayes/unbbayes/issues/new?title=');
    expect(w.files()).toEqual([]);
    expect(onOpened).not.toHaveBeenCalled();
  });

  it('a source that is down can be tried again', async () => {
    let up = false;
    const w = web(() => (up ? new Response('packed') : new Response('', { status: 503 })));
    const model = pinned('packed', 'unpacked');
    const { onOpened } = show(w, model);
    fireEvent.click(screen.getByRole('button', { name: 'Open model' }));
    expect((await screen.findByRole('alert')).textContent).toContain("The source didn't answer (503)");
    up = true;
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    await waitFor(() => expect(onOpened).toHaveBeenCalledWith('n1', model));
  });

  it('a source that refuses other sites: the user downloads the file, and we check the one they pick', async () => {
    const w = web(refuse);
    const model = pinned('packed', 'unpacked');
    const { onOpened, pick } = show(w, model);
    fireEvent.click(screen.getByRole('button', { name: 'Open model' }));
    expect((await screen.findByRole('alert')).textContent).toContain("the source may not allow it");
    expect(screen.getByRole('link', { name: /Source page/ }).getAttribute('href')).toBe(model.sourcePage);
    pick(new File(['unpacked'], 'water (1).net'));
    await waitFor(() => expect(onOpened).toHaveBeenCalledWith('n1', model));
    expect(w.files()[0].name).toBe('water.net');
  });

  it("a picked file that is not the model's opens only as the user's own, without the model's credit", async () => {
    const w = web(refuse);
    const { onOpened, pick } = show(w, pinned('packed', 'unpacked'));
    fireEvent.click(screen.getByRole('button', { name: 'Open model' }));
    await screen.findByRole('button', { name: 'Open a file…' });
    pick(new File(['other'], 'mine.net'));
    const anyway = await screen.findByRole('button', { name: 'Open it anyway' });
    expect(screen.getByRole('alert').textContent).toContain('expected for Water (wastewater treatment)');
    await waitFor(() => expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Choose another file…' })));
    expect(w.files()).toEqual([]);
    fireEvent.click(anyway);
    await waitFor(() => expect(onOpened).toHaveBeenCalledWith('n1', null));
    expect(w.files()[0].name).toBe('mine.net');
    expect(w.names()).toEqual([]); // it keeps its own name
  });

  it.each([
    ['only a guest may not open', 300 * 1024, /Guests can import files up to 256 KB/],
    ['nobody may open', 6 * 1024 * 1024, /The file is larger than 5 MB/],
  ])('a picked file %s', async (_, size, said) => {
    const guest = {
      signedIn: false,
      providers: [{ id: 'google', name: 'Google' }],
      guest: {
        networksUsed: 0,
        keptDays: 7,
        limits: { networks: 3, nodes: 50, compileCells: 1, importBytes: 262_144 },
        signedInLimits: { networks: 200, nodes: 1000, compileCells: 10, importBytes: 5 * 1024 * 1024 },
      },
    };
    const w = web(refuse);
    const fetcher = ((url: string, init?: RequestInit) => {
      if (url === '/api/account') return Promise.resolve(Response.json(guest));
      if (url === '/api/info') return Promise.resolve(Response.json({ service: 's', actions: [], signIn: true }));
      return w.fetcher(url, init);
    }) as typeof fetch;
    const view = render(
      <AccountProvider messages={messagesFor('en')} fetcher={fetcher}>
        <App messages={messagesFor('en')} fetcher={fetcher} path="/open" gallery="mildew" />
      </AccountProvider>,
    );
    fireEvent.click(await screen.findByRole('button', { name: 'Open model' }));
    await screen.findByRole('button', { name: 'Open a file…' });
    const input = view.container.ownerDocument.querySelector('[role="dialog"] input[type="file"]')!;
    fireEvent.change(input, { target: { files: [new File([new Uint8Array(size)], 'mildew.net')] } });
    expect(await screen.findByText(said)).toBeTruthy();
    expect(screen.getAllByRole('dialog')).toHaveLength(1);
    expect(w.files()).toEqual([]);
  });

  it('opens any https address, always with the warning in view, and refuses others before fetching', async () => {
    const w = web(() => new Response('net {}'));
    const { onOpened } = show(w);
    expect(screen.getByText(/opens without a check/)).toBeTruthy();
    const field = screen.getByRole('textbox', { name: 'URL' });
    const submit = () => fireEvent.click(screen.getByRole('button', { name: 'Open' }));
    fireEvent.change(field, { target: { value: 'http://x.org/a.net' } });
    submit();
    expect(screen.getByRole('alert').textContent).toContain('https://');
    fireEvent.change(field, { target: { value: 'https://x.org/a.pdf' } });
    submit();
    expect(screen.getByRole('alert').textContent).toContain('.net, .net.gz, .dne, .xml');
    expect(w.calls).toEqual([]);
    fireEvent.change(field, { target: { value: ' https://x.org/a.net ' } });
    submit();
    await waitFor(() => expect(onOpened).toHaveBeenCalledWith('n1', null));
  });

  it('says why the service could not read a file, and which formats it reads', async () => {
    const w = web(() => new Response('junk'), () => Response.json({ code: 'import_failed', message: 'could not read a.net: line 1 is not NET' }, { status: 422 }));
    show(w);
    fireEvent.change(screen.getByRole('textbox', { name: 'URL' }), { target: { value: 'https://x.org/a.net' } });
    fireEvent.click(screen.getByRole('button', { name: 'Open' }));
    expect((await screen.findByRole('alert')).textContent).toBe("UnBBayes couldn't read this file: line 1 is not NET. It reads .net, .net.gz, .dne, .xml.");
  });

  it('shows the reader’s warnings before going on', async () => {
    const w = web(() => new Response('net {}'), () => Response.json({ id: 'n1', version: 1, data: { warnings: [{ message: 'table of B is empty' }] } }));
    const { onOpened } = show(w);
    fireEvent.change(screen.getByRole('textbox', { name: 'URL' }), { target: { value: 'https://x.org/a.net' } });
    fireEvent.click(screen.getByRole('button', { name: 'Open' }));
    expect(await screen.findByText('table of B is empty')).toBeTruthy();
    expect(onOpened).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Open the network' }));
    expect(onOpened).toHaveBeenCalledWith('n1', null);
  });

  it('Escape during a download stops it and opens nothing', async () => {
    let stopped = false;
    const fetcher = ((_: string, init?: RequestInit) =>
      new Promise((_resolve, reject) => init?.signal?.addEventListener('abort', () => ((stopped = true), reject(init.signal!.reason))))) as typeof fetch;
    const onClose = vi.fn();
    const onOpened = vi.fn();
    const view = render(<GalleryDialog messages={messagesFor('en')} fetcher={fetcher} model={water} onOpened={onOpened} onClose={onClose} />);
    fireEvent.click(screen.getByRole('button', { name: 'Open model' }));
    expect(screen.getByText(/Downloading from www.bnlearn.com/)).toBeTruthy();
    fireEvent.keyDown(screen.getByRole('dialog'), { key: 'Escape' });
    expect(onClose).toHaveBeenCalled();
    view.unmount();
    expect(stopped).toBe(true);
    expect(onOpened).not.toHaveBeenCalled();
  });

  it('finds a model by name or author, with a link to its source, in Portuguese too', () => {
    show(web(refuse), null, 'pt');
    fireEvent.change(screen.getByRole('textbox', { name: 'Buscar modelos…' }), { target: { value: 'onisko' } });
    expect(screen.getAllByRole('listitem')).toHaveLength(1);
    expect(screen.getByRole('link', { name: /Fonte de HEPAR II/ })).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: /HEPAR II/ }));
    expect(screen.getByRole('dialog', { name: 'Abrir "HEPAR II"' })).toBeTruthy();
    expect(screen.getByText(/para uso próprio; cite o artigo/)).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Abrir modelo' })).toBeTruthy();
  });
});

describe('the page', () => {
  beforeEach(() => localStorage.clear());

  it('a gallery link opens the start page on that model, and closing it leaves the start page', async () => {
    render(<App messages={messagesFor('en')} fetcher={web(refuse).fetcher} path="/open" gallery="win95pts" />);
    expect(await screen.findByText(/differs from the original model in 269 of 574/)).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByRole('dialog')).toBeNull();
    // both places on the start page then open the list (#4042)
    for (const name of ['From the gallery or a URL…', 'From a URL…']) {
      fireEvent.click(screen.getByRole('button', { name }));
      expect(within(screen.getByRole('dialog')).getAllByRole('listitem').length).toBeGreaterThanOrEqual(11);
      fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
      expect(screen.queryByRole('dialog')).toBeNull();
    }
  });

  it('a link to a model we do not have says so and offers the list', async () => {
    render(<App messages={messagesFor('en')} fetcher={web(refuse).fetcher} path="/open" gallery="nope" />);
    expect((await screen.findByRole('alert')).textContent).toContain("isn't in this gallery");
  });

  it('the credit travels to the new page in its address, once', () => {
    expect(openedUrl('n 1', 'asia')).toBe('/?network=n%201&opened=asia');
    expect(openedUrl('n1', null)).toBe('/?network=n1');
    expect(readOpened('https://w.org/?network=n1&opened=asia')).toEqual({ opened: asia, url: 'https://w.org/?network=n1' });
    expect(readOpened('https://w.org/?network=n1&opened=%3Cb%3E')).toEqual({ opened: null, url: 'https://w.org/?network=n1' });
    expect(messagesFor('pt').gallery.opened(asia.title, credit(asia, 'e'))).toContain('foi aberto. Crédito: S. L. Lauritzen e D. J. Spiegelhalter (1988).');
  });
});
