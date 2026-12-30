// The home page (issue #904, slice 8 of the web editor plan): start a new network, open or drop
// a file, open an example, or find a network on the server again without its URL.

import { useEffect, useRef, useState, type DragEvent } from 'react';

import {
  IMPORT_EXTENSIONS,
  ServiceError,
  explainServiceError,
  createNetwork,
  editorUrl,
  fetchInfo,
  importNetwork,
  ownUneditedCopy,
  importWarnings,
  listNetworks,
  deleteNetwork,
  canDeleteHere,
  restoreNetwork,
  type ListedNetwork,
  type ServiceInfo,
} from '../api';
import { useAccount } from '../account/AccountProvider';
import { DeletedStrip } from '../account/DeletedStrip';
import { GuestBanner } from '../account/GuestBanner';
import { KeepStrip } from '../account/KeepDialog';
import { fileSize } from '../account/messages';
import type { Messages } from '../i18n';
import { usePrivacy } from '../privacy/PrivacyProvider';
import { SiteFooter } from '../privacy/SiteFooter';
import { VersionLabel } from '../shell/Versions';
import { Icon } from '../shell/Icon';
import { TopBar } from '../shell/Shell';
import { BrandMark } from '../shell/BrandMark';
import { GALLERY, type GalleryModel } from '../gallery/gallery';
import { GalleryCards, useGalleryModels } from '../gallery/GalleryCards';
import { GalleryDialog } from '../gallery/GalleryDialog';
import { AccountNetworks, rememberTab } from './AccountNetworks';
import { EXAMPLES, type Example } from './examples';
import { forgetNetwork, recentNetworks, rememberNetwork } from './recent';
import './home.css';

/** The largest file the service takes from anyone who is not a guest. */
const IMPORT_BYTES = 5 * 1024 * 1024;

/** The classic models that are not among the examples, so only the window has them (#4042). */
const MORE_MODELS = GALLERY.filter((model) => !EXAMPLES.some((example) => example.id === model.id)).length;

/** What the page is doing with a new network or a file. */
type Work =
  | { kind: 'idle' }
  | { kind: 'busy' }
  | { kind: 'failed'; message: string }
  | { kind: 'warned'; networkId: string; fileName: string; warnings: string[] };

export interface HomeProps {
  messages: Messages;
  fetcher: typeof fetch;
  open: (networkId: string) => void;
  /** Set when the page came from a gallery link (#1800); its model is null if we have none by that name. */
  link?: { model: GalleryModel | null } | null;
  openedFromGallery: (networkId: string, model: GalleryModel | null) => void;
}

