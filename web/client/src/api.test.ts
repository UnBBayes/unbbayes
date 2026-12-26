import { messagesFor } from './i18n';
import { ServiceError, canDeleteHere, createNetwork, deleteNetwork, editorUrl, exportUrl, importNetwork, importWarnings, ownUneditedCopy, ownerToken, restoreNetwork } from './api';

/** A fetch that records each call and answers with {@code response}. */
function recording(response: () => Response) {
  const calls: { url: string; init: RequestInit }[] = [];
  const fetcher = ((url: string, init: RequestInit) => {
    calls.push({ url, init });
    return Promise.resolve(response());
  }) as unknown as typeof fetch;
  return { calls, fetcher };
}

const created = { id: 'n7', version: 1, summary: 'Untitled has 0 nodes.', data: {} };

describe('createNetwork', () => {
  it('posts the name as JSON and returns the new network', async () => {
    const { calls, fetcher } = recording(() => Response.json(created, { status: 201 }));
    expect(await createNetwork('Untitled', fetcher)).toEqual(created);
    expect(calls).toHaveLength(1);
    expect(calls[0].url).toBe('/api/networks');
    expect(calls[0].init.method).toBe('POST');
    expect(JSON.parse(calls[0].init.body as string)).toEqual({ name: 'Untitled' });
    expect((calls[0].init.headers as Record<string, string>)['Content-Type']).toBe('application/json');
  });
});

describe('importNetwork', () => {
  it('sends the file as the multipart part "file", with its name', async () => {
    const { calls, fetcher } = recording(() => Response.json({ ...created, data: { warnings: [{ code: 'c', node: null, line: 3, message: 'w1' }] } }, { status: 201 }));
    const file = new File(['net {}'], 'asia.net', { type: 'text/plain' });
    const network = await importNetwork(file, fetcher);
    expect(calls[0].url).toBe('/api/networks/import');
    expect(calls[0].init.method).toBe('POST');
    const body = calls[0].init.body as FormData;
    expect(body).toBeInstanceOf(FormData);
    expect((body.get('file') as File).name).toBe('asia.net');
    expect(importWarnings(network, messagesFor('en'))).toEqual(['w1']);
    // an ordinary import names no example
    expect(body.get('example')).toBeNull();
  });

  it('names the start-page example it opens, so the copy is marked as that example\'s (#1260, #1879)', async () => {
    const { calls, fetcher } = recording(() => Response.json({ ...created, data: { warnings: [] } }, { status: 200 }));
    await importNetwork(new File(['net {}'], 'asia.net'), fetcher, 'asia');
    expect((calls[0].init.body as FormData).get('example')).toBe('asia');
  });

  it('turns the service error body into a ServiceError', async () => {
    const { fetcher } = recording(() =>
      Response.json({ code: 'unsupported_format', message: 'cannot read .bif', hint: 'Use .net.' }, { status: 400 }),
    );
    const error = await importNetwork(new File([''], 'a.net'), fetcher).catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ServiceError);
    expect(error).toMatchObject({ status: 400, code: 'unsupported_format', message: 'cannot read .bif', hint: 'Use .net.' });
  });

  it('gives a code from the HTTP status when the body is not an error', async () => {
    const { fetcher } = recording(() => new Response('<html>too big</html>', { status: 413, statusText: 'Payload Too Large' }));
    const error = await importNetwork(new File([''], 'a.net'), fetcher).catch((e: unknown) => e);
    expect(error).toMatchObject({ status: 413, code: 'http_413', message: 'Payload Too Large', hint: null });
  });
});

describe('importWarnings', () => {
  it('reads the server\'s warnings in the language of the page, and is empty without any (#4119)', () => {
    const warnings = [{ code: 'c', node: 'A', line: 3, message: 'a table', messagePt: 'uma tabela' }, { message: 'only English' }, null, 3];
    const network = { id: 'n', version: 1, data: { warnings } };
    expect(importWarnings(network, messagesFor('en'))).toEqual(['a table', 'only English']);
    expect(importWarnings(network, messagesFor('pt'))).toEqual(['uma tabela', 'only English']);
    expect(importWarnings({ id: 'n', version: 1 }, messagesFor('en'))).toEqual([]);
  });
});

describe('URLs', () => {
  it('escapes the network id', () => {
    expect(exportUrl('a b/c', 'xml')).toBe('/api/networks/a%20b%2Fc/export?format=xml');
    expect(exportUrl('n1', 'net.gz')).toBe('/api/networks/n1/export?format=net.gz');
    expect(editorUrl('a&b')).toBe('?network=a%26b');
  });
});

