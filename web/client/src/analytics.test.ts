import { describe, expect, it } from 'vitest';
import { countUrl, countVisit, startVisitCount } from './analytics';

const ENDPOINT = 'https://unbbayes-web.goatcounter.com/count';

/** An image stand-in that records what was set. */
function fakeImage() {
  return { referrerPolicy: '', src: '' } as unknown as HTMLImageElement;
}

describe('visit count (#1398)', () => {
  it('sends nothing without an endpoint, or with one that is not a plain https address', () => {
    for (const bad of [undefined, '', 'not a url', 'http://x.example/count', `${ENDPOINT}?p=/x`, `${ENDPOINT}#a`, 'https://u:p@x.example/count']) {
      let made = 0;
      expect(countVisit(bad, () => (made++, fakeImage()))).toBe(false);
      expect(made).toBe(0);
    }
  });

  it('never puts the network id, or anything from the page address, in the count request', () => {
    // the page is a network's editor: its address carries the id, its only access key
    window.history.replaceState({}, '', '/?network=abc123&author=ana#abc123');
    document.title = 'Secret network abc123';
    Object.defineProperty(document, 'referrer', { value: 'https://web.unbbayes.org/?network=abc123', configurable: true });
    const image = fakeImage();

    expect(countVisit(ENDPOINT, () => image)).toBe(true);

    expect(image.src).toBe(`${ENDPOINT}?p=%2F&t=UnBBayes&r=`);
    expect(image.src).not.toContain('abc123');
    expect(image.src).not.toContain('network');
    expect(image.src).not.toContain('ana');
    expect(image.referrerPolicy).toBe('no-referrer');
  });

  it('counts only when /api/info names an endpoint', async () => {
    const calls: string[] = [];
    const info = (analytics?: string) =>
      ((url: string) => {
        calls.push(url);
        return Promise.resolve(Response.json({ service: 's', actions: [], staticBuffersOff: false, analytics }));
      }) as unknown as typeof fetch;
    const created: HTMLImageElement[] = [];
    const RealImage = window.Image;
    window.Image = class extends RealImage {
      constructor() {
        super();
        created.push(this);
      }
    } as typeof Image;
    try {
      startVisitCount(info(undefined));
      await new Promise((r) => setTimeout(r, 20));
      expect(created).toHaveLength(0);
      startVisitCount(info(ENDPOINT));
      await new Promise((r) => setTimeout(r, 20));
      expect(created).toHaveLength(1);
      expect(created[0].src).toBe(`${ENDPOINT}?p=%2F&t=UnBBayes&r=`);
    } finally {
      window.Image = RealImage;
    }
    expect(calls).toEqual(['/api/info', '/api/info']);
  });

  it('builds the URL from fixed values only', () => {
    expect(countUrl(ENDPOINT)).toBe(`${ENDPOINT}?p=%2F&t=UnBBayes&r=`);
  });
});
