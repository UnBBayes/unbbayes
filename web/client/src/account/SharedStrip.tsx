// The strip on a network that somebody shared by a link (issue #1349, docs/design/web-sign-in-ux.md §8). Joining is only ever
// by its button, and what the owner will then see is said before.
import { useId, useState } from 'react';

import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import type { Account } from './account';
import { useAccount } from './AccountProvider';
import { joinFailure, joinNetwork, type Shared } from './sharing';

/** The providers by the names people know, as a list in the page's language: "Google and GitHub". */
function named(ids: string[], account: Account): string {
  const names = ids.map((id) => account.providers.find((p) => p.id === id)?.name ?? id);
  return new Intl.ListFormat(document.documentElement.lang || undefined).format(names);
}

export interface SharedStripProps {
  messages: Messages;
  networkId: string;
  shared: Shared;
  /** They could edit, but the owner has switched that off for now (#3888). */
  watching?: boolean;
  /** The person is a member now, so the editor connects again. */
  onJoined: () => void;
  fetcher?: typeof fetch;
}

export function SharedStrip({ messages, networkId, shared, watching = false, onJoined, fetcher = fetch }: SharedStripProps) {
  const { state, account, openSignIn, notify, explain } = useAccount();
  const [busy, setBusy] = useState(false);
  const said = useId();
  const words = messages.account;
  // a member has nothing to do here; and without the account it isn't known which of the two texts is right
  if (state !== 'on' || !account || shared.member || (account.signedIn && shared.by === undefined)) {
    return null;
  }
  const may = watching ? 'watch' : shared.role === 'editor' ? 'edit' : 'view';

  const join = async () => {
    setBusy(true);
    try {
      await joinNetwork(networkId, fetcher);
    } catch (error) {
      setBusy(false);
      const why = joinFailure(error);
      if (why === 'signed-out') {
        explain(error);
      } else {
        notify({ text: why === 'broken' ? `${words.linkBroken}. ${words.linkBrokenWhy}` : why === 'full' ? words.membersFull : words.failed, problem: true });
      }
      return;
    }
    notify({ text: words.joined });
    onJoined();
  };

  const [text, button, run] = account.signedIn
    ? [
        words.sharedBy(shared.by ?? '', named(shared.byProviders ?? [], account), may, named((account.identities ?? []).map((i) => i.provider), account)),
        words.join,
        () => !busy && void join(),
      ] as const
    : [words.sharedWithYou(may), words.signIn, () => openSignIn()] as const;
  return (
    <aside className="guest-banner shared-strip" aria-label={words.sharedLabel}>
      <Icon name="info" />
      <p id={said}>
        {text.before}{' '}
        {/* described by the whole strip: whoever comes here with the keyboard hears what joining shows before pressing */}
        <button type="button" className="ub-button" aria-disabled={busy} aria-describedby={said} onClick={run}>
          {button}
        </button>{' '}
        {text.after}
      </p>
    </aside>
  );
}
