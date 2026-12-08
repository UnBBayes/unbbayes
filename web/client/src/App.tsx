import { useEffect, useRef, useState, type ChangeEvent } from 'react';

import {
  IMPORT_EXTENSIONS,
  ServiceError,
  createNetwork,
  editorUrl,
  fetchInfo,
  importNetwork,
  importWarnings,
  type ServiceInfo,
} from './api';
import { Editor } from './Editor';
import type { Messages } from './i18n';
import { ThemeToggle } from './theme/ThemeToggle';

type Status = { kind: 'checking' } | { kind: 'connected'; info: ServiceInfo } | { kind: 'unreachable' };

export interface AppProps {
  messages: Messages;
  fetcher?: typeof fetch;
  /** The network to edit (the page's ?network= parameter); without one the page shows the service's status. */
  networkId?: string | null;
  author?: string;
  /** Opens the editor for a network; by default it goes to ?network=<id>. */
  open?: (networkId: string) => void;
}

function goTo(networkId: string) {
  location.assign(editorUrl(networkId));
}

/**
 * The editor's shell. With a network it shows the canvas; without one it shows whether the
 * service answers, and starts a new network or opens a file (slice 7 of #764, issue #800).
 */
export function App({ messages, fetcher = fetch, networkId, author = 'web', open = goTo }: AppProps) {
  if (networkId) {
    return <Editor networkId={networkId} author={author} messages={messages} />;
  }
  return <Home messages={messages} fetcher={fetcher} open={open} />;
}

/** What the home page is doing with a new network or a file. */
type Work =
  | { kind: 'idle' }
  | { kind: 'busy' }
  | { kind: 'failed'; message: string }
  | { kind: 'warned'; networkId: string; fileName: string; warnings: string[] };

function Home({ messages, fetcher, open }: { messages: Messages; fetcher: typeof fetch; open: (id: string) => void }) {
  const [work, setWork] = useState<Work>({ kind: 'idle' });
  const picker = useRef<HTMLInputElement>(null);

  const explain = (error: unknown): string => {
    if (error instanceof ServiceError) {
      if (error.status === 413) {
        return messages.fileTooLarge;
      }
      return messages.serviceRefused(error.message, error.hint);
    }
    return messages.unreachable;
  };

  const startNew = async () => {
    setWork({ kind: 'busy' });
    try {
      open((await createNetwork(messages.newNetworkName, fetcher)).id);
    } catch (error) {
      setWork({ kind: 'failed', message: explain(error) });
    }
  };

  const openFile = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    // so that choosing the same file again fires a change
    event.target.value = '';
    if (!file) {
      return;
    }
    if (!IMPORT_EXTENSIONS.some((ext) => file.name.toLowerCase().endsWith(ext))) {
      setWork({ kind: 'failed', message: messages.unsupportedFile(file.name) });
      return;
    }
    setWork({ kind: 'busy' });
    try {
      const network = await importNetwork(file, fetcher);
      const warnings = importWarnings(network);
      if (warnings.length === 0) {
        open(network.id);
      } else {
        setWork({ kind: 'warned', networkId: network.id, fileName: file.name, warnings });
      }
    } catch (error) {
      setWork({ kind: 'failed', message: explain(error) });
    }
  };

  const busy = work.kind === 'busy';
  return (
    <main className="home">
      <div className="home-theme">
        <ThemeToggle messages={messages} />
      </div>
      <ServiceStatus messages={messages} fetcher={fetcher} />
      <div className="home-actions">
        <button type="button" onClick={() => void startNew()} disabled={busy}>
          {messages.newNetwork}
        </button>
        <button type="button" onClick={() => picker.current?.click()} disabled={busy}>
          {messages.openFile}
        </button>
        <input
          ref={picker}
          type="file"
          hidden
          accept={IMPORT_EXTENSIONS.join(',')}
          aria-label={messages.openFile}
          onChange={(event) => void openFile(event)}
        />
      </div>
      <p className="home-hint">{messages.openFileHint}</p>
      {busy && <p aria-live="polite">{messages.working}</p>}
      {work.kind === 'failed' && <p role="alert">{work.message}</p>}
      {work.kind === 'warned' && (
        <section aria-label={messages.importWarnings(work.fileName)}>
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
    </main>
  );
}

function ServiceStatus({ messages, fetcher }: { messages: Messages; fetcher: typeof fetch }) {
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
    <>
      <h1>{messages.title}</h1>
      <p>{messages.subtitle}</p>
      <p role="status">
        {status.kind === 'checking' && messages.checking}
        {status.kind === 'connected' && messages.connected(status.info.actions.length)}
        {status.kind === 'unreachable' && messages.unreachable}
      </p>
    </>
  );
}
