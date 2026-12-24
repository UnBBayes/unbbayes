// Opening a gallery model, or a file at any address, in the web editor (#1800). The download happens in the
// visitor's browser only, never on our server, which has no endpoint for it (NoGalleryProxyTest).

import { IMPORT_EXTENSIONS } from '../api';
import entries from './catalogue.json';

/** A gallery model: what tools/gallery/write_web_catalogue.py writes from catalogue.py. */
export interface GalleryModel {
  id: string;
  title: string;
  nodes: number;
  authors: string;
  year: number | null;
  citation: string;
  doi: string | null;
  /** The page where the model is published. */
  sourcePage: string;
  /** The source's file, and the SHA-256 of its bytes. */
  url: string;
  sha256: string;
  /** The SHA-256 of the .net inside it, for a model that we only link to. */
  sha256Unpacked: string | null;
  licence: 'own' | 'permitted' | 'not-stated';
  /** The repository's copy, for a model whose file we may share. */
  copy: { file: string; sha256: string } | null;
  differs: { en: string; pt: string } | null;
}

export const GALLERY = entries as GalleryModel[];

export function findModel(id: string | null): GalleryModel | null {
  return GALLERY.find((m) => m.id === id) ?? null;
}

/** "Lauritzen and Spiegelhalter (1988)", without the year when the model has none. */
export function credit(model: GalleryModel, and = 'and'): string {
  const authors = model.authors.replace(/ and /g, ` ${and} `);
  return model.year ? `${authors} (${model.year})` : authors;
}

/** Why a file could not be fetched or did not pass its check. */
export type FetchProblem =
  | { kind: 'mismatch' }
  /** The source answered with an error (`status`), or not at all (null). */
  | { kind: 'down'; status: number | null }
  /** The source answers, but does not let a page of another site read its files (CORS). */
  | { kind: 'blocked' }
  /** `everyone`: larger than anybody may open, not only a guest. */
  | { kind: 'too-large'; everyone?: true }
  /** The browser cannot compute a SHA-256: it does so only on https or localhost pages. */
  | { kind: 'cannot-check' };

export class FetchError extends Error {
  constructor(readonly problem: FetchProblem) {
    super(problem.kind);
    this.name = 'FetchError';
  }
}

export interface FetchOptions {
  fetcher?: typeof fetch;
  signal?: AbortSignal;
  maxBytes: number;
  /** Called with the bytes read so far. */
  onProgress?: (bytes: number) => void;
}

/** Nothing about the visitor goes to the source: no cookie, and no address of the page. */
const PRIVATE: RequestInit = { credentials: 'omit', referrerPolicy: 'no-referrer' };

/**
 * Whether anything answers at an address that `fetch` could not read. A browser reports a refused cross-site read
 * and a dead server alike; a "no-cors" request tells them apart, since it succeeds, unreadable, when the server answers.
 */
async function answers(url: string, fetcher: typeof fetch, signal?: AbortSignal): Promise<boolean> {
  const probe = new AbortController();
  const stop = () => probe.abort();
  signal?.addEventListener('abort', stop);
  try {
    await fetcher(url, { ...PRIVATE, mode: 'no-cors', signal: probe.signal });
    return true;
  } catch {
    return false;
  } finally {
    signal?.removeEventListener('abort', stop);
    probe.abort(); // the headers were enough: do not download the file
  }
}

/** Downloads a file in the browser. Throws a FetchError, or the AbortError when `signal` stops it. */
export async function fetchBytes(url: string, options: FetchOptions): Promise<Uint8Array<ArrayBuffer>> {
  const { fetcher = fetch, signal, maxBytes, onProgress } = options;
  let response: Response;
  try {
    response = await fetcher(url, { ...PRIVATE, signal });
  } catch (error) {
    signal?.throwIfAborted();
    if (!(error instanceof TypeError)) {
      throw error;
    }
    const reachable = await answers(url, fetcher, signal);
    signal?.throwIfAborted();
    throw new FetchError(reachable ? { kind: 'blocked' } : { kind: 'down', status: null });
  }
  if (!response.ok) {
    throw new FetchError({ kind: 'down', status: response.status });
  }
  const parts: Uint8Array[] = [];
  let size = 0;
  const reader = response.body?.getReader();
  try {
    while (reader) {
      const { done, value } = await reader.read();
      if (done) {
        break;
      }
      size += value.length;
      if (size > maxBytes) {
        void reader.cancel().catch(() => undefined);
        throw new FetchError({ kind: 'too-large' });
      }
      parts.push(value);
      onProgress?.(size);
    }
  } catch (error) {
    signal?.throwIfAborted();
    // the connection broke half-way
    throw error instanceof FetchError ? error : new FetchError({ kind: 'down', status: null });
  }
  const bytes = new Uint8Array(size);
  let at = 0;
  for (const part of parts) {
    bytes.set(part, at);
    at += part.length;
  }
  return bytes;
}

