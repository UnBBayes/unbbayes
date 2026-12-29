import { describe, expect, it, vi } from 'vitest';

import { messagesFor } from '../i18n';
import { hasFiles, startFromFile, startNew, type StartDeps } from './startActions';

const en = messagesFor('en');
const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

function deps(answer: () => Response | Promise<Response>) {
  const go = vi.fn();
  const warn = vi.fn();
  const fetcher = vi.fn(async () => answer());
  return { go, warn, fetcher, deps: { fetcher: fetcher as unknown as typeof fetch, go, warn } as StartDeps };
}

describe('start actions (#1256)', () => {
  it('startNew goes to the new network, or says the service cannot be reached', async () => {
    const ok = deps(() => json(201, { id: 'n3', version: 1, data: {} }));
    expect(await startNew(en, ok.deps)).toBeNull();
    expect(ok.go).toHaveBeenCalledWith('n3');
    const down = deps(() => {
      throw new TypeError('network down');
    });
    expect(await startNew(en, down.deps)).toBe(en.unreachable);
    expect(down.go).not.toHaveBeenCalled();
  });

  it('startFromFile shows the reader\'s warnings, then goes to the network', async () => {
    const warned = deps(() => json(201, { id: 'n4', version: 1, data: { warnings: [{ message: 'a node was skipped' }] } }));
    expect(await startFromFile(new File(['x'], 'a.xml'), en, warned.deps)).toBeNull();
    expect(warned.warn.mock.calls[0][0]).toContain('a node was skipped');
    expect(warned.go).toHaveBeenCalledWith('n4');
    const clean = deps(() => json(201, { id: 'n5', version: 1, data: {} }));
    await startFromFile(new File(['x'], 'b.net'), en, clean.deps);
    expect(clean.warn).not.toHaveBeenCalled();
  });

  it('startFromFile refuses another kind of file without calling the service, and explains a refusal or a big file', async () => {
    const none = deps(() => json(201, { id: 'n6' }));
    expect(await startFromFile(new File(['x'], 'notes.txt'), en, none.deps)).toBe(en.unsupportedFile('notes.txt'));
    expect(none.fetcher).not.toHaveBeenCalled();
    const big = deps(() => json(413, { code: 'too_large', message: 'big' }));
    expect(await startFromFile(new File(['x'], 'c.xml'), en, big.deps)).toBe(en.fileTooLarge);
    const refused = deps(() => json(400, { code: 'unsupported_format', message: 'not a network', hint: 'Use XMLBIF.' }));
    expect(await startFromFile(new File(['x'], 'd.xml'), en, refused.deps)).toBe(en.serviceRefused('not a network', 'Use XMLBIF.'));
  });

  it('hasFiles is true only for a drag that carries files', () => {
    expect(hasFiles(['Files'])).toBe(true);
    expect(hasFiles(['text/plain'])).toBe(false);
    expect(hasFiles(undefined)).toBe(false);
  });
});
