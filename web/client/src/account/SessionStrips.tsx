// What the editor says when the server ended its connection for good, and which kept edits could not be made again (issue
// #3075, docs/design/web-sign-in-ux.md §12).

import { useState } from 'react';

import type { Messages } from '../i18n';
import type { AccessEnd, DroppedEdit, Full } from '../protocol/store';
import { Icon } from '../shell/Icon';
import { START_PAGE } from './account';
import { useAccount } from './AccountProvider';
import { listName } from './messages';

const MY_NETWORKS = `${START_PAGE}#home-networks`;

/** Whether this page's network is one the account can keep from before the sign-in (#1348). */
function useFromBefore(): boolean {
  const { claimable } = useAccount();
  const open = new URLSearchParams(location.search).get('network');
  return claimable.some((n) => n.id === open);
}

/**
 * The strip under the top bar: why this network cannot be edited here any more, how many edits wait for the account (`kept`) or
 * went with it (`lost`), and the way on.
 */
export function EndedStrip({ messages, ended, kept = 0, lost = 0 }: { messages: Messages; ended: AccessEnd; kept?: number; lost?: number }) {
  const { openSignIn, openKeep } = useAccount();
  const words = messages.account;
  const fromBefore = useFromBefore() && ended === 'no-access';
  return (
    <div role="alert" className="guest-banner ended-strip">
      <Icon name="triangle-alert" />
      <p>
        {fromBefore ? words.thisFromBefore : ended === 'signed-out' && kept > 0 ? words.signedOutKept(kept) : words.ended[ended]}
        {lost > 0 && ` ${words.notSaved(lost)}`}
      </p>
      {fromBefore && (
        <button type="button" className="ub-button" onClick={openKeep}>
          {words.keep}
        </button>
      )}
      {ended !== 'no-access' && (
        <button type="button" className="ub-button" onClick={() => openSignIn()}>
          {words.signIn}
        </button>
      )}
      {ended !== 'signed-out' && ended !== 'account-deleted' && (
        <a className="ub-button" href={MY_NETWORKS}>
          {ended === 'no-access' ? words.goToMyNetworks : words.openMyNetworks}
        </a>
      )}
    </div>
  );
}

/**
 * Says that there is no room for this editor yet, whose limit that is and what helps; it goes by itself (#3592). An account
 * is counted on all its devices. With `edits` waiting in this page it asks to keep the page open.
 */
export function FullStrip({ messages, full, signedIn, edits }: { messages: Messages; full: Full; signedIn: boolean; edits: boolean }) {
  const words = messages.account;
  return (
    <div role="status" className="guest-banner">
      <Icon name="info" />
      <p>
        {full === 'person' && signedIn ? words.fullAccount : words.full[full]}
        {edits && ` ${words.fullEdits}`}
      </p>
    </div>
  );
}

/**
 * Says how many edits could not be made, and lists them on request, until it is closed. With the network `closed` to this
 * browser some were made just now, so it does not say that they were kept; those that the server refused because only the owner may
 * edit now (#3888) weren't either, also once it is open again. It stands with the
 * notices over the canvas, so that neither covers the other (#3670).
 */
export function DroppedEdits({ messages, edits, closed, onClose }: { messages: Messages; edits: DroppedEdit[]; closed: boolean; onClose: () => void }) {
  const [shown, setShown] = useState(false);
  const words = messages.account;
  if (edits.length === 0) {
    return null;
  }
  return (
    <div role="alert" className="ub-toast problem dropped-edits">
      <span>{(edits.every((e) => e.refused) ? words.notSaved : closed || edits.some((e) => e.refused) ? words.lostEdits : words.droppedEdits)(edits.length)}</span>
      <button type="button" className="ub-button" aria-expanded={shown} onClick={() => setShown(!shown)}>
        {shown ? words.hide : words.show}
      </button>
      <button type="button" className="ub-icon-button" aria-label={words.close} onClick={onClose}>
        <span aria-hidden="true">✕</span>
      </button>
      {shown && (
        <ul>
          {edits.map((op) => (
            <li key={op.clientOpId}>
              {listName(op, words.edits)}
              {op.why && ` (${typeof op.why === 'string' ? words.whyNot[op.why] : words.wasDeleted(op.why.gone)})`}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
