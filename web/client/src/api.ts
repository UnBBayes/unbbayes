// The service's REST API (web/server): /api/info, and creating, importing and exporting networks
// (unbbayes.web.rest.NetworkController, #750; used by slice 7 of #764, issue #800).
import { START_PAGE, type GuestLimit } from './account/account';
import { recentNetworks } from './home/recent';
import type { FileWarning, Messages } from './i18n';

/** What GET /api/info answers. */
export interface ServiceInfo {
  service: string;
  actions: string[];
  staticBuffersOff: boolean;
  /** The web service's version (absent from servers older than #980). */
  version?: string;
  /** The UnBBayes core's version (absent from servers older than #980). */
  coreVersion?: string;
  /** Whether networks may be deleted (#1261); absent from older servers, which cannot delete. */
  deleteAllowed?: boolean;
  /** How many days a deleted network can be restored (#1283); absent from older servers. */
  deleteRetentionDays?: number;
  /** True if people can sign in here (#1347); absent with sign-in off and from older servers. */
  signIn?: boolean;
  /** The address of this server's privacy notice (#3558); absent with sign-in off, or if the operator has set none. */
  privacyNotice?: string;
  /** The address of this server's terms of use (#3863); absent with sign-in off, or if the operator has set none. */
  termsOfUse?: string;
  /** When networks from before accounts stop opening by their link, and until when they can surely be claimed (#1349). */
  legacyLinks?: { end: string; claimBy: string };
  /** Where to count a visit (#1398): set only by the hosted public copy; absent means count nothing. */
  analytics?: string;
}

export async function fetchInfo(fetcher: typeof fetch = fetch): Promise<ServiceInfo> {
  const response = await fetcher('/api/info', { headers: { Accept: 'application/json' } });
  if (!response.ok) {
    throw new Error(`GET /api/info answered ${response.status}`);
  }
  return (await response.json()) as ServiceInfo;
}

/** A network as the REST API answers it (NetworkView). */
export interface NetworkView {
  id: string;
  version: number;
  summary?: string;
  data?: Record<string, unknown>;
  /** Only in the answer that made the network: the token that may delete or restore it (#1283). */
  ownerToken?: string;
}

const OWNER_KEY = 'unbbayes.owner.';

/** The owner token this browser keeps for a network it made (#1283), if any. */
export function ownerToken(networkId: string): string | null {
  try {
    return localStorage.getItem(OWNER_KEY + networkId);
  } catch {
    return null;
  }
}

/** Keeps a new network's owner token in this browser; the server shows it only once. */
function keepOwnerToken(network: NetworkView): NetworkView {
  if (network.ownerToken) {
    try {
      localStorage.setItem(OWNER_KEY + network.id, network.ownerToken);
    } catch {
      // storage full or off: the network just can't be deleted from here
    }
  }
  return network;
}

const EXAMPLE_KEY = 'unbbayes.example.';
/** How many copies of an example are asked about, one request each. */
const MOST_COPIES = 30;

/**
 * True if this browser may delete the network as listed: it holds the owner token, and the network
 * is not an example's copy still at version 1, which the server refuses (example_copy, #1283).
 */
export function canDeleteHere(networkId: string, version: number): boolean {
  if (!ownerToken(networkId)) {
    return false;
  }
  try {
    return version > 1 || localStorage.getItem(EXAMPLE_KEY + networkId) === null;
  } catch {
    return true;
  }
}

/** The file types the service imports, and the formats it exports. */
export const IMPORT_EXTENSIONS = ['.net', '.net.gz', '.dne', '.xml'];
export type ExportFormat = 'net' | 'net.gz' | 'xml' | 'dne';

/** A refusal from the service: its {code, message, hint}, and the HTTP status. */
export class ServiceError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly hint: string | null = null,
    /** Seconds the service asked to wait (Retry-After on a 429, #1263); null when it gave none. */
    readonly retryAfter: number | null = null,
    /** The limit of a guest's that it met and that signing in lifts (#1348); null if none. */
    readonly guestLimit: GuestLimit | null = null,
  ) {
    super(message);
    this.name = 'ServiceError';
  }
}

/** A ServiceError in the user's words: a file too large, creating too fast, or the service's own message. */
export function explainServiceError(error: ServiceError, messages: {
  fileTooLarge: string;
  creatingTooFast: (seconds: number | null) => string;
  serviceRefused: (message: string, hint: string | null) => string;
}): string {
  if (error.status === 413) {
    return messages.fileTooLarge;
  }
  if (error.status === 429) {
    return messages.creatingTooFast(error.retryAfter);
  }
  return messages.serviceRefused(error.message, error.hint);
}

