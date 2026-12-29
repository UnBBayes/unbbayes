// The line at the top of the start page after somebody deleted their account (issue #4039). It can't be undone, so the person
// should see at once that it worked: the line is in colour and stays until it is closed or the page is left.

import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import { useAccount } from './AccountProvider';

export function DeletedStrip({ messages }: { messages: Messages }) {
  const { accountDeleted, accountGave, closeAccountDeleted } = useAccount();
  const words = messages.account;
  // the region is always there, so that a screen reader reads its text when it comes
  return (
    <div role="status">
      {accountDeleted && (
        <div className="guest-banner account-deleted">
          <Icon name="check" />
          <p>
            <strong>{words.accountDeleted}</strong> {accountGave > 0 ? words.accountGave(accountGave) : words.accountDeletedMore}
          </p>
          <button type="button" className="ub-icon-button" aria-label={words.close} onClick={closeAccountDeleted}>
            <span aria-hidden="true">✕</span>
          </button>
        </div>
      )}
    </div>
  );
}
