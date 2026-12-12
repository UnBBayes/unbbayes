import { fetchInfo } from './api';

/**
 * Counts a visit on the hosted public copy with GoatCounter (#1398), and nowhere else.
 *
 * The server's {@code /api/info} says where to count; without it (the default, and every local or
 * self-hosted copy) nothing is sent. A network opens at {@code /?network=<id>} and the id is its only
 * access key, so the count must never carry it. This does not run GoatCounter's script, whose
 * defaults send the page's URL parts. It sends one request built here, from fixed values only:
 * the path {@code /}, the title {@code UnBBayes} and an empty referrer. It never reads
 * {@code location}, {@code document.referrer} or the page title, and the request itself goes with
 * no HTTP Referer. Nothing about the network, its name or what is edited is sent either.
 */
export const COUNTED_PATH = '/';
export const COUNTED_TITLE = 'UnBBayes';

/** The count request's URL for a GoatCounter endpoint, or null if the endpoint is not an https address. */
export function countUrl(endpoint: string): string | null {
  let url: URL;
  try {
    url = new URL(endpoint);
  } catch {
    return null;
  }
  if (url.protocol !== 'https:' || url.search !== '' || url.hash !== '' || url.username !== '' || url.password !== '') {
    return null;
  }
  url.search = new URLSearchParams({ p: COUNTED_PATH, t: COUNTED_TITLE, r: '' }).toString();
  return url.toString();
}

/** Sends one count to {@code endpoint}, as an image request with no referrer. Returns false if it sent nothing. */
export function countVisit(endpoint: string | undefined, makeImage: () => HTMLImageElement = () => new Image()): boolean {
  const url = endpoint ? countUrl(endpoint) : null;
  if (!url) {
    return false;
  }
  const image = makeImage();
  image.referrerPolicy = 'no-referrer';
  image.src = url;
  return true;
}

/** Asks the server where to count, once, and counts. Any failure just means no count. */
export function startVisitCount(fetcher: typeof fetch = fetch): void {
  fetchInfo(fetcher)
    .then((info) => countVisit(info.analytics))
    .catch(() => undefined);
}