/** The service's error body as a ServiceError; a body that is not one gets the code "http_<status>". */
export async function failure(response: Response): Promise<ServiceError> {
  try {
    const body = (await response.json()) as { code?: unknown; message?: unknown; hint?: unknown; details?: { guestLimit?: GuestLimit } | null };
    if (typeof body.code === 'string' && typeof body.message === 'string') {
      const wait = Number(response.headers.get('Retry-After'));
      return new ServiceError(response.status, body.code, body.message, typeof body.hint === 'string' ? body.hint : null,
        Number.isFinite(wait) && wait > 0 ? wait : null, body.details?.guestLimit ?? null);
    }
  } catch {
    // not JSON: fall through
  }
  return new ServiceError(response.status, `http_${response.status}`, response.statusText || `HTTP ${response.status}`);
}

async function view(response: Response): Promise<NetworkView> {
  if (!response.ok) {
    throw await failure(response);
  }
  return keepOwnerToken((await response.json()) as NetworkView);
}

/** Starts a new, empty network. */
export async function createNetwork(name: string, fetcher: typeof fetch = fetch): Promise<NetworkView> {
  return view(
    await fetcher('/api/networks', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ name }),
    }),
  );
}

/** The person's copy of a gallery model (#1339): a new one, or the untouched one that they already have. */
export async function copyModel(ref: string, fetcher: typeof fetch = fetch, reuse = true): Promise<NetworkView> {
  return view(
    await fetcher('/api/networks', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      // without `reuse: false` the server hands back an untouched copy of this version instead of making one
      body: JSON.stringify(reuse ? { from: ref } : { from: ref, reuse: false }),
    }),
  );
}

/** A network as GET /api/networks lists it (NetworkService.Listed, #904). */
export interface ListedNetwork {
  id: string;
  name: string | null;
  /** How many edits it has had. */
  version: number;
  created: string;
  lastChange: string;
  /** What this account may do there, and whose it is, if it joined somebody else's network (#1349). */
  role?: 'viewer' | 'editor';
  by?: string;
  byProviders?: string[];
  /** Set if it was deleted and can still be restored (#3434). */
  deletedAt?: string;
  restorableUntil?: string;
  /** True while nobody but this account, its owner, may edit it (#3888). */
  onlyOwnerEdits?: boolean;
  /** True while this account has not closed the note that a deleted account gave it this network (#3825). */
  given?: boolean;
}

/** The networks on the service, the most recently changed first. `more` adds to the query. */
export async function listNetworks(fetcher: typeof fetch = fetch, limit = 50, more = ''): Promise<ListedNetwork[]> {
  const response = await fetcher(`/api/networks?limit=${limit}${more}`, { headers: { Accept: 'application/json' } });
  if (!response.ok) {
    throw new Error(`GET /api/networks answered ${response.status}`);
  }
  const list: unknown = await response.json();
  return Array.isArray(list) ? (list as ListedNetwork[]) : [];
}

/** The request headers that prove this browser made the network (#1283). */
function ownerHeaders(networkId: string): Record<string, string> {
  const token = ownerToken(networkId);
  return token ? { 'X-Owner-Token': token } : {};
}

/**
 * Deletes a network (#1261, #1283). The delete can be undone with {@link restoreNetwork} for a
 * while; it needs the owner token this browser kept when it made the network.
 */
export async function deleteNetwork(networkId: string, fetcher: typeof fetch = fetch): Promise<void> {
  const response = await fetcher(`/api/networks/${encodeURIComponent(networkId)}`, {
    method: 'DELETE',
    headers: ownerHeaders(networkId),
  });
  if (!response.ok) {
    throw await failure(response);
  }
}

