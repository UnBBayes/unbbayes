import { cleanup, fireEvent, render, renderHook, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { messagesFor } from '../i18n';
import { GalleryCards, useGalleryModels, type ListedModel } from './GalleryCards';

const messages = messagesFor('en');
const listed = (id: string, name: string): ListedModel => ({ ref: `${id}@1`, id, version: 1, name, licence: 'the file\'s licence' });

const opened: [string, string | undefined][] = [];
vi.mock('../account/AccountProvider', () => ({
  useAccount: () => ({ state: 'off', notify: () => undefined, refused: () => false, goWith: (note: string, id?: string) => opened.push([note, id]) }),
}));

const noCopies = (async () => Response.json([])) as typeof fetch;

afterEach(cleanup);

describe('the gallery on the start page', () => {
  it('shows the smallest first, each with its page, size and licence', () => {
    render(<GalleryCards messages={messages} fetcher={noCopies} open={() => undefined} models={[listed('sachs', 'Sachs'), listed('new-one', 'New one'), listed('asia', 'Asia')]} />);
    const links = screen.getAllByRole('link');
    expect(links.map((a) => a.textContent)).toEqual(['Asia', 'Sachs', 'New one']);
    expect(links[0].getAttribute('href')).toBe('/g/asia@1');
    expect(screen.getAllByRole('listitem')[0].textContent).toContain(messages.nodeCount(8));
    // a model this page doesn't know has the server's licence, and no size
    expect(screen.getAllByRole('listitem')[2].textContent).toBe(`New onethe file's licenceOpen a copy`);
  });

  it('has the size of our own models that the catalogue lacks', () => {
    render(<GalleryCards messages={messages} fetcher={noCopies} open={() => undefined} models={[listed('base-rate', 'Base rate'), listed('oil', 'Oil')]} />);
    expect(screen.getAllByRole('listitem').map((li) => li.querySelector('a')!.textContent! + li.querySelector('p')!.textContent)).toEqual([
      `Base rate${messages.nodeCount(2)} · ${messages.gallery.licenceText.own}`,
      `Oil${messages.nodeCount(6)} · ${messages.gallery.licenceText.own}`,
    ]);
  });

  it('has no models where the server lists none or has no gallery', async () => {
    for (const answer of [Response.json([]), new Response('', { status: 404 }), Response.json({})]) {
      let asked = false;
      const fetcher = (async () => {
        asked = true;
        return answer;
      }) as typeof fetch;
      const { result, unmount } = renderHook(() => useGalleryModels(fetcher));
      await waitFor(() => expect(asked).toBe(true));
      expect(result.current).toBeNull();
      unmount();
    }
  });

  it('opens a copy in one click, and asks on the model page where there is a changed one, also one changed since', async () => {
    let copies = [{ id: 'mine', from: 'oil@1', lastChange: '2027-01-14T10:05:00Z', untouched: false }];
    const posted: string[] = [];
    const went: string[] = [];
    const fetcher = (async (url: string, init?: RequestInit) => {
      if (init?.method === 'POST') {
        posted.push(String(init.body));
        return Response.json({ id: 'new' });
      }
      if (url === '/api/gallery/asia%401') {
        return Response.json({ network: { evidence: { Smoking: {} } } });
      }
      return Response.json(url.endsWith('from=*') ? copies : copies.filter((c) => url.includes(c.from.split('@')[0])));
    }) as typeof fetch;
    render(<GalleryCards messages={messages} open={() => undefined} models={[listed('oil', 'Oil'), listed('asia', 'Asia')]} fetcher={fetcher} go={(to) => went.push(to)} />);
    fireEvent.click(await screen.findByRole('button', { name: `${messages.gallery.openCopyAsk}: Oil` }));
    expect(went).toEqual(['/g/oil@1?copy=1']);
    expect(screen.getByText(messages.gallery.youHaveCopy)).toBeTruthy();

    // changed in another tab since the start page asked: no new copy
    const asia = screen.getByRole('button', { name: `${messages.gallery.openModelCopy}: Asia` });
    copies = [...copies, { id: 'other', from: 'asia@1', lastChange: '2027-01-14T10:05:00Z', untouched: false }];
    fireEvent.click(asia);
    await waitFor(() => expect(went).toEqual(['/g/oil@1?copy=1', '/g/asia@1?copy=1']));
    expect(posted).toEqual([]);

    cleanup();
    copies = [];
    render(<GalleryCards messages={messages} open={() => undefined} models={[listed('asia', 'Asia')]} fetcher={fetcher} />);
    fireEvent.click(screen.getByRole('button', { name: `${messages.gallery.openModelCopy}: Asia` }));
    await waitFor(() => expect(opened).toEqual([[messages.gallery.copyWithEvidence, 'new']]));

    // an untouched copy there is: opened as it is, with no note and no new one
    cleanup();
    copies = [{ id: 'kept', from: 'asia@1', lastChange: '2027-01-14T10:05:00Z', untouched: true }];
    const reopened: string[] = [];
    posted.length = 0;
    render(<GalleryCards messages={messages} models={[listed('asia', 'Asia')]} fetcher={fetcher} open={(id) => reopened.push(id)} />);
    fireEvent.click(screen.getByRole('button', { name: `${messages.gallery.openModelCopy}: Asia` }));
    // the request is made, which keeps a guest's copy 7 more days; the server answers with the copy it has
    await waitFor(() => expect(reopened).toEqual(['new']));
    expect(posted).toHaveLength(1);
    expect(opened).toHaveLength(1);
  });
});