describe('owner tokens (#1283)', () => {
  afterEach(() => localStorage.clear());

  it('keeps the token the service gives once, and sends it to delete and restore', async () => {
    const seen: { url: string; init?: RequestInit }[] = [];
    const fetcher = ((url: string, init?: RequestInit) => {
      seen.push({ url, init });
      if (url === '/api/networks') {
        return Promise.resolve(Response.json({ id: 'n9', version: 1, ownerToken: 'secret-9' }, { status: 201 }));
      }
      return Promise.resolve(new Response(null, { status: url.endsWith('/restore') ? 200 : 204 }));
    }) as unknown as typeof fetch;

    expect(ownerToken('n9')).toBeNull();
    await createNetwork('N', fetcher);
    expect(ownerToken('n9')).toBe('secret-9');
    await deleteNetwork('n9', fetcher);
    await restoreNetwork('n9', fetcher);
    expect(seen.slice(1).map((c) => (c.init?.headers as Record<string, string>)['X-Owner-Token'])).toEqual([
      'secret-9',
      'secret-9',
    ]);
  });

  it('sends no token for a network another browser made, and reports the refusal', async () => {
    const fetcher = (() =>
      Promise.resolve(Response.json({ code: 'not_owner', message: 'not yours', hint: null }, { status: 403 }))) as unknown as typeof fetch;
    await expect(deleteNetwork('other', fetcher)).rejects.toMatchObject({ status: 403, code: 'not_owner' });
  });
});

describe('canDeleteHere (#1283)', () => {
  afterEach(() => localStorage.clear());

  it('offers Delete only with the token, and not on an unedited example copy', async () => {
    expect(canDeleteHere('n1', 3)).toBe(false);
    const fetcher = (() =>
      Promise.resolve(Response.json({ id: 'n1', version: 1, ownerToken: 't1' }, { status: 201 }))) as unknown as typeof fetch;
    await importNetwork(new File(['net {}'], 'asia.net'), fetcher, 'asia');
    expect(canDeleteHere('n1', 1)).toBe(false);
    expect(canDeleteHere('n1', 2)).toBe(true);
    localStorage.setItem('unbbayes.owner.n2', 't2');
    expect(canDeleteHere('n2', 1)).toBe(true);
  });
});

describe('ownUneditedCopy (#1879)', () => {
  afterEach(() => localStorage.clear());

  /** Remembers a network as this browser's copy of an example, newest last opened first. */
  function remember(id: string, example: string | null) {
    const recent = JSON.parse(localStorage.getItem('unbbayes.recent') ?? '[]');
    localStorage.setItem('unbbayes.recent', JSON.stringify([{ id, name: null, openedAt: '2026-12-15T10:00:00.000Z' }, ...recent]));
    if (example) {
      localStorage.setItem('unbbayes.example.' + id, example);
    }
  }

  it('is this browser\'s own copy of that example, while it is still at version 1', async () => {
    remember('mine', 'asia');
    const { calls, fetcher } = recording(() => Response.json({ id: 'mine', version: 1 }));
    expect(await ownUneditedCopy('asia', fetcher)).toBe('mine');
    expect(calls[0].url).toBe('/api/networks/mine');
  });

  it('is a guest\'s copy too, whose import answers without an owner token (#1348)', async () => {
    const { fetcher } = recording(() => Response.json({ ...created, id: 'guests' }, { status: 201 }));
    await importNetwork(new File(['net {}'], 'asia.net'), fetcher, 'asia');
    expect(ownerToken('guests')).toBeNull();
    expect(await ownUneditedCopy('asia', recording(() => Response.json({ id: 'guests', version: 1 })).fetcher)).toBe('guests');
  });

  it('is none once the copy has been edited, for another example, or for a network this browser did not open as an example', async () => {
    remember('edited', 'asia');
    const edited = recording(() => Response.json({ id: 'edited', version: 3 }));
    expect(await ownUneditedCopy('asia', edited.fetcher)).toBeNull();

    localStorage.clear();
    remember('sprinkler-copy', 'sprinkler');
    remember('plain', null);
    const other = recording(() => Response.json({ version: 1 }));
    expect(await ownUneditedCopy('asia', other.fetcher)).toBeNull();
    // only networks this browser opened as that example are asked about: none here
    expect(other.calls).toHaveLength(0);
  });

  it('is none when the service no longer has the copy, or cannot be reached', async () => {
    remember('gone', 'asia');
    expect(await ownUneditedCopy('asia', recording(() => new Response('', { status: 404 })).fetcher)).toBeNull();
    const down = (() => Promise.reject(new Error('offline'))) as unknown as typeof fetch;
    expect(await ownUneditedCopy('asia', down)).toBeNull();
  });
});