/** Gives a network this browser made another name; the service trims it and takes 1 to 100 characters. */
export async function renameNetwork(networkId: string, name: string, fetcher: typeof fetch = fetch): Promise<void> {
  const response = await fetcher(`/api/networks/${encodeURIComponent(networkId)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...ownerHeaders(networkId) },
    body: JSON.stringify({ name }),
  });
  if (!response.ok) {
    throw await failure(response);
  }
}

/** Brings back a network this browser deleted, while the server still keeps it (#1283). */
export async function restoreNetwork(networkId: string, fetcher: typeof fetch = fetch): Promise<void> {
  const response = await fetcher(`/api/networks/${encodeURIComponent(networkId)}/restore`, {
    method: 'POST',
    headers: { Accept: 'application/json', ...ownerHeaders(networkId) },
  });
  if (!response.ok) {
    throw await failure(response);
  }
}

/** The latest networks this browser imported as that example. Not all are in its list: that has none of an account's (#1349). */
function copiesOf(example: string): string[] {
  try {
    const marked = Object.keys(localStorage).filter((key) => key.startsWith(EXAMPLE_KEY) && localStorage.getItem(key) === example)
      .map((key) => key.slice(EXAMPLE_KEY.length));
    const opened = recentNetworks().map((n) => n.id).filter((id) => marked.includes(id));
    return [...new Set([...opened, ...marked])].slice(0, MOST_COPIES);
  } catch {
    return [];
  }
}

/**
 * This browser's own unedited copy of a start-page example, if it has one: the newest network it opened
 * as that example (marked when it was imported, #1283) that is still at version 1. Opening an example
 * again reopens it instead of making another (#1260). Only this browser's copies count: the service gives
 * every import a network of its own, so no visitor lands in another's (#1879).
 */
export async function ownUneditedCopy(example: string, fetcher: typeof fetch = fetch): Promise<string | null> {
  for (const id of copiesOf(example)) {
    try {
      const response = await fetcher(`/api/networks/${encodeURIComponent(id)}`, { headers: { Accept: 'application/json' } });
      if (!response.ok) {
        continue;
      }
      const network = (await response.json()) as { version?: number };
      if (network.version === 1) {
        return id;
      }
    } catch {
      // storage off, the service unreachable or a body that is not a network: no copy to reopen
    }
  }
  return null;
}

/**
 * Reads a .net, .dne or .xml file into a new network of its own. With `example` (a start-page example's
 * id, #1260) the network is marked as that example's copy: it is remembered here, so the start page can
 * reopen it, and the service will not delete it while unedited.
 */
export async function importNetwork(file: File, fetcher: typeof fetch = fetch, example?: string): Promise<NetworkView> {
  const form = new FormData();
  if (example) {
    form.append('example', example);
  }
  form.append('file', file, file.name);
  // the example's id also keeps its unedited copy from being deleted (#1283)
  const network = await view(
    await fetcher('/api/networks/import', { method: 'POST', headers: { Accept: 'application/json' }, body: form }),
  );
  if (example) {
    try {
      // remembered so the start page offers no Delete the server would refuse
      localStorage.setItem(EXAMPLE_KEY + network.id, example);
    } catch {
      // storage off: Delete shows and the server explains
    }
  }
  return network;
}

/** The warnings the reader gave for an imported file (NetworkView data.warnings), if any. */
export function importWarnings(network: NetworkView, messages: Messages): string[] {
  const warnings = network.data?.warnings;
  return Array.isArray(warnings)
    ? warnings.filter((w): w is FileWarning => typeof w?.message === 'string').map((w) => messages.fileWarning(w))
    : [];
}

/**
 * Makes a network of one's own with the content of another as the server has it now. An export has no evidence, so the
 * copy has none (docs/design/web-sign-in-ux.md §7). It goes through .net, which also keeps the order of a node's parents,
 * or through .xml for a network that .net can't hold: one with continuous nodes.
 */
export async function copyNetwork(networkId: string, name: string, fetcher: typeof fetch = fetch): Promise<NetworkView> {
  const file = async (format: ExportFormat) => {
    const response = await fetcher(exportUrl(networkId, format));
    if (!response.ok) {
      throw await failure(response);
    }
    return new File([await response.blob()], `copy.${format}`);
  };
  const content = await file('net').catch((error: unknown) => {
    if (error instanceof ServiceError && error.code === 'io_error') {
      return file('xml');
    }
    throw error;
  });
  const copy = await importNetwork(content, fetcher);
  // a file's name can't hold every network name; without its name the copy still opens
  await renameNetwork(copy.id, name, fetcher).catch(() => undefined);
  return copy;
}

/** The URL that downloads a network's current version in a format. */
export function exportUrl(networkId: string, format: ExportFormat): string {
  return `/api/networks/${encodeURIComponent(networkId)}/export?format=${format}`;
}

/** The start page: this page without its ?network= parameter (#1256). */
export function homeUrl(): string {
  return location.pathname;
}

/** The editor's page for a network just opened from the gallery: `opened` makes it show the model's credit (#1800). */
export function openedUrl(networkId: string, model: string | null): string {
  return `${START_PAGE}${editorUrl(networkId)}${model ? `&opened=${encodeURIComponent(model)}` : ''}`;
}

/** The editor's URL for a network. */
export function editorUrl(networkId: string): string {
  return `?network=${encodeURIComponent(networkId)}`;
}