export function Home({ messages, fetcher, open, link = null, openedFromGallery }: HomeProps) {
  const [gallery, setGallery] = useState(link !== null);
  const [fromLink, setFromLink] = useState(link);
  const [work, setWork] = useState<Work>({ kind: 'idle' });
  const { state, account, refused } = useAccount();
  const { notice } = usePrivacy();
  const [dropping, setDropping] = useState(false);
  const picker = useRef<HTMLInputElement>(null);
  /** How often *Browse the gallery* was pressed: each time the tab opens and has the focus, also when it is open already. */
  const [browsed, setBrowsed] = useState(0);
  const examplesHeading = useRef<HTMLHeadingElement>(null);
  const browse = () => {
    rememberTab('gallery');
    setBrowsed((n) => n + 1);
    // without tabs: a server without sign-in, or one that has not said yet. Then the tabs take over when they come
    if (state !== 'on') {
      examplesHeading.current?.scrollIntoView?.();
      examplesHeading.current?.focus({ preventScroll: true });
    }
  };
  // Only the hosted public copy counts visits (#1398): the server says so in /api/info, and only then the page says what it
  // counts and stores (#2137). A local or self-hosted copy sends nothing, so it shows no such line.
  const [counting, setCounting] = useState(false);
  useEffect(() => {
    let current = true;
    fetchInfo(fetcher)
      .then((info) => current && setCounting(Boolean(info.analytics)))
      .catch(() => current && setCounting(false));
    return () => {
      current = false;
    };
  }, [fetcher]);

  // Back from the editor: the browser may restore this page from its back/forward cache (bfcache) exactly as it was left,
  // "Working…" with every button disabled, since the page never reloads (#2162). A restored page is idle again.
  useEffect(() => {
    const restored = (event: PageTransitionEvent) => {
      if (event.persisted) {
        setWork({ kind: 'idle' });
      }
    };
    window.addEventListener('pageshow', restored);
    return () => window.removeEventListener('pageshow', restored);
  }, []);

  const explain = (error: unknown): string => {
    if (error instanceof ServiceError) {
      return explainServiceError(error, messages);
    }
    return messages.unreachable;
  };

  /** A guest's limit or a wait has its own dialog or toast (#1348); anything else is said on the page. */
  const failed = (error: unknown) => setWork(refused(error) ? { kind: 'idle' } : { kind: 'failed', message: explain(error) });

  const startNew = async () => {
    setWork({ kind: 'busy' });
    try {
      open((await createNetwork(messages.newNetworkName, fetcher)).id);
    } catch (error) {
      failed(error);
    }
  };

  // `example` marks a start-page example's copy; opening it again reopens this browser's own unedited copy (#1260, #1879)
  const openFile = async (file: File, example?: string) => {
    if (!IMPORT_EXTENSIONS.some((ext) => file.name.toLowerCase().endsWith(ext))) {
      setWork({ kind: 'failed', message: messages.unsupportedFile(file.name) });
      return;
    }
    setWork({ kind: 'busy' });
    try {
      const network = await importNetwork(file, fetcher, example);
      const warnings = importWarnings(network, messages);
      if (warnings.length === 0) {
        open(network.id);
      } else {
        setWork({ kind: 'warned', networkId: network.id, fileName: file.name, warnings });
      }
    } catch (error) {
      failed(error);
    }
  };

  const openExample = async (example: Example) => {
    setWork({ kind: 'busy' });
    const mine = await ownUneditedCopy(example.id, fetcher);
    if (mine) {
      open(mine);
      return;
    }
    let text: string;
    try {
      text = await example.load();
    } catch {
      setWork({ kind: 'failed', message: messages.unreachable });
      return;
    }
    await openFile(new File([text], example.fileName, { type: 'text/plain' }), example.id);
  };

  const onDrop = (event: DragEvent) => {
    event.preventDefault();
    setDropping(false);
    const file = event.dataTransfer?.files?.[0];
    if (file && work.kind !== 'busy') {
      void openFile(file);
    }
  };

  const busy = work.kind === 'busy';
  const listed = useGalleryModels(fetcher ?? fetch);
  const examples = (
    <section aria-labelledby="home-examples">
      <h2 ref={examplesHeading} id="home-examples" className="home-section" tabIndex={-1}>
        <Icon name="layers-2" />
        {listed ? messages.account.galleryTab : messages.examplesHeading}
      </h2>
      {listed ? (
        <GalleryCards messages={messages} models={listed} fetcher={fetcher} open={open} />
      ) : (
      <ul className="home-examples">
        {EXAMPLES.map((example) => {
          const text = messages.example(example.id);
          return (
            <li key={example.id} className="home-example">
              <Preview id={example.id} />
              <button type="button" className="home-card-action" disabled={busy} onClick={() => void openExample(example)}>
                {text.title}
              </button>
              <p>
                {messages.nodeCount(example.nodes)} · {text.about}
              </p>
            </li>
          );
        })}
      </ul>
      )}
      <p className="home-more">
        {/* with the cards, those that the gallery doesn't have */}
        {messages.gallery.more(listed ? GALLERY.filter((model) => !listed.some((l) => l.id === model.id)).length : MORE_MODELS)}{' '}
        <button type="button" className="home-link" onClick={() => setGallery(true)} disabled={busy}>
          {messages.gallery.open}
        </button>
      </p>
    </section>
  );
  return (
    <div
      className={`home-page${dropping ? ' dropping' : ''}`}
      onDragOver={(event) => {
        event.preventDefault();
        setDropping(true);
      }}
      onDragLeave={(event) => {
        if (event.currentTarget === event.target) {
          setDropping(false);
        }
      }}
      onDrop={onDrop}
    >
      {gallery && (
        <GalleryDialog
          messages={messages}
          fetcher={fetcher}
          model={fromLink?.model}
          unknown={fromLink !== null && fromLink.model === null}
          onOpened={openedFromGallery}
          onClose={() => {
            setGallery(false);
            setFromLink(null); // the button opens the list, not the link's model again
          }}
        />
      )}
      <TopBar messages={messages} title={messages.title} />
      <main className="home">
        <DeletedStrip messages={messages} />
        <GuestBanner messages={messages} count />
        <KeepStrip messages={messages} />
        <div className="home-hero">
          <BrandMark className="home-logo" size={112} label="UnBBayes" />
          <div>
            <h2 className="home-heading">{messages.homeHeading}</h2>
            <p className="home-lead">{messages.homeLead}</p>
          </div>
        </div>
        <ServiceStatus messages={messages} fetcher={fetcher} versions={!notice} />

        <div className="home-cards">
          <div className="home-card">
            <span className="home-card-icon" aria-hidden="true">
              <Icon name="file-plus" size={18} />
            </span>
            <div>
              <button type="button" className="home-card-action" onClick={() => void startNew()} disabled={busy}>
                {messages.newNetwork}
              </button>
              <p>{messages.newNetworkHint}</p>
            </div>
          </div>
          <div className="home-card">
            <span className="home-card-icon" aria-hidden="true">
              <Icon name="folder-open" size={18} />
            </span>
            <div>
              <button type="button" className="home-card-action" onClick={() => picker.current?.click()} disabled={busy}>
                {messages.openFile}
              </button>
              <p>{messages.openFileFormats}</p>
            </div>
            <input
              ref={picker}
              type="file"
              hidden
              accept={IMPORT_EXTENSIONS.join(',')}
              aria-label={messages.openFile}
              onChange={(event) => {
                const file = event.target.files?.[0];
                // so that choosing the same file again fires a change
                event.target.value = '';
                if (file) {
                  void openFile(file);
                }
              }}
            />
          </div>
          <div className="home-card">
            <span className="home-card-icon" aria-hidden="true">
              <Icon name="layers-2" size={18} />
            </span>
            <div>
              <button type="button" className="home-card-action" onClick={browse} disabled={busy}>
                {messages.account.browseGallery}
              </button>
              <p>{messages.gallery.browseHint}</p>
            </div>
          </div>
          <div className="home-card home-drop" aria-hidden="true">
            <span className="home-card-icon">
              <Icon name="save" size={18} />
            </span>
            <div>
              <strong>{messages.dropFile}</strong>
              <p>{messages.dropFileHint}</p>
            </div>
          </div>
        </div>
        <p className="home-hint">
          {messages.openFileHint(fileSize(account?.guest?.limits.importBytes ?? IMPORT_BYTES))}{' '}
          <button type="button" className="home-link" onClick={() => setGallery(true)} disabled={busy}>
            {messages.gallery.fromUrl}
          </button>
        </p>

        {busy && <p aria-live="polite">{messages.working}</p>}
        {work.kind === 'failed' && (
          <p role="alert" className="home-problem">
            {work.message}
          </p>
        )}
        {work.kind === 'warned' && (
          <section aria-label={messages.importWarnings(work.fileName)} className="home-warnings">
            <p>{messages.importWarnings(work.fileName)}</p>
            <ul>
              {work.warnings.map((w, i) => (
                <li key={i}>{w}</li>
              ))}
            </ul>
            <button type="button" onClick={() => open(work.networkId)}>
              {messages.openNetwork}
            </button>
          </section>
        )}

        {state === 'on' ? (
          <AccountNetworks messages={messages} fetcher={fetcher} gallery={examples} models={listed?.length ?? EXAMPLES.length} browsed={browsed} onBrowse={browse} />
        ) : (
          <>
            {examples}
            {/* once the server has said that it has no sign-in: until then nobody knows whose networks to show */}
            {state === 'off' && <Networks messages={messages} fetcher={fetcher} />}
          </>
        )}

        {/* with a privacy notice the cookie bar and the notice say this (#3558) */}
        {counting && !notice && (
          <p className="home-note home-privacy">
            {messages.privacyNote}{' '}
            <a href={messages.privacyUrl} target="_blank" rel="noreferrer">
              {messages.privacyLinkText}
            </a>
          </p>
        )}
      </main>
      <SiteFooter messages={messages} fetcher={fetcher} />
    </div>
  );
}

