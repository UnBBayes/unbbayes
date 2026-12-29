// The last section of the account page: deleting the account for good (issue #3824, docs/design/web-sign-in-ux.md §9).

import { useId, useState, type FormEvent } from 'react';

import { fetchInfo } from '../api';
import { forgetOtherAccounts } from '../home/recent';
import type { Messages } from '../i18n';
import { accountWasDeleted } from '../protocol/unsent';
import { AccountError, START_PAGE, deleteAccount, fetchDeletion, type Account, type Deletion } from './account';
import { leaveNotice, useAccount } from './AccountProvider';
import { useDialogKeys } from './useDialogKeys';
import { WindowNotices } from './WindowNotices';

/** How long a deleted network is kept where the server does not say. */
const DEFAULT_DAYS = 7;

/** What was typed is the name: upper and lower case and spaces around it don't matter, nor how the letters are encoded. */
export function sameName(typed: string, name: string): boolean {
  // several spaces look like one in the text that shows the name
  const plain = (text: string) => text.normalize('NFC').trim().replace(/\s+/g, ' ').toLowerCase();
  return plain(typed) === plain(name);
}

export interface DeleteAccountProps {
  account: Account;
  messages: Messages;
  fetcher: typeof fetch;
  leave: (url: string) => void;
}

export function DeleteAccount({ account, messages, fetcher, leave }: DeleteAccountProps) {
  const words = messages.account;
  const { explain, openSignIn } = useAccount();
  const [asking, setAsking] = useState<{ what: Deletion; days: number } | null>(null);
  const [busy, setBusy] = useState(false);

  const ask = async () => {
    setBusy(true);
    try {
      const [what, info] = await Promise.all([fetchDeletion(fetcher), fetchInfo(fetcher)]);
      setAsking({ what, days: info.deleteRetentionDays ?? DEFAULT_DAYS });
    } catch (error) {
      explain(error);
    } finally {
      setBusy(false);
    }
  };

  /** Deletes it and leaves the page. False if that failed and may work later. */
  const remove = async (): Promise<boolean> => {
    try {
      await deleteAccount(fetcher);
    } catch (error) {
      if (error instanceof AccountError && error.code === 'recent_sign_in_required') {
        setAsking(null);
        openSignIn({ kind: 'again', deleting: true });
        return true;
      }
      if (error instanceof AccountError && error.status === 401) {
        setAsking(null);
        explain(error);
        return true;
      }
      return false;
    }
    if (account.id !== undefined) {
      accountWasDeleted(account.id); // the server has said so
    }
    forgetOtherAccounts(null);
    leaveNotice({ text: words.accountDeleted, accountDeleted: true });
    leave(START_PAGE);
    return true;
  };

  return (
    <section aria-labelledby="account-delete">
      <h2 id="account-delete">{words.deleteAccount}</h2>
      <button type="button" className="ub-button danger" aria-disabled={busy} onClick={() => !busy && void ask()}>
        {words.deleteAccountOpen}
      </button>
      {asking && <DeleteDialog name={account.displayName ?? ''} {...asking} messages={messages} onDelete={remove} onClose={() => setAsking(null)} />}
    </section>
  );
}

interface DeleteDialogProps {
  name: string;
  what: Deletion;
  days: number;
  messages: Messages;
  onDelete: () => Promise<boolean>;
  onClose: () => void;
}

function DeleteDialog({ name, what, days, messages, onDelete, onClose }: DeleteDialogProps) {
  const words = messages.account;
  const [typed, setTyped] = useState('');
  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);
  const close = () => !busy && onClose();
  const { frame, onKeyDown } = useDialogKeys('input', close);
  const id = useId();
  const { networks, shared, deletedBefore } = what;
  const off = busy || !sameName(typed, name);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (off) {
      return;
    }
    setBusy(true);
    setFailed(false);
    if (!(await onDelete())) {
      setFailed(true);
      setBusy(false);
    }
  };

  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && close()}>
      <div ref={frame} className="ub-dialog delete-account" role="dialog" aria-modal="true" aria-labelledby={`${id}-title`} aria-describedby={`${id}-lead`} onKeyDown={onKeyDown}>
        <h2 id={`${id}-title`}>{words.deleteAccount}</h2>
        <div id={`${id}-lead`}>
          <p>
            <strong>{words.deletes(networks)}</strong> {words.deletesNow}
          </p>
          {deletedBefore && <p>{words.deletedBefore}</p>}
          {shared.length > 0 && (
            <p>
              {words.sharedLost(shared)} {words.exportShared}
            </p>
          )}
          {networks > 0 && (
            <p>
              {words.exportFirst} <a href={`${START_PAGE}#home-networks`}>{words.goToMyNetworks}</a>
            </p>
          )}
        </div>
        <form onSubmit={(e) => void submit(e)}>
          <label htmlFor={`${id}-name`}>{words.confirmName(name)}</label>
          <input id={`${id}-name`} type="text" autoComplete="off" spellCheck={false} aria-describedby={`${id}-when`} readOnly={busy} value={typed} onChange={(e) => setTyped(e.target.value)} />
          <p id={`${id}-when`} className="account-hint">
            {words.deletedWhen(networks > 0 ? days : null)}
          </p>
          {failed && (
            <p className="account-invalid" role="alert">
              {words.failed}
            </p>
          )}
          <WindowNotices />
          <div className="keep-actions">
            <button type="button" className="ub-button" aria-disabled={busy} onClick={close}>
              {words.cancel}
            </button>
            <button type="submit" className="ub-button danger" aria-disabled={off}>
              {words.deleteAccount}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
