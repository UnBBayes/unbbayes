// A gallery model's page (#1339): the editor shows the model, for looking only, and one click makes the copy.
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import { messagesFor } from '../i18n';
import { modelRef, type ModelAbout } from './model';
import { ModelPage } from './ModelPage';
import { staticSocket } from './staticSocket';

const messages = messagesFor('en');

// React Flow measures with these, which jsdom lacks
beforeAll(() => {
  globalThis.ResizeObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  };
  globalThis.DOMMatrixReadOnly = class {
    m22 = 1;
  } as unknown as typeof DOMMatrixReadOnly;
});

const served = {
  ref: 'base-rate@1',
  network: {
    name: 'Base rate (medical test)',
    nodes: [
      { name: 'Disease', type: 'chance', states: ['yes', 'no'], parents: [], children: ['Test'], x: 100, y: 100 },
      { name: 'Test', type: 'chance', states: ['positive', 'negative'], parents: ['Disease'], children: [], x: 100, y: 300 },
    ],
    edges: [{ from: 'Disease', to: 'Test' }],
    evidence: { Test: 'positive' },
  },
  tables: {},
};
const posteriors = [
  { node: 'Disease', states: ['yes', 'no'], probabilities: [0.077, 0.923] },
  { node: 'Test', states: ['positive', 'negative'], probabilities: [1, 0] },
];

function service(model: Response | null = null) {
  return vi.fn(async (url: RequestInfo | URL, options?: RequestInit) => {
    if (options?.method === 'POST') {
      return Response.json({ id: 'copy-1' }, { status: 201 });
    }
    if (String(url).endsWith('/actions/query')) {
      return Response.json({ data: { posteriors, probabilityOfEvidence: 0.10304 } });
    }
    return model ?? Response.json(served);
  });
}

