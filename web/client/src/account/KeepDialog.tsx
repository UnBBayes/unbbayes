// "Keep the networks you made here?", right after signing in (issue #1348, docs/design/web-sign-in-ux.md §5), and the
// line on the start page that opens it again.

import { useState } from 'react';

import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import { useAccount } from './AccountProvider';
import { claimFailure, claimNetwork, tickedAtFirst, type Claimable } from './claim';
import { useDialogKeys } from './useDialogKeys';
import { WindowNotices } from './WindowNotices';

export interface KeepDialogProps {
  messages: Messages;
  networks: Claimable[];
  /** The network this page has open, if any: it comes first. */
  openNow: string | null;
  /** The name of the account they would move to. */
  who: string;
  fetcher: typeof fetch;
  /** Some moved to the account; `all` is false while the dialog stays open for those that did not. */
  onKept: (ids: string[], all: boolean) => void;
  /** The sign-in ended meanwhile. */
  onSignedOut: (error: unknown) => void;
  onClose: () => void;
}

export function KeepDialog({ messages, networks: offered, openNow, who, fetcher, onKept, onSignedOut, onClose }: KeepDialogProps) {
  const words = messages.account;
  const networks = [...offered].sort((a, b) => Number(b.id === openNow) - Number(a.id === openNow));
  const [chosen, setChosen] = useState<ReadonlySet<string>>(
    () => new Set(networks.filter((n) => tickedAtFirst(n, [messages.newNetworkName, messages.untitled])).map((n) => n.id)),
  );
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | null>(null);
  const { frame, onKeyDown } = useDialogKeys('.keep-go', () => !busy && onClose());

  const toggle = (id: string) =>
    setChosen((old) => {
      const next = new Set(old);
      if (!next.delete(id)) {
        next.add(id);
      }
      return next;
    });

  /** One at a time, so that each succeeds or fails on its own. */
  const keep = async () => {
    setBusy(true);
    setProblem(null);
    const wanted = networks.filter((n) => chosen.has(n.id));
    const kept: string[] = [];
    const lost: { network: Claimable; why: 'gone' | 'failed' }[] = [];
    for (const network of wanted) {
      try {
        await claimNetwork(network.id, fetcher);
        kept.push(network.id);
      } catch (error) {
        const why = claimFailure(error);
        if (why === 'signed-out') {
          onSignedOut(error);
          return;
        }
        lost.push({ network, why });
      }
    }
    setBusy(false);
    if (lost.length > 0) {
      const names = lost.map(({ network }) => network.name || messages.untitled);
      setProblem(words.keptSome(kept.length, wanted.length, names, lost.every(({ why }) => why === 'gone') ? 'gone' : 'failed'));
    }
    onKept(kept, lost.length === 0);
  };

  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && !busy && onClose()}>
      <div ref={frame} className="ub-dialog sign-in" role="dialog" aria-modal="true" aria-labelledby="keep-title" aria-describedby="keep-who keep-about" onKeyDown={onKeyDown}>
        <h2 id="keep-title">{words.keepTitle}</h2>
        <p id="keep-who" className="account-hint keep-who">
          {words.signedInAs(who)}
        </p>
        {/* there before its text, so that a screen reader reads the text when it comes */}
        <div role="alert">{problem && <p className="sign-in-problem">{problem}</p>}</div>
        <ul className="keep-list">
          {networks.map((n) => (
            <li key={n.id}>
              <label>
                <input type="checkbox" checked={chosen.has(n.id)} disabled={busy} onChange={() => toggle(n.id)} />
                <span className="keep-name">{n.name || messages.untitled}</span>
                <span className="keep-when">
                  {[n.openByLink && words.openByLink, n.id === openNow ? words.openNow : n.lastChange && messages.changedAgo(n.lastChange)].filter(Boolean).join(' · ')}
                </span>
              </label>
            </li>
          ))}
        </ul>
        <div id="keep-about">
          <p>{words.keepLead}</p>
          {networks.some((n) => n.openByLink) && <p>{words.linksStop}</p>}
          {networks.some((n) => !n.openByLink) && <p>{words.notKept}</p>}
          <p>{words.onlyYours}</p>
        </div>
        <WindowNotices />
        <div className="keep-actions">
          <button type="button" className="ub-button" disabled={busy} onClick={onClose}>
            {words.notNow}
          </button>
          {/* not disabled while it works: the browser would take the focus out of the dialog */}
          <button type="button" className="ub-button primary keep-go" disabled={chosen.size === 0} aria-disabled={busy} onClick={() => !busy && void keep()}>
            {words.keepThem(networks.filter((n) => chosen.has(n.id)).length)}
          </button>
        </div>
      </div>
    </div>
  );
}

/** The start page's line while this browser still has networks from before the sign-in. */
export function KeepStrip({ messages }: { messages: Messages }) {
  const { claimable, openKeep } = useAccount();
  if (claimable.length === 0) {
    return null;
  }
  return (
    <aside className="guest-banner" aria-label={messages.account.keepLabel}>
      <Icon name="info" />
      <p>
        {messages.account.fromBefore(claimable.length)}
        {claimable.some((n) => !n.openByLink) && ` ${messages.account.guestsExpire}`}
      </p>
      <button type="button" className="ub-button" onClick={openKeep}>
        {messages.account.keep}
      </button>
    </aside>
  );
}
