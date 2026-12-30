// A gallery model's page, /g/<id>@<version> (#1339, docs/design/web-gallery.md): what the server says of the model, as the
// editor reads a network, and the person's own copy of it.
import { failure } from '../api';
import type { BeliefsMessage, Finding, NetworkDoc, NetworkNode } from '../protocol/types';

/** What the editor needs to know of the model it shows. */
export interface ModelShown {
  version: number;
  /** Makes the person's copy, or goes to the untouched one that they have. */
  openCopy: () => void;
  copying: boolean;
  /** Whether it starts with evidence; the message about the copy says so. */
  evidence: boolean;
  about: ModelAbout;
  /** Reads the beliefs again; only while they could not be loaded. */
  retryBeliefs?: () => void;
  retrying?: boolean;
}

/** Whose model it is and where it comes from, for the panel "About this model" (design §1). */
export interface ModelAbout {
  id: string;
  version: number;
  authors: string | null;
  year: number | null;
  citation: string | null;
  doi: string | null;
  source: string | null;
  licence: string | null;
  /** How our file differs from the original; null if it doesn't. */
  changes: string | null;
  /** The starting findings, each as `node = state`. */
  evidence: string[];
}

export interface Model {
  ref: string;
  version: number;
  doc: NetworkDoc;
  about: ModelAbout;
  /** The beliefs with the starting evidence, or why there are none. */
  beliefs: Pick<BeliefsMessage, 'posteriors' | 'probabilityOfEvidence' | 'error'>;
  /** The answer to `expected_utilities`, as an action's result. */
  utilities: { ok: boolean; action: string; data?: Record<string, unknown> } | null;
}

const PAGE = /^\/g\/([a-z0-9][a-z0-9-]{0,39}@[1-9][0-9]{0,5})$/;

/** The model that a page's path names, or null if the path is not a model's page. */
export function modelRef(path: string): string | null {
  return PAGE.exec(path)?.[1] ?? null;
}

interface Table {
  rows?: unknown;
  defaultTable?: boolean;
}

async function get(url: string, fetcher: typeof fetch) {
  const response = await fetcher(url);
  if (!response.ok) {
    throw await failure(response);
  }
  return response.json();
}

/** Reads a model and its results. Throws a ServiceError, with the status 404 if there is no such model. */
export async function loadModel(ref: string, fetcher: typeof fetch = fetch): Promise<Model> {
  const url = `/api/gallery/${encodeURIComponent(ref)}`;
  const model = await get(url, fetcher);
  const data = model.network as Omit<NetworkDoc, 'networkId' | 'version' | 'evidence'> & { evidence?: Record<string, Finding> };
  const tables = (model.tables ?? {}) as Record<string, Table>;
  const nodes = data.nodes.map((node) => (tables[node.name] ? ({ ...node, table: tables[node.name] } as NetworkNode) : node));
  const version = Number(ref.slice(ref.indexOf('@') + 1));
  const doc: NetworkDoc = {
    ...data,
    networkId: `g/${ref}`,
    version: 1,
    nodes,
    evidence: data.evidence ?? {},
    defaultTables: data.defaultTables ?? [],
  };
  // without its beliefs the network still shows
  const beliefs = await get(`${url}/actions/query`, fetcher)
    .then((answer) => ({ posteriors: answer.data.posteriors, probabilityOfEvidence: answer.data.probabilityOfEvidence }))
    .catch((error: unknown) => ({ error: { code: 'unreachable', message: String(error instanceof Error ? error.message : error), hint: null } }));
  const utilities = doc.nodes.some((node) => node.type === 'decision')
    ? await get(`${url}/actions/expected_utilities`, fetcher)
        .then((answer) => ({ ok: true, action: 'expected_utilities', data: answer.data }))
        .catch(() => null)
    : null;
  const text = (value: unknown) => (typeof value === 'string' && value !== '' ? value : null);
  const about: ModelAbout = {
    id: ref.slice(0, ref.indexOf('@')),
    version,
    authors: text(model.authors),
    year: typeof model.year === 'number' ? model.year : null,
    citation: text(model.citation),
    doi: text(model.doi),
    source: text(model.source),
    licence: text(model.licence),
    changes: text(model.changes),
    evidence: Object.entries(doc.evidence)
      .filter(([, finding]) => typeof finding === 'string')
      .map(([node, state]) => `${node} = ${state}`),
  };
  return { ref, version, doc, about, beliefs, utilities };
}

