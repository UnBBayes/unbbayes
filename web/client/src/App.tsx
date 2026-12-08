import { useEffect, useState } from 'react';

import { fetchInfo, type ServiceInfo } from './api';
import type { Messages } from './i18n';

type Status = { kind: 'checking' } | { kind: 'connected'; info: ServiceInfo } | { kind: 'unreachable' };

/** The editor's shell. For now it shows whether the service answers; the canvas comes with slice 4. */
export function App({ messages, fetcher = fetch }: { messages: Messages; fetcher?: typeof fetch }) {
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