/** The bytes' SHA-256, in lower-case hexadecimal. */
async function sha256(bytes: Uint8Array<ArrayBuffer>): Promise<string> {
  if (!globalThis.crypto?.subtle) {
    throw new FetchError({ kind: 'cannot-check' });
  }
  const digest = new Uint8Array(await crypto.subtle.digest('SHA-256', bytes));
  return Array.from(digest, (b) => b.toString(16).padStart(2, '0')).join('');
}

/** Throws a FetchError unless the bytes have this SHA-256. */
export async function checkSha256(bytes: Uint8Array<ArrayBuffer>, expected: string): Promise<void> {
  if ((await sha256(bytes)) !== expected) {
    throw new FetchError({ kind: 'mismatch' });
  }
}

/**
 * Checks a file that the user downloaded from a model's source, and gives the name to import it under. Some browsers
 * unpack a .gz while downloading it (Safari does by default), so the .net inside is as good as the .net.gz.
 */
export async function checkPicked(bytes: Uint8Array<ArrayBuffer>, model: GalleryModel): Promise<string> {
  const found = await sha256(bytes);
  if (found === model.sha256) {
    return `${model.id}.net.gz`;
  }
  if (found === model.sha256Unpacked) {
    return `${model.id}.net`;
  }
  throw new FetchError({ kind: 'mismatch' });
}

// The repository's copies, as files of the editor itself, taken from the repository when it is built. Only their
// addresses are loaded with the page (no-inline): a file is read when somebody opens it, and its bytes stay as they
// are, so its SHA-256 can be checked. The models we only link to are never here (e2e/gallery.e2e.ts looks for them).
const copies = import.meta.glob(['../../../../examples/gallery/bnlearn/*.net', '../../../../examples/bn/net/{asia,alarm}.net'], {
  query: '?url&no-inline',
  import: 'default',
  eager: true,
}) as Record<string, string>;

/** Where a model's file comes from: our copy when we may share it, else its source. */
export function origin(model: GalleryModel): { url: string; sha256: string; fileName: string; ours: boolean } {
  const ours = model.copy && Object.entries(copies).find(([path]) => path.endsWith(`/${model.copy!.file}`))?.[1];
  return ours
    ? { url: ours, sha256: model.copy!.sha256, fileName: `${model.id}.net`, ours: true }
    : { url: model.url, sha256: model.sha256, fileName: fileNameOf(model.url)!, ours: false };
}

/** The name of the file an address points to, if it is of a type the service reads; else null. */
export function fileNameOf(url: string): string | null {
  let last: string;
  try {
    last = decodeURIComponent(new URL(url).pathname.split('/').pop() ?? '');
  } catch {
    return null;
  }
  return IMPORT_EXTENSIONS.some((ext) => last.toLowerCase().endsWith(ext)) ? last : null;
}

/** True for an address the picker takes: https, since a page on https may not read plain http. */
export function isHttps(url: string): boolean {
  try {
    return new URL(url).protocol === 'https:';
  } catch {
    return false;
  }
}

/** A prefilled bug report for a file that is no longer the one we pinned. */
export function reportUrl(model: GalleryModel): string {
  const query = new URLSearchParams({
    title: `Gallery: ${model.title} no longer matches its SHA-256`,
    body: `The web editor refused ${origin(model).url} (model \`${model.id}\`): its SHA-256 is not the one in the catalogue.`,
  });
  return `https://github.com/UnBBayes/unbbayes/issues/new?${query}`;
}
