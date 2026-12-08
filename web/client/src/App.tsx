import { useEffect, useState } from 'react';

import { fetchInfo, type ServiceInfo } from './api';
import { Editor } from './Editor';
import type { Messages } from './i18n';

type Status = { kind: 'checking' } | { kind: 'connected'; info: ServiceInfo } | { kind: 'unreachable' };

export interface AppProps {
  messages: Messages;
  fetcher?: typeof fetch;
  /** The network to edit (the page's ?network= parameter); without one the page shows the service's status. */
  networkId?: string | null;
  author?: string;
}

/**
 * The editor's shell. With a network it shows the canvas; without one it shows whether the
 * service answers (choosing or importing a network comes with slice 7 of #764).
 */
export function App({ messages, fetcher = fetch, networkId, author = 'web' }: AppProps) {
  if (networkId) {
    return <Editor networkId={networkId} author={author} messages={messages} />;
  }
  return <ServiceStatus messages={messages} fetcher={fetcher} />;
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
    <main>
      <h1>{messages.title}</h1>
      <p>{messages.subtitle}</p>
      <p role="status">
        {status.kind === 'checking' && messages.checking}
        {status.kind === 'connected' && messages.connected(status.info.actions.length)}
        {status.kind === 'unreachable' && messages.unreachable}
      </p>
    </main>
  );
}