describe('a gallery model page', () => {
  it('takes only a path with a version for a model', () => {
    expect(modelRef('/g/asia@1')).toBe('asia@1');
    expect(modelRef('/g/base-rate@12')).toBe('base-rate@12');
    for (const path of ['/g/asia', '/g/asia@0', '/g/asia@01', '/g/Asia@1', '/g/asia@1/x', '/n/asia@1', '/']) {
      expect(modelRef(path), path).toBeNull();
    }
  });

  it('shows the model for looking only and makes nothing until the click, then only one copy', async () => {
    const fetcher = service();
    render(<ModelPage messages={messages} model="base-rate@1" fetcher={fetcher} />);
    const button = await screen.findByRole('button', { name: messages.gallery.openModelCopy });
    expect(await screen.findByText('Gallery model, version 1')).toBeTruthy();
    expect(screen.getByRole('button', { name: messages.account.viewOnly })).toBeTruthy();
    // the reason is about a model everywhere, never about a shared network
    expect(screen.queryByText(messages.account.viewOnlyWhy)).toBeNull();
    expect(fetcher.mock.calls.filter(([, options]) => options?.method === 'POST')).toHaveLength(0);

    fireEvent.click(button);
    fireEvent.click(button);
    const posts = () => fetcher.mock.calls.filter(([, options]) => options?.method === 'POST');
    await waitFor(() => expect(posts()).toHaveLength(1));
    expect(JSON.parse(String(posts()[0][1]?.body))).toEqual({ from: 'base-rate@1' });

    // Back from the copy, out of the browser's cache: the button works again
    fireEvent(window, Object.assign(new Event('pageshow'), { persisted: true }));
    fireEvent.click(await screen.findByRole('button', { name: messages.gallery.openModelCopy }));
    await waitFor(() => expect(posts()).toHaveLength(2));
  });

  it('says whose model it is, and leaves the place to a selected node', async () => {
    const credited = { ...served, authors: 'A. Author', year: 1988, citation: 'A. Author. A paper. 1988.', licence: 'Some licence', source: 'javascript:alert(1)', changes: null };
    window.innerWidth = 1400;
    render(<ModelPage messages={messages} model="nothing-known@1" fetcher={service(Response.json(credited))} />);
    const panel = await screen.findByRole('complementary', { name: messages.gallery.aboutTitle });
    expect(panel.textContent).toContain('A. Author (1988)');
    expect(panel.textContent).toContain('Test = positive');
    expect(panel.textContent).toContain('Some licence');
    // only a web address is a link
    expect(panel.querySelector('a')).toBeNull();
    fireEvent.click(within(panel).getByRole('button', { name: messages.close }));
    expect(screen.queryByRole('complementary', { name: messages.gallery.aboutTitle })).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: messages.gallery.about }));
    expect(screen.getByRole('complementary', { name: messages.gallery.aboutTitle })).toBeTruthy();
  });

  it('says so when the beliefs could not be loaded, and tries again', async () => {
    let down = true;
    // a new one for each request: an answer's body can be read only once
    const ok = ((url: RequestInfo | URL, init?: RequestInit) => service(Response.json(served))(url, init)) as typeof fetch;
    const fetcher = ((url: RequestInfo | URL, init?: RequestInit) =>
      down && String(url).endsWith('/actions/query') ? Promise.resolve(new Response('', { status: 503 })) : ok(url, init)) as typeof fetch;
    render(<ModelPage messages={messages} model="base-rate@1" fetcher={fetcher} />);
    expect(await screen.findByText(messages.gallery.beliefsNotLoaded)).toBeTruthy();
    expect(document.body.textContent).not.toContain('503');
    down = false;
    fireEvent.click(screen.getByRole('button', { name: messages.gallery.tryAgain }));
    await waitFor(() => expect(screen.queryByText(messages.gallery.beliefsNotLoaded)).toBeNull());
  });

  it('offers the copy there is, and another one beside a changed copy', async () => {
    const posted: unknown[] = [];
    const ok = ((url: RequestInfo | URL, init?: RequestInit) => {
      if (String(url).startsWith('/api/networks?from=base-rate')) {
        return Promise.resolve(Response.json([{ id: 'mine', from: 'base-rate@1', lastChange: '2027-01-14T10:05:00Z', untouched: false }]));
      }
      if (init?.method === 'POST') {
        posted.push(JSON.parse(String(init.body)));
        return Promise.resolve(new Response('', { status: 503 }));
      }
      return service(Response.json(served))(url, init);
    }) as typeof fetch;
    render(<ModelPage messages={messages} model="base-rate@1" fetcher={ok} />);
    expect((await screen.findByRole('link', { name: messages.gallery.openYourCopy })).getAttribute('href')).toContain('network=mine');
    fireEvent.click(screen.getByRole('button', { name: messages.gallery.makeAnotherCopy }));
    await waitFor(() => expect(posted).toEqual([{ from: 'base-rate@1', reuse: false }]));
  });

  it('opens the copy that was untouched when the page asked, if it has been changed since, and makes none', async () => {
    let untouched = true;
    const posted: string[] = [];
    const opened: string[] = [];
    const ok = ((url: RequestInfo | URL, init?: RequestInit) => {
      if (String(url).startsWith('/api/networks?from=')) {
        return Promise.resolve(Response.json([{ id: 'mine', from: 'base-rate@1', lastChange: '2027-01-14T10:05:00Z', untouched }]));
      }
      if (init?.method === 'POST') {
        posted.push(String(init.body));
        return Promise.resolve(new Response('', { status: 503 }));
      }
      return service(Response.json(served))(url, init);
    }) as typeof fetch;
    render(<ModelPage messages={messages} model="base-rate@1" fetcher={ok} open={(id) => opened.push(id)} />);
    const button = await screen.findByRole('button', { name: messages.gallery.openYourCopy });
    untouched = false;
    fireEvent.click(button);
    await waitFor(() => expect(opened).toEqual(['mine']));
    expect(posted).toEqual([]);
  });

  it('asks for an untouched copy all the same, so that a guest\'s 7 days start again, and opens it', async () => {
    let untouched = true;
    const posted: string[] = [];
    const opened: string[] = [];
    const ok = ((url: RequestInfo | URL, init?: RequestInit) => {
      if (String(url).startsWith('/api/networks?from=')) {
        return Promise.resolve(Response.json([{ id: 'mine', from: 'base-rate@1', lastChange: '2027-01-14T10:05:00Z', untouched }]));
      }
      if (init?.method === 'POST') {
        posted.push(String(init.body));
        return Promise.resolve(Response.json({ id: 'mine' }));
      }
      return service(Response.json(served))(url, init);
    }) as typeof fetch;
    render(<ModelPage messages={messages} model="base-rate@1" fetcher={ok} open={(id) => opened.push(id)} />);
    const button = await screen.findByRole('button', { name: messages.gallery.openYourCopy });
    fireEvent.click(button);
    await waitFor(() => expect(opened).toEqual(['mine']));
    expect(posted).toHaveLength(1);
  });

  it('asks "Open a copy?" for a link with ?copy=1, and closing it makes nothing', async () => {
    const posted: string[] = [];
    const ok = ((url: RequestInfo | URL, init?: RequestInit) => {
      if (init?.method === 'POST') {
        posted.push(String(init.body));
      }
      return service(Response.json(served))(url, init);
    }) as typeof fetch;
    history.replaceState(null, '', '/g/base-rate@1?copy=1');
    render(<ModelPage messages={messages} model="base-rate@1" fetcher={ok} />);
    const question = await screen.findByRole('dialog');
    expect(question.textContent).toContain('Test = positive');
    fireEvent.keyDown(question, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(location.search).toBe('');
    expect(posted).toEqual([]);
    history.replaceState(null, '', '/');
  });

  it('offers no analysis of a model among the commands', async () => {
    render(<ModelPage messages={messages} model="base-rate@1" fetcher={service()} />);
    fireEvent.click(await screen.findByRole('button', { name: new RegExp(`^${messages.paletteOpen}`) }));
    // the commands are up: fitting the view is one of them
    expect(await screen.findByRole('option', { name: new RegExp(messages.fitView) })).toBeTruthy();
    for (const label of [messages.impactTab, messages.separationTab, messages.checkRun, messages.evaluationTab, messages.cmdImpact, messages.cmdSeparation]) {
      expect(screen.queryByRole('option', { name: new RegExp(label) }), label).toBeNull();
    }
  });

  it('says so when there is no such model, and offers to try again when the server cannot be asked', async () => {
    const gone = Response.json({ code: 'unknown_network', message: 'no such model' }, { status: 404 });
    const { unmount } = render(<ModelPage messages={messages} model="nothing@1" fetcher={service(gone)} />);
    expect(await screen.findByRole('heading', { name: messages.gallery.modelGone })).toBeTruthy();
    unmount();

    const broken = service(new Response('', { status: 503 }));
    render(<ModelPage messages={messages} model="asia@1" fetcher={broken} />);
    fireEvent.click(await screen.findByRole('button', { name: messages.gallery.tryAgain }));
    await waitFor(() => expect(broken.mock.calls.length).toBeGreaterThan(1));
  });

  it('answers the reads that the editor cannot make of a model with a refusal', async () => {
    const socket = staticSocket({ ref: 'x@1', version: 1, doc: { networkId: 'g/x@1', version: 1, name: 'x', nodes: [], edges: [], evidence: {}, defaultTables: [] }, about: {} as ModelAbout, beliefs: {}, utilities: null });
    const heard: { type: string }[] = [];
    socket.onmessage = (event) => heard.push(JSON.parse(String(event.data)));
    socket.send(JSON.stringify({ type: 'op', action: 'query', clientOpId: 'read-1' }));
    await waitFor(() => expect(heard.map((m) => m.type)).toEqual(['state', 'ready', 'beliefs', 'rejected']));
  });
});
