// The sign-in dialog (docs/design/web-sign-in-ux.md §2).

import { useEffect, useRef, type KeyboardEvent } from 'react';

import type { Messages } from '../i18n';
import { START_PAGE, waysIn, type Account, type GuestLimit } from './account';
import { ProviderForm, useLeaving } from './ProviderForm';

/** Why it opened: the person asked, a sign-in did not work, a change needs a fresh sign-in, or a guest met a limit (#1348). */
export type DialogReason = { kind: 'start' } | { kind: 'problem'; text: string } | { kind: 'again' } | { kind: 'limit'; limit: GuestLimit };

export interface SignInDialogProps {
  messages: Messages;
  account: Account | null;
  reason: DialogReason;
  refresh: () => Promise<Account | null>;
  onClose: () => void;
}

export function SignInDialog({ messages, account, reason, refresh, onClose }: SignInDialogProps) {
  const words = messages.account;
  const frame = useRef<HTMLDivElement>(null);
  const [leaving, leave] = useLeaving();
  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    // the first way in, or Close when there is none
    (frame.current?.querySelector<HTMLElement>('form button') ?? frame.current?.querySelector<HTMLElement>('button'))?.focus();
    return () => opener?.focus?.();
  }, []);

  /** Tab stays inside: the page behind is out of reach while the dialog is open. */
  const onKeyDown = (event: KeyboardEvent) => {
    // the editor's own shortcuts listen on the window
    event.stopPropagation();
    if (event.key === 'Escape') {
      onClose();
    } else if (event.key === 'Tab') {
      const stops = [...(frame.current?.querySelectorAll<HTMLElement>('a[href], button:not(:disabled)') ?? [])];
      const [first, last] = [stops[0], stops[stops.length - 1]];
      if (event.shiftKey ? document.activeElement === first : document.activeElement === last) {
        event.preventDefault();
        (event.shiftKey ? last : first)?.focus();
      }
    }
  };

  // signing in again must open the same account, so only its own providers are offered
  const again = reason.kind === 'again' && account?.signedIn === true;
  const providers = (account?.providers ?? []).filter((p) => !again || waysIn(account!).includes(p.id));
  const problem = reason.kind === 'problem' ? reason.text : account ? null : words.problem.error(null);
  const met = reason.kind === 'limit' && account?.guest ? words.limit[reason.limit](account.guest) : null;
  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div ref={frame} className="ub-dialog sign-in" role="dialog" aria-modal="true" aria-labelledby="sign-in-title" aria-describedby="sign-in-lead" onKeyDown={onKeyDown}>
        <div className="sign-in-head">
          <h2 id="sign-in-title">{words.dialogTitle}</h2>
          <button type="button" className="ub-icon-button" aria-label={words.close} onClick={onClose}>
            <span aria-hidden="true">✕</span>
          </button>
        </div>
        {problem && (
          <p className="sign-in-problem" role="alert">
            {problem}
          </p>
        )}
        <p id="sign-in-lead">{met ?? (again ? words.signInAgainLead : words.dialogLead)}</p>
        {account ? (
          providers.map((p) => (
            <ProviderForm key={p.id} action="/auth/login/" provider={p} className="sign-in-provider" leaving={leaving} onLeave={leave}>
              {words.continueWith(p.name)}
            </ProviderForm>
          ))
        ) : (
          <button type="button" className="ub-button" onClick={() => void refresh()}>
            {words.tryAgain}
          </button>
        )}
        <p className="sign-in-privacy">
          {words.whatWeKeep}{' '}
          <a href={messages.privacyUrl} target="_blank" rel="noreferrer">
            {words.privacyNotice}
            <span className="ub-visually-hidden"> ({words.opensInNewTab})</span>
          </a>
        </p>
        {reason.kind === 'limit' && reason.limit === 'networks' && (
          <a className="ub-button sign-in-networks" href={`${START_PAGE}#home-networks`} onClick={onClose}>
            {words.openMyNetworks}
          </a>
        )}
        <button type="button" className="sign-in-skip" onClick={onClose}>
          {account?.signedIn || reason.kind === 'limit' ? words.notNow : words.keepAsGuest}
        </button>
      </div>
    </div>
  );
}
