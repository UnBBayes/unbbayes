// The sign-in dialog (docs/design/web-sign-in-ux.md §2).

import type { Messages } from '../i18n';
import { AcceptTerms } from '../privacy/AcceptTerms';
import { isOwn } from '../privacy/notice';
import { START_PAGE, waysIn, type Account, type GuestLimit } from './account';
import { ProviderForm, useLeaving } from './ProviderForm';
import { useDialogKeys } from './useDialogKeys';
import { WindowNotices } from './WindowNotices';

/** Why it opened: the person asked, a sign-in did not work, a change needs a fresh sign-in (deleting the account has its own words, #3824), a guest met a limit (#1348), or wants to share (#1349). */
export type DialogReason = { kind: 'start' } | { kind: 'problem'; text: string } | { kind: 'again'; deleting?: boolean } | { kind: 'limit'; limit: GuestLimit } | { kind: 'share' };

export interface SignInDialogProps {
  messages: Messages;
  account: Account | null;
  reason: DialogReason;
  refresh: () => Promise<Account | null>;
  /** The address of this server's privacy notice; without one the user guide's section on privacy is linked. */
  privacyNotice?: string | null;
  /** The address of this server's terms of use (#3863); without one the dialog says nothing about terms. */
  termsOfUse?: string | null;
  onClose: () => void;
}

export function SignInDialog({ messages, account, reason, refresh, privacyNotice = null, termsOfUse = null, onClose }: SignInDialogProps) {
  const words = messages.account;
  // the first way in, or Close when there is none
  const { frame, onKeyDown } = useDialogKeys('form button', onClose);
  const [leaving, leave] = useLeaving();

  // signing in again must open the same account, so only its own providers are offered
  const again = reason.kind === 'again' && account?.signedIn === true;
  const providers = (account?.providers ?? []).filter((p) => !again || waysIn(account!).includes(p.id));
  const problem = reason.kind === 'problem' ? reason.text : account ? null : words.problem.error(null);
  const met = reason.kind === 'limit' && account?.guest ? words.limit[reason.limit](account.guest) : null;
  // the age is a rule of the public copy, in its own terms; whoever runs another server decides about ages there (#3892)
  const age = !account?.signedIn && termsOfUse !== null && isOwn(termsOfUse);
  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div ref={frame} className="ub-dialog sign-in" role="dialog" aria-modal="true" aria-labelledby="sign-in-title" aria-describedby={age ? 'sign-in-lead sign-in-age' : 'sign-in-lead'} onKeyDown={onKeyDown}>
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
        <p id="sign-in-lead">{met ?? (reason.kind === 'share' ? words.shareSignIn : again ? (reason.kind === 'again' && reason.deleting ? words.signInToDelete : words.signInAgainLead) : words.dialogLead)}</p>
        {age && <p id="sign-in-age">{messages.privacy.minimumAge}</p>}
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
          <a href={privacyNotice ?? messages.privacyUrl} target="_blank" rel="noreferrer">
            {words.privacyNotice}
            <span className="ub-visually-hidden"> ({words.opensInNewTab})</span>
          </a>
        </p>
        {termsOfUse && (
          <p className="sign-in-privacy">
            <AcceptTerms messages={messages} terms={termsOfUse} sentence={messages.privacy.acceptTerms} />
          </p>
        )}
        {reason.kind === 'limit' && reason.limit === 'networks' && (
          <a className="ub-button sign-in-networks" href={`${START_PAGE}#home-networks`} onClick={onClose}>
            {words.openMyNetworks}
          </a>
        )}
        <WindowNotices />
        <button type="button" className="sign-in-skip" onClick={onClose}>
          {account?.signedIn || reason.kind === 'limit' || reason.kind === 'share' ? words.notNow : words.keepAsGuest}
        </button>
      </div>
    </div>
  );
}
