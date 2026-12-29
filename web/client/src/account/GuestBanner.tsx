// The line that tells a guest how long their networks last (issue #1348, docs/design/web-sign-in-ux.md §3).

import { useState } from 'react';

import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import { AcceptTerms } from '../privacy/AcceptTerms';
import { guestSection } from '../privacy/notice';
import { useAccount } from './AccountProvider';

const DISMISSED = 'unbbayes.guest-banner';

function dismissed(): boolean {
  try {
    return sessionStorage.getItem(DISMISSED) !== null;
  } catch {
    return false;
  }
}

export interface GuestBannerProps {
  messages: Messages;
  /** For the home page: says how many networks the guest has too, links the privacy notice, and gives the terms a line of their own. */
  count?: boolean;
}

/** Shows to a visitor who is not signed in, where people can sign in, until it is dismissed for this browser session. */
export function GuestBanner({ messages, count = false }: GuestBannerProps) {
  const { state, account, accountDeleted, openSignIn, privacyNotice, termsOfUse } = useAccount();
  const [hidden, setHidden] = useState(dismissed);
  const guest = account?.guest;
  // one line at a time: this one comes after the other is closed (#4039)
  if (state !== 'on' || !guest || hidden || accountDeleted) {
    return null;
  }
  const words = messages.account;
  return (
    <aside className="guest-banner" aria-label={words.guestBannerLabel}>
      <Icon name="info" />
      <p>
        {words.guestBanner(guest.keptDays)}
        {count && guest.networksUsed > 0 && ` ${words.networksUsed(guest.networksUsed, guest.limits.networks)}`}
        {count && privacyNotice && (
          <>
            {' '}
            <a href={guestSection(privacyNotice)} target="_blank" rel="noreferrer">
              {words.guestLearnMore}
              <span className="ub-visually-hidden"> ({words.opensInNewTab})</span>
            </a>
          </>
        )}
        {termsOfUse && (
          <>
            {' '}
            <span className="guest-terms">
              <AcceptTerms messages={messages} terms={termsOfUse} sentence={messages.privacy.guestAcceptsTerms} />
            </span>
          </>
        )}
      </p>
      <button type="button" className="ub-button" onClick={() => openSignIn()}>
        {words.signInToKeep}
      </button>
      <button
        type="button"
        className="ub-icon-button"
        aria-label={words.close}
        onClick={() => {
          setHidden(true);
          try {
            sessionStorage.setItem(DISMISSED, '1');
          } catch {
            // storage off: hidden until the page is left
          }
        }}
      >
        <span aria-hidden="true">✕</span>
      </button>
    </aside>
  );
}