/** A small drawing of an example's shape; only decoration. */
function Preview({ id }: { id: Example['id'] }) {
  const shapes: Record<Example['id'], { nodes: [number, number][]; edges: [number, number][] }> = {
    asia: { nodes: [[30, 20], [110, 20], [70, 52], [150, 52], [110, 84]], edges: [[0, 2], [1, 2], [1, 3], [2, 4], [3, 4]] },
    sprinkler: { nodes: [[90, 18], [50, 50], [130, 50], [90, 84]], edges: [[0, 1], [0, 2], [1, 3], [2, 3]] },
    oil: { nodes: [[40, 22], [120, 22], [80, 54], [40, 86], [120, 86]], edges: [[0, 2], [1, 2], [2, 4], [1, 4], [3, 4]] },
    alarm: { nodes: [[20, 20], [70, 20], [120, 20], [160, 20], [45, 52], [95, 52], [145, 52], [70, 84], [120, 84]], edges: [[0, 4], [1, 4], [1, 5], [2, 5], [3, 6], [4, 7], [5, 7], [5, 8], [6, 8]] },
  };
  const { nodes, edges } = shapes[id];
  return (
    <svg className="home-preview" viewBox="0 0 180 104" aria-hidden="true">
      {edges.map(([a, b], i) => (
        <line key={i} x1={nodes[a][0]} y1={nodes[a][1]} x2={nodes[b][0]} y2={nodes[b][1]} />
      ))}
      {nodes.map(([x, y], i) => (
        <rect key={i} x={x - 14} y={y - 7} width={28} height={14} rx={4} />
      ))}
    </svg>
  );
}

