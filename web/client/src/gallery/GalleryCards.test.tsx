import { cleanup, render, renderHook, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { messagesFor } from '../i18n';
import { GalleryCards, useGalleryModels, type ListedModel } from './GalleryCards';

const messages = messagesFor('en');
const listed = (id: string, name: string): ListedModel => ({ ref: `${id}@1`, id, version: 1, name, licence: 'the file\'s licence' });

afterEach(cleanup);

describe('the gallery on the start page', () => {
  it('shows the smallest first, each with its page, size and licence', () => {
    render(<GalleryCards messages={messages} models={[listed('sachs', 'Sachs'), listed('new-one', 'New one'), listed('asia', 'Asia')]} />);
    const links = screen.getAllByRole('link');
    expect(links.map((a) => a.textContent)).toEqual(['Asia', 'Sachs', 'New one']);
    expect(links[0].getAttribute('href')).toBe('/g/asia@1');
    expect(screen.getAllByRole('listitem')[0].textContent).toContain(messages.nodeCount(8));
    // a model this page doesn't know has the server's licence, and no size
    expect(screen.getAllByRole('listitem')[2].textContent).toBe(`New onethe file's licence`);
  });

  it('has the size of our own models that the catalogue lacks', () => {
    render(<GalleryCards messages={messages} models={[listed('base-rate', 'Base rate'), listed('oil', 'Oil')]} />);
    expect(screen.getAllByRole('listitem').map((li) => li.textContent)).toEqual([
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
});
