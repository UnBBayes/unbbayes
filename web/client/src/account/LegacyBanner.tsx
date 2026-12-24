// The banner on a network from before accounts, which opens for everyone with its link (issue #1349,
// docs/design/web-sign-in-ux.md §7). What it offers depends on whether this browser holds the network's key.
import { useState } from 'react';

import { ServiceError, copyNetwork, explainServiceError, ownerToken } from '../api';
import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import { useAccount } from './AccountProvider';
import { claimFailure, claimNetwork } from './claim';
import { useDialogKeys } from './useDialogKeys';

/** From how long before its link ends the banner warns. */
const SOON_MS = 14 * 24 * 60 * 60 * 1000;

const day = (at: string) => new Date(at).toLocaleDateString(document.documentElement.lang || undefined, { dateStyle: 'long' });

/**
 * The dates to show for a network that did not open, if that is because its link's time is over and this browser can still
 * claim it with its key; else null.
 */
export function useEndedLegacy(networkId: string): { end: string; claimBy: string } | null {
  const { legacyLinks } = useAccount();
  return legacyLinks && Date.parse(legacyLinks.end) <= Date.now() && ownerToken(networkId) !== null ? legacyLinks : null;
}

export interface LegacyBannerProps {
  messages: Messages;
  networkId: string;
  /** Null if the network did not open. */
  name: string | null;
  /** When its link ends; null for no date. */
  ends: string | null;
  /** Set once the link has ended: until when it can be claimed. */
  claimBy?: string;
  /** The open network is the account's now, so the editor connects again. */
  onClaimed: () => void;
  fetcher?: typeof fetch;
}

export function LegacyBanner({ messages, networkId, name, ends, claimBy, onClaimed, fetcher = fetch }: LegacyBannerProps) {
  const { state, account, openSignIn, notify, refused, claimed, goWith } = useAccount();
  const [asking, setAsking] = useState(false);
  const [copying, setCopying] = useState(false);
  const words = messages.account;
  if (state !== 'on') {
    return null;
  }
  const title = name || messages.untitled;
  const mine = ownerToken(networkId) !== null;
  const over = ends !== null && claimBy !== undefined;
  const soon = ends !== null && Date.parse(ends) - Date.now() < SOON_MS;

  const copy = async () => {
    setCopying(true);
    try {
      goWith(words.copyMade, (await copyNetwork(networkId, title, fetcher)).id);
    } catch (error) {
      setCopying(false);
      if (!refused(error)) {
        notify({ text: error instanceof ServiceError ? explainServiceError(error, messages) : messages.unreachable, problem: true });
      }
    }
  };

  const action = !account?.signedIn
    ? { label: mine ? words.signInToClaim : words.signInToCopy, run: () => openSignIn() }
    : mine
      ? { label: words.claim, run: () => setAsking(true) }
      : { label: words.saveCopy, run: () => !copying && void copy() };
  return (
    <>
      <aside className={`guest-banner${soon ? ' ended-strip' : ''}`} aria-label={words.legacyLabel}>
        <Icon name={soon ? 'triangle-alert' : 'info'} />
        <p>{over ? words.legacyEnded(day(ends), Date.parse(claimBy) > Date.now() ? day(claimBy) : null) : soon ? words.legacyEndsSoon(day(ends)) : words.legacyOpen(ends && day(ends))}</p>
        <button type="button" className="ub-button" aria-disabled={copying} onClick={action.run}>
          {action.label}
        </button>
      </aside>
      {asking && (
        <ClaimDialog
          messages={messages}
          networkId={networkId}
          name={title}
          fetcher={fetcher}
          onClose={() => setAsking(false)}
          onClaimed={() => {
            setAsking(false);
            claimed(networkId);
            if (over) {
              goWith(words.claimedNow(title));
            } else {
              onClaimed();
              notify({ text: words.claimedNow(title) });
            }
          }}
        />
      )}
    </>
  );
}

interface ClaimDialogProps {
  messages: Messages;
  networkId: string;
  name: string;
  fetcher: typeof fetch;
  onClaimed: () => void;
  onClose: () => void;
}

/** Asks before claiming, because it closes the link for whoever else uses it. */
function ClaimDialog({ messages, networkId, name, fetcher, onClaimed, onClose }: ClaimDialogProps) {
  const { explain } = useAccount();
  const words = messages.account;
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | null>(null);
  const { frame, onKeyDown } = useDialogKeys('.claim-cancel', () => !busy && onClose());

  const claim = async () => {
    setBusy(true);
    setProblem(null);
    try {
      await claimNetwork(networkId, fetcher);
    } catch (error) {
      const why = claimFailure(error);
      if (why === 'signed-out') {
        onClose();
        explain(error);
        return;
      }
      setBusy(false);
      setProblem(why === 'gone' ? words.ended['no-access'] : words.failed);
      return;
    }
    onClaimed();
  };

  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && !busy && onClose()}>
      <div ref={frame} className="ub-dialog sign-in" role="alertdialog" aria-modal="true" aria-label={words.claim} aria-describedby="claim-ask" onKeyDown={onKeyDown}>
        <p id="claim-ask">{words.claimAsk(name)}</p>
        {/* there before its text, so that a screen reader reads the text when it comes */}
        <div role="alert">{problem && <p className="sign-in-problem">{problem}</p>}</div>
        <div className="keep-actions">
          <button type="button" className="ub-button claim-cancel" aria-disabled={busy} onClick={() => !busy && onClose()}>
            {words.cancel}
          </button>
          <button type="button" className="ub-button primary" aria-disabled={busy} onClick={() => !busy && void claim()}>
            {words.claim}
          </button>
        </div>
      </div>
    </div>
  );
}