/**
 * `onServer`: the server's own list had networks, so this is a list of the server's networks. Without
 * any (a public server lists none, #1882) the rows are only what this browser opened, and the page says so.
 */
type Listing = { kind: 'loading' } | { kind: 'loaded'; networks: ListedNetwork[]; onServer: boolean } | { kind: 'failed' };

/**
 * The server's list plus the networks this browser opened (#1332): a public server lists only its
 * gallery, so "my networks" come from local storage. A network on both keeps the server's row.
 */
function withMine(listed: ListedNetwork[]): ListedNetwork[] {
  const known = new Set(listed.map((n) => n.id));
  const mine: ListedNetwork[] = recentNetworks()
    // nor one that an account opened, from when the server had sign-in on (#1349)
    .filter((n) => !known.has(n.id) && n.account === undefined)
    .map((n) => ({ id: n.id, name: n.name, version: -1, created: n.openedAt, lastChange: n.openedAt }));
  return [...listed, ...mine].sort((a, b) => Date.parse(b.lastChange) - Date.parse(a.lastChange));
}

/** Without sign-in: the networks on the server, the latest change first, each a link to its editor. */
function Networks({ messages, fetcher }: { messages: Messages; fetcher: typeof fetch }) {
  const [listing, setListing] = useState<Listing>({ kind: 'loading' });
  /** The row whose Delete waits for confirmation, and a failed delete's row. */
  const [confirming, setConfirming] = useState<string | null>(null);
  const [failed, setFailed] = useState<{ id: string; message: string } | null>(null);
  /** Rows deleted from this page, which offer Restore while the server keeps them (#1283). */
  const [deleted, setDeleted] = useState<ReadonlySet<string>>(new Set());
  // Delete only where the server allows it (#1261): a public server without sign-in turns it off
  const [canDelete, setCanDelete] = useState(false);
  const [retentionDays, setRetentionDays] = useState(7);
  useEffect(() => {
    let current = true;
    fetchInfo(fetcher)
      .then((info) => {
        if (current) {
          setCanDelete(info.deleteAllowed === true);
          setRetentionDays(info.deleteRetentionDays ?? 7);
        }
      })
      .catch(() => current && setCanDelete(false));
    return () => {
      current = false;
    };
  }, [fetcher]);
  const remove = (id: string) => {
    setConfirming(null);
    deleteNetwork(id, fetcher)
      .then(() => {
        setFailed(null);
        // a deleted network is no longer one of this browser's: it must not come back on a reload
        forgetNetwork(id);
        setDeleted((d) => new Set(d).add(id));
      })
      .catch((error: unknown) =>
        setFailed({
          id,
          message:
            error instanceof ServiceError && error.code === 'example_copy' ? messages.deleteExampleCopy : messages.deleteNetworkFailed,
        }),
      );
  };
  const restore = (id: string) => {
    restoreNetwork(id, fetcher)
      .then(() => {
        setFailed(null);
        // restored: this browser's own again
        const row = listing.kind === 'loaded' ? listing.networks.find((n) => n.id === id) : undefined;
        rememberNetwork(id, row?.name ?? null);
        setDeleted((d) => {
          const next = new Set(d);
          next.delete(id);
          return next;
        });
      })
      .catch(() => setFailed({ id, message: messages.restoreFailed }));
  };
  useEffect(() => {
    let current = true;
    listNetworks(fetcher)
      .then((networks) => current && setListing({ kind: 'loaded', networks: withMine(networks), onServer: networks.length > 0 }))
      // a server that lists nothing is not a failure: this browser's own networks still show
      .catch(() => {
        const mine = withMine([]);
        if (current) {
          setListing(mine.length > 0 ? { kind: 'loaded', networks: mine, onServer: false } : { kind: 'failed' });
        }
      });
    return () => {
      current = false;
    };
  }, [fetcher]);

  return (
    <section aria-labelledby="home-networks">
      <h2 id="home-networks" className="home-section">
        <Icon name="folder" />
        {listing.kind === 'loaded' && !listing.onServer ? messages.recentNetworksHeading : messages.networksHeading}
      </h2>
      {listing.kind === 'loaded' && !listing.onServer && listing.networks.length > 0 && (
        <p className="home-note">{messages.recentNetworksNote}</p>
      )}
      {listing.kind === 'failed' && <p className="home-note">{messages.networksUnavailable}</p>}
      {listing.kind === 'loaded' && listing.networks.length === 0 && (
        <p className="home-note">{listing.onServer ? messages.networksEmpty : messages.recentNetworksEmpty}</p>
      )}
      {listing.kind === 'loaded' && listing.networks.length > 0 && (
        <ul className="home-networks">
          {listing.networks.map((n) => (
            <li key={n.id} className="home-network">
              {deleted.has(n.id) ? (
                <div className="home-network-confirm" role="status">
                  <span>{messages.networkDeletedRow(n.name || messages.untitled, retentionDays)}</span>
                  <button type="button" onClick={() => restore(n.id)}>
                    {messages.restoreNetwork}
                  </button>
                </div>
              ) : (
                <>
                  <a href={editorUrl(n.id)}>
                    <span className="home-network-name">{n.name || messages.untitled}</span>
                    {n.version >= 0 && <span className="home-network-edits">{messages.editCount(n.version)}</span>}
                    <time dateTime={n.lastChange} title={new Date(n.lastChange).toLocaleString()}>
                      {messages.changedAgo(n.lastChange)}
                    </time>
                  </a>
                  {/* Delete only where the server allows it and this browser made the network (#1261, #1283) */}
                  {!canDelete || !canDeleteHere(n.id, n.version) ? null : confirming === n.id ? (
                    <div className="home-network-confirm" role="alertdialog" aria-label={messages.deleteNetwork}>
                      <span>{messages.deleteNetworkConfirm(n.name || messages.untitled, retentionDays)}</span>
                      <button type="button" className="home-network-delete" onClick={() => remove(n.id)}>
                        {messages.deleteNetwork}
                      </button>
                      <button type="button" onClick={() => setConfirming(null)}>
                        {messages.cancel}
                      </button>
                    </div>
                  ) : (
                    <button
                      type="button"
                      className="home-network-delete"
                      aria-label={`${messages.deleteNetwork}: ${n.name || messages.untitled}`}
                      onClick={() => setConfirming(n.id)}
                    >
                      {messages.deleteNetwork}
                    </button>
                  )}
                </>
              )}
              {failed?.id === n.id && (
                <p className="home-note" role="alert">
                  {failed.message}
                </p>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

type Status = { kind: 'checking' } | { kind: 'connected'; info: ServiceInfo } | { kind: 'unreachable' };

function ServiceStatus({ messages, fetcher, versions }: { messages: Messages; fetcher: typeof fetch; /** False where the footer shows them. */ versions: boolean }) {
  const [status, setStatus] = useState<Status>({ kind: 'checking' });

  useEffect(() => {
    let current = true;
    fetchInfo(fetcher)
      .then((info) => current && setStatus({ kind: 'connected', info }))
      .catch(() => current && setStatus({ kind: 'unreachable' }));
    return () => {
      current = false;
    };
  }, [fetcher]);

  return (
    <p role="status" className={`home-status ${status.kind}`}>
      {status.kind === 'checking' && messages.checking}
      {status.kind === 'connected' && messages.connected(status.info.actions.length)}
      {status.kind === 'connected' && versions && <VersionLabel info={status.info} messages={messages} />}
      {status.kind === 'unreachable' && messages.unreachable}
    </p>
  );
}
