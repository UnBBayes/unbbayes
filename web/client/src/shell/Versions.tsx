import { useEffect, useState } from 'react';
import { fetchInfo, type ServiceInfo } from '../api';
import type { Messages } from '../i18n';

/**
 * The build's two version numbers ("UnBBayes Web 1.0.0 · core 4.46.83") so a bug report can name
 * the build (#990). Shows nothing when the server doesn't send them (servers older than #980).
 */
export function VersionLabel({ info, messages }: { info: ServiceInfo; messages: Messages }) {
  if (!info.version || !info.coreVersion) {
    return null;
  }
  return (
    <span className="ub-versions" data-testid="versions">
      {' '}
      {messages.versions(info.version, info.coreVersion)}
    </span>
  );
}

/**
 * Asks /api/info once and shows its versions; any failure just leaves the label out, since the
 * canvas has its own connection status.
 */
export function ServiceVersions({ messages, fetcher = fetch }: { messages: Messages; fetcher?: typeof fetch }) {
  const [info, setInfo] = useState<ServiceInfo | null>(null);
  useEffect(() => {
    let current = true;
    try {
      fetchInfo(fetcher)
        .then((i) => current && setInfo(i))
        .catch(() => undefined);
    } catch {
      // a fetch that throws synchronously (no network layer): no label
    }
    return () => {
      current = false;
    };
  }, [fetcher]);
  return info ? <VersionLabel info={info} messages={messages} /> : null;
}
