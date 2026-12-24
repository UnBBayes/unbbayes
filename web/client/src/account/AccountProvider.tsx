// Who is signed in, for the whole page (issue #1347, docs/design/web-sign-in-ux.md). With sign-in off the server's
// /api/info has no `signIn`, nothing else is asked for and nothing here shows.

import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

import { fetchInfo } from '../api';
import type { Messages } from '../i18n';
import { AccountError, fetchAccount, type Account, type Outcome } from './account';
import { SignInDialog, type DialogReason } from './SignInDialog';
import './account.css';

/** `unknown` until the server has answered; `off` when people cannot sign in here. */
export type SignInState = 'unknown' | 'off' | 'on';

export interface Notice {
  text: string;
  /** A problem stays until it is dismissed and interrupts a screen reader; the rest goes away by itself. */
  problem?: boolean;
}

export interface AccountContextValue {
  state: SignInState;
  /** Null while it is read, or if it could not be. */
  account: Account | null;
  refresh: () => Promise<Account | null>;
  openSignIn: (reason?: DialogReason) => void;
  notify: (notice: Notice) => void;
  /** What to do about a failed account call: sign in (again), or say that it failed. */
  explain: (error: unknown) => void;
}

const nothing: AccountContextValue = {
  state: 'off',
  account: null,
  refresh: () => Promise.resolve(null),
  openSignIn: () => undefined,
  notify: () => undefined,
  explain: () => undefined,
};

const AccountContext = createContext<AccountContextValue>(nothing);

export function useAccount(): AccountContextValue {
  return useContext(AccountContext);
}

/** How long a toast stays. */
export const NOTICE_MS = 6000;

export interface AccountProviderProps {
  messages: Messages;
  fetcher?: typeof fetch;
  /** What this page came back with from a provider (readOutcome), read once when the page starts. */
  outcome?: Outcome | null;
  children: ReactNode;
}

export function AccountProvider({ messages, fetcher = fetch, outcome = null, children }: AccountProviderProps) {
  const words = messages.account;
  const [state, setState] = useState<SignInState>('unknown');
  const [account, setAccount] = useState<Account | null>(null);
  const [dialog, setDialog] = useState<DialogReason | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);

  const refresh = useCallback(async () => {
    try {
      const now = await fetchAccount(fetcher);
      setAccount(now);
      return now;
    } catch {
      return null;
    }
  }, [fetcher]);

  useEffect(() => {
    let current = true;
    void (async () => {
      const on = await fetchInfo(fetcher).then(
        (info) => info.signIn === true,
        () => false,
      );
      if (!current) {
        return;
      }
      if (!on) {
        setState('off');
        return;
      }
      const now = await refresh();
      if (!current) {
        return;
      }
      setState('on');
      if (!outcome) {
        return;
      }
      // only a provider this server has is named: the address could say anything
      const name = now?.providers.find((p) => p.id === outcome.provider)?.name ?? null;
      const { kind } = outcome;
      if (kind === 'done' || kind === 'linked') {
        if (!now?.signedIn) {
          // the provider said yes but no session came with this page: its cookie was refused
          setDialog({ kind: 'problem', text: words.problem[kind === 'done' ? 'failed' : 'link-failed'](name) });
        } else if (kind === 'done') {
          setNotice({ text: words.signedInAs(now.displayName ?? '') });
        } else if (name && now.identities?.some((i) => i.provider === outcome.provider)) {
          setNotice({ text: words.linked(name) });
        }
      } else if (kind === 'sign-in-again' && now?.signedIn) {
        setDialog({ kind: 'again' });
      } else if (now?.signedIn) {
        setNotice({ text: words.problem[kind](name), problem: true });
      } else {
        setDialog({ kind: 'problem', text: words.problem[kind](name) });
      }
    })();
    return () => {
      current = false;
    };
  }, [fetcher, outcome, refresh, words]);

  useEffect(() => {
    if (!notice || notice.problem) {
      return;
    }
    const timer = setTimeout(() => setNotice(null), NOTICE_MS);
    return () => clearTimeout(timer);
  }, [notice]);

  const value = useMemo<AccountContextValue>(
    () => ({
      state,
      account,
      refresh,
      openSignIn: (reason = { kind: 'start' }) => setDialog(reason),
      notify: setNotice,
      explain: (error) => {
        if (error instanceof AccountError && error.code === 'recent_sign_in_required') {
          setDialog({ kind: 'again' });
        } else if (error instanceof AccountError && error.status === 401) {
          void refresh();
          setDialog({ kind: 'problem', text: words.signedOutElsewhere });
        } else {
          setNotice({ text: words.failed, problem: true });
        }
      },
    }),
    [state, account, refresh, words],
  );

  return (
    <AccountContext.Provider value={value}>
      {children}
      {state === 'on' && dialog && (
        <SignInDialog messages={messages} account={account} reason={dialog} refresh={refresh} onClose={() => setDialog(null)} />
      )}
      {/* the region is there before its text, so a screen reader reads the text when it comes */}
      {state === 'on' && (
        <div className="ub-toasts">
          <div role="status">{notice && !notice.problem && <Toast notice={notice} label={words.close} onClose={() => setNotice(null)} />}</div>
          <div role="alert">{notice?.problem && <Toast notice={notice} label={words.close} onClose={() => setNotice(null)} />}</div>
        </div>
      )}
    </AccountContext.Provider>
  );
}

function Toast({ notice, label, onClose }: { notice: Notice; label: string; onClose: () => void }) {
  return (
    <div className={`ub-toast${notice.problem ? ' problem' : ''}`}>
      <span>{notice.text}</span>
      <button type="button" className="ub-icon-button" aria-label={label} onClick={onClose}>
        <span aria-hidden="true">✕</span>
      </button>
    </div>
  );
}
