// Who is signed in, for the whole page (issue #1347, docs/design/web-sign-in-ux.md). With sign-in off the server's
// /api/info has no `signIn`, nothing else is asked for and nothing here shows.

import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { createPortal } from 'react-dom';

import { ServiceError, editorUrl, fetchInfo, type ServiceInfo } from '../api';
import { START_PAGE } from './account';
import { forgetOtherAccounts } from '../home/recent';
import type { Messages } from '../i18n';
import { noticeAddress } from '../privacy/notice';
import { forgetExpired } from '../protocol/unsent';
import { AccountError, fetchAccount, type Account, type GuestLimit, type Outcome } from './account';
import { fetchClaimable, type Claimable } from './claim';
import { KeepDialog } from './KeepDialog';
import { SignInDialog, type DialogReason } from './SignInDialog';
import './account.css';

/** `unknown` until the server has answered; `off` when people cannot sign in here. */
export type SignInState = 'unknown' | 'off' | 'on';

export interface Notice {
  text: string;
  /** A problem stays until it is dismissed and interrupts a screen reader; the rest goes away by itself. */
  problem?: boolean;
  /** Offers to share the open network, and stays until it is dismissed: a button must not go away by itself (#1349). */
  share?: boolean;
  /** The text is that one has to wait this long, counted down (#1348). */
  seconds?: number;
  /**
   * Takes something away from the person, who may be about to use it in a window that is open (#3888): shown in that window
   * at once, as a problem and a wait are. Any other message waits until the window is closed (#4039).
   */
  window?: 'now';
  /** The account was deleted: the start page says so at the top, for as long as the page is there (#4039). */
  accountDeleted?: boolean;
  /** How many of its networks somebody else has now (#3825). */
  gave?: number;
}

/** The message there is, and what became of it so far. */
interface Shown extends Notice {
  /** It was there before the last window opened: it steps aside while one is open. */
  aside?: boolean;
  /** How long it still stays at the bottom. The same object for as long as the message is there, so that no change of it begins anew. */
  clock: { left: number };
  /** When the wait is over; it goes on counting wherever the message is, also while nobody sees it. */
  until: number;
}

const begin = (notice: Notice): Shown => ({ ...notice, clock: { left: NOTICE_MS }, until: Date.now() + (notice.seconds ?? 0) * 1000 });

export interface AccountContextValue {
  state: SignInState;
  /** Null while it is read, or if it could not be. */
  account: Account | null;
  refresh: () => Promise<Account | null>;
  openSignIn: (reason?: DialogReason) => void;
  notify: (notice: Notice) => void;
  /** A window opened that can show messages here; answers what to call when it closes. Only for `WindowNotices`. */
  openWindow: (place: HTMLElement) => () => void;
  /** What to do about a failed account call: sign in (again), or say that it failed. */
  explain: (error: unknown) => void;
  /** Offers signing in for a limit it lifts (#1348). False, and nothing shown, if there is none. */
  metLimit: (limit: GuestLimit | null | undefined) => boolean;
  /** As metLimit for a refused call, or counts down the wait after going too fast. False if it is neither. */
  refused: (error: unknown) => boolean;
  /** What this browser made before the sign-in and the account can still keep (#1348). */
  claimable: Claimable[];
  /** Offers to keep them. */
  openKeep: () => void;
  /** This network moved to the account by its own banner (#1349). It is not offered any more. */
  claimed: (id: string) => void;
  /** False while a window of the account is open or may still open, so that no other question is asked behind it. */
  mayAsk: boolean;
  /** Leaves this text for the page that is loaded next, and loads it: the network's, or this page again. */
  goWith: (notice: string | Notice, networkId?: string) => void;
  /** The Share dialog of the open network should open as soon as it is the account's and connected (#1349). */
  shareWanted: boolean;
  /** Asks for that, also of the page after signing in, or takes it back. */
  wantShare: (wanted: boolean) => void;
  /** The dates for networks from before accounts, if the operator set them. */
  legacyLinks: ServiceInfo['legacyLinks'] | null;
  /** The person has just deleted their account, and hasn't closed the line that says so (#4039). */
  accountDeleted: boolean;
  closeAccountDeleted: () => void;
  /** How many networks the deleted account gave away (#3825). */
  accountGave: number;
  /** Goes up each time networks moved to the account, so a list of them can be read again. */
  keptTimes: number;
  /** The address of this server's privacy notice; null if it has none (#3558). */
  privacyNotice: string | null;
  /** The address of this server's terms of use (#3863), as the editor links it, or null. */
  termsOfUse: string | null;
  /** This server counts page views (#1398). */
  countsVisits: boolean;
}

const nothing: AccountContextValue = {
  state: 'off',
  account: null,
  mayAsk: true,
  refresh: () => Promise.resolve(null),
  openSignIn: () => undefined,
  notify: () => undefined,
  openWindow: () => () => undefined,
  explain: () => undefined,
  metLimit: () => false,
  refused: () => false,
  claimable: [],
  openKeep: () => undefined,
  claimed: () => undefined,
  goWith: () => undefined,
  shareWanted: false,
  wantShare: () => undefined,
  legacyLinks: null,
  accountDeleted: false,
  closeAccountDeleted: () => undefined,
  accountGave: 0,
  keptTimes: 0,
  privacyNotice: null,
  termsOfUse: null,
  countsVisits: false,
};

/** What the page before this one left to say. */
const LEFT_NOTICE = 'unbbayes.notice';

/** Leaves a notice for the page that is loaded next in this tab. */
export function leaveNotice(notice: Notice): void {
  try {
    sessionStorage.setItem(LEFT_NOTICE, JSON.stringify(notice));
  } catch {
    // storage off: the page opens without the message
  }
}

function takeLeftNotice(): Notice | null {
  try {
    const left = sessionStorage.getItem(LEFT_NOTICE);
    sessionStorage.removeItem(LEFT_NOTICE);
    return left === null ? null : (JSON.parse(left) as Notice);
  } catch {
    return null;
  }
}

/** The network whose Share dialog is to open, kept across the sign-in and the page that opens after keeping the network. */
const SHARE_WANTED = 'unbbayes.share';

function shareIsWanted(): boolean {
  try {
    const wanted = sessionStorage.getItem(SHARE_WANTED);
    return wanted !== null && wanted === openNetwork();
  } catch {
    return false;
  }
}

const AccountContext = createContext<AccountContextValue>(nothing);

export function useAccount(): AccountContextValue {
  return useContext(AccountContext);
}

/** The id of the network this page has open, if any. */
const openNetwork = () => new URLSearchParams(location.search).get('network');

/** How long a toast stays. */
export const NOTICE_MS = 6000;
/** How long *Signed in as …* waits to hear whether there are networks to keep, whose window says it too (#4039). */
export const GREETING_MS = 2000;

export interface AccountProviderProps {
  messages: Messages;
  fetcher?: typeof fetch;
  /** What this page came back with from a provider (readOutcome), read once when the page starts. */
  outcome?: Outcome | null;
  /** Loads the page again, for the open network that just became the account's; tests replace it. */
  reload?: () => void;
  /** Loads another network's page; tests replace it. */
  go?: (networkId: string) => void;
  children: ReactNode;
}

export function AccountProvider({
  messages,
  fetcher = fetch,
  outcome = null,
  reload = () => location.reload(),
  go = (id) => location.assign(START_PAGE + editorUrl(id)),
  children,
}: AccountProviderProps) {
  const words = messages.account;
  const [state, setState] = useState<SignInState>('unknown');
  const [account, setAccount] = useState<Account | null>(null);
  const [dialog, setDialog] = useState<DialogReason | null>(null);
  const [notice, setShown] = useState<Shown | null>(null);
  const setNotice = useCallback((next: Notice | null) => setShown(next && begin(next)), []);
  const [accountDeleted, setAccountDeleted] = useState(false);
  const [accountGave, setAccountGave] = useState(0);
  /** The places for messages in the open windows, the topmost window's last. */
  const [windows, setWindows] = useState<HTMLElement[]>([]);
  const openCount = useRef(0);
  const openWindow = useCallback((place: HTMLElement) => {
    if (openCount.current++ === 0) {
      setShown((now) => now && { ...now, aside: true });
    }
    setWindows((all) => [...all, place]);
    return () => {
      openCount.current--;
      setWindows((all) => all.filter((w) => w !== place));
    };
  }, []);
  /** The window that nothing may lie over. */
  const over = windows.at(-1);
  const inWindow = over && notice && !notice.aside && (notice.problem || notice.seconds || notice.window === 'now');
  /** The region for problems comes with the sign-in. Its first text waits until it is there, or a screen reader may say nothing. */
  const [regionsThere, setRegionsThere] = useState(false);
  useEffect(() => setRegionsThere(state === 'on'), [state]);
  const [claimable, setClaimable] = useState<Claimable[]>([]);
  /** The networks the dialog that offers to keep them is open for. */
  const [keeping, setKeeping] = useState<Claimable[] | null>(null);
  /** The networks to keep were asked for after a sign-in, and the answer has not come. */
  const [offering, setOffering] = useState(false);
  const [keptTimes, setKeptTimes] = useState(0);
  const [legacyLinks, setLegacyLinks] = useState<ServiceInfo['legacyLinks'] | null>(null);
  const [privacyNotice, setPrivacyNotice] = useState<string | null>(null);
  const [termsOfUse, setTermsOfUse] = useState<string | null>(null);
  const [countsVisits, setCountsVisits] = useState(false);
  const [shareWanted, setShareWanted] = useState(shareIsWanted);
  const wantShare = useCallback((wanted: boolean) => {
    const id = openNetwork();
    try {
      if (wanted && id) {
        sessionStorage.setItem(SHARE_WANTED, id);
      } else {
        sessionStorage.removeItem(SHARE_WANTED);
      }
    } catch {
      // storage off: it opens on this page, and after a sign-in the person presses Share again
    }
    setShareWanted(wanted);
  }, []);
  /** The network this page has open was kept: it opens once the dialog is closed. */
  const openKept = useRef(false);

  const refresh = useCallback(async () => {
    try {
      const now = await fetchAccount(fetcher);
      // before anything is drawn for this answer: a sign-in that ended takes its private networks off the list
      forgetOtherAccounts(now.signedIn ? (now.id ?? null) : null);
      setAccount(now);
      return now;
    } catch {
      return null;
    }
  }, [fetcher]);

  useEffect(() => forgetExpired(), []);

  useEffect(() => {
    let current = true;
    let waiting: ReturnType<typeof setTimeout> | undefined;
    void (async () => {
      const info = await fetchInfo(fetcher).catch(() => null);
      if (!current) {
        return;
      }
      setLegacyLinks(info?.legacyLinks ?? null);
      const address = info?.signIn === true && info.privacyNotice;
      setPrivacyNotice(address ? noticeAddress(address, document.documentElement.lang) : null);
      const terms = info?.signIn === true && info.termsOfUse;
      setTermsOfUse(terms ? noticeAddress(terms, document.documentElement.lang) : null);
      setCountsVisits(Boolean(info?.analytics));
      if (info?.signIn !== true) {
        if (info) {
          forgetOtherAccounts(null);
        }
        setState('off');
        // what the page before this one did is said without sign-in too (a copy of a gallery model, #1339)
        const left = takeLeftNotice();
        if (left) {
          setNotice(left);
        }
        return;
      }
      const now = await refresh();
      if (!current) {
        return;
      }
      setState('on');
      const left = takeLeftNotice();
      if (left?.accountDeleted) {
        setAccountDeleted(true);
        setAccountGave(left.gave ?? 0);
      } else if (left) {
        setNotice(left);
      }
      if (now?.signedIn) {
        const greeting = outcome?.kind === 'done' ? begin({ text: words.signedInAs(now.displayName ?? '') }) : null;
        let greeted = false;
        const greet = () => {
          clearTimeout(waiting);
          if (greeting && !greeted && current) {
            greeted = true;
            setShown((shown) => shown ?? greeting); // a message that came meanwhile is newer
          }
        };
        if (greeting) {
          waiting = setTimeout(greet, GREETING_MS);
          setOffering(true);
        }
        // not worth a message if it fails: the next page asks again
        void fetchClaimable(fetcher).then((networks) => {
          if (current) {
            setOffering(false);
            setClaimable(networks);
            const offer = greeting !== null && networks.length > 0;
            setKeeping(offer ? networks : null);
            if (offer) {
              // the window says who signed in, also if it comes late
              clearTimeout(waiting);
              greeted = true;
              setShown((shown) => (shown?.clock === greeting.clock ? null : shown));
            } else {
              greet();
            }
          }
        }, () => {
          setOffering(false);
          greet();
        });
      }
      if (!outcome) {
        return;
      }
      if (outcome.kind !== 'done') {
        wantShare(false); // the sign-in it waited for did not happen
      }
      // only a provider this server has is named: the address could say anything
      const name = now?.providers.find((p) => p.id === outcome.provider)?.name ?? null;
      const { kind } = outcome;
      if (kind === 'done' || kind === 'linked') {
        if (!now?.signedIn) {
          // the provider said yes but no session came with this page: its cookie was refused
          setDialog({ kind: 'problem', text: words.problem[kind === 'done' ? 'failed' : 'link-failed'](name) });
        } else if (kind === 'linked' && name && now.identities?.some((i) => i.provider === outcome.provider)) {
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
      clearTimeout(waiting);
    };
  }, [fetcher, outcome, refresh, words, wantShare, setNotice]);

  useEffect(() => {
    if (!notice) {
      return;
    }
    if (notice.seconds) {
      const timer = setTimeout(() => setNotice(null), notice.until - Date.now());
      return () => clearTimeout(timer);
    }
    // while a window is open it stays there, waits or stands aside: its time runs only at the bottom
    if (notice.problem || notice.share || over) {
      return;
    }
    const { clock } = notice;
    const since = Date.now();
    const timer = setTimeout(() => setNotice(null), clock.left);
    return () => {
      clearTimeout(timer);
      clock.left -= Date.now() - since;
    };
  }, [notice, over, setNotice]);

  const metLimit = useCallback(
    (limit: GuestLimit | null | undefined) => {
      if (!limit) {
        return false;
      }
      // only a server with sign-in on has guests, so this can answer before the page has heard that it is
      setState('on');
      void refresh(); // the count of networks may have changed in another tab
      setDialog({ kind: 'limit', limit });
      return true;
    },
    [refresh],
  );
  const refused = useCallback(
    (error: unknown) => {
      if (state === 'on' && error instanceof ServiceError && error.status === 429 && error.retryAfter) {
        setNotice({ text: '', seconds: error.retryAfter });
        return true;
      }
      return error instanceof ServiceError && metLimit(error.guestLimit);
    },
    [state, metLimit, setNotice],
  );

  const value = useMemo<AccountContextValue>(
    () => ({
      state,
      account,
      refresh,
      openSignIn: (reason = { kind: 'start' }) => setDialog(reason),
      notify: setNotice,
      openWindow,
      metLimit,
      refused,
      // after a sign-out in this page they are a guest's again
      claimable: account?.signedIn ? claimable : [],
      openKeep: () => setKeeping(claimable),
      mayAsk: state !== 'unknown' && !offering && !dialog && !(keeping && account?.signedIn),
      claimed: (id) => {
        setClaimable((networks) => networks.filter((n) => n.id !== id));
        setKeptTimes((n) => n + 1);
      },
      shareWanted,
      wantShare,
      goWith: (left, networkId) => {
        leaveNotice(typeof left === 'string' ? { text: left } : left);
        if (networkId) {
          go(networkId);
        } else {
          reload();
        }
      },
      legacyLinks,
      accountDeleted,
      accountGave,
      closeAccountDeleted: () => setAccountDeleted(false),
      keptTimes,
      privacyNotice,
      termsOfUse,
      countsVisits,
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
    // go and reload are new functions on every render
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [state, account, offering, dialog, keeping, refresh, words, openWindow, setNotice, metLimit, refused, claimable, accountDeleted, accountGave, keptTimes, legacyLinks, shareWanted, wantShare, privacyNotice, termsOfUse, countsVisits],
  );

  const closeKeep = () => {
    setKeeping(null);
    // the editor was refused it, as the network was a guest's; now it opens
    if (openKept.current) {
      openKept.current = false;
      reload();
    } else {
      wantShare(false); // the network did not become the account's
    }
  };

  const kept = (ids: string[], all: boolean) => {
    const left = (networks: Claimable[]) => networks.filter((n) => !ids.includes(n.id));
    setClaimable(left);
    setKeeping((shown) => shown && left(shown));
    if (ids.length > 0) {
      setKeptTimes((n) => n + 1);
      openKept.current ||= ids.includes(openNetwork() ?? '');
      if (all && openKept.current) {
        leaveNotice({ text: words.kept(ids.length) }); // closing the dialog loads the page again
      } else if (all) {
        setNotice({ text: words.kept(ids.length) });
      }
    }
    if (all) {
      closeKeep();
    }
  };

  return (
    <AccountContext.Provider value={value}>
      {children}
      {state === 'on' && dialog && (
        <SignInDialog messages={messages} account={account} reason={dialog} refresh={refresh} privacyNotice={privacyNotice} termsOfUse={termsOfUse}
          onClose={() => {
            setDialog(null);
            wantShare(false);
          }}
        />
      )}
      {state === 'on' && keeping && account?.signedIn && !dialog && (
        <KeepDialog
          messages={messages}
          networks={keeping}
          openNow={openNetwork()}
          who={account.displayName ?? ''}
          fetcher={fetcher}
          onKept={kept}
          onSignedOut={(error) => {
            setKeeping(null);
            value.explain(error);
          }}
          onClose={closeKeep}
        />
      )}
      {inWindow && createPortal(<InWindow notice={notice} messages={messages} onClose={() => setNotice(null)} />, over)}
      {/* the region is there before its text, so a screen reader reads the text when it comes */}
      <div className="ub-toasts">
        <div role="status">{over ? null : notice?.seconds ? (
            <Countdown notice={notice} messages={messages} onClose={() => setNotice(null)} />
          ) : (
            notice && !notice.problem && (
              <Toast
                notice={notice}
                label={words.close}
                onClose={() => setNotice(null)}
                button={
                  notice.share && (
                    <button
                      type="button"
                      className="ub-button"
                      onClick={() => {
                        setNotice(null);
                        wantShare(true);
                      }}
                    >
                      {words.share}
                    </button>
                  )
                }
              />
            )
          )}</div>
        {state === 'on' && (
          <div role="alert">{regionsThere && !over && notice?.problem && <Toast notice={notice} label={words.close} onClose={() => setNotice(null)} />}</div>
        )}
      </div>
    </AccountContext.Provider>
  );
}

/** A toast in an open window. It is brought into view, and closing it leaves the focus in the window. */
function InWindow({ notice, messages, onClose }: { notice: Shown; messages: Messages; onClose: () => void }) {
  const place = useRef<HTMLDivElement>(null);
  useEffect(() => place.current?.scrollIntoView?.({ block: 'nearest' }), [notice]);
  const close = () => {
    const dialog = place.current?.closest<HTMLElement>('[aria-modal]');
    if (dialog && !dialog.hasAttribute('tabindex')) {
      dialog.tabIndex = -1;
    }
    // in Search, only its field has the keys
    (dialog?.querySelector<HTMLElement>('[role=combobox]') ?? dialog)?.focus();
    onClose();
  };
  return (
    <div ref={place}>
      {notice.seconds ? <Countdown notice={notice} messages={messages} onClose={close} /> : <Toast notice={notice} label={messages.account.close} onClose={close} />}
    </div>
  );
}

/** A toast that counts the seconds to wait; the page takes it away at the end. A screen reader hears only the first number. */
function Countdown({ notice, messages, onClose }: { notice: Shown; messages: Messages; onClose: () => void }) {
  const words = messages.account;
  const [, tick] = useState(0);
  const left = Math.max(1, Math.ceil((notice.until - Date.now()) / 1000));
  useEffect(() => {
    const timer = setInterval(() => tick((n) => n + 1), 1000);
    return () => clearInterval(timer);
  }, [notice.until]);
  return (
    <Toast notice={notice} label={words.close} onClose={onClose}>
      <span aria-hidden="true">{words.tooFast(left)}</span>
      <span className="ub-visually-hidden">{words.tooFast(notice.seconds ?? 0)}</span>
    </Toast>
  );
}

function Toast({ notice, label, onClose, button, children }: { notice: Notice; label: string; onClose: () => void; button?: ReactNode; children?: ReactNode }) {
  return (
    <div className={`ub-toast${notice.problem ? ' problem' : ''}`}>
      {children ?? <span>{notice.text}</span>}
      {button}
      <button type="button" className="ub-icon-button" aria-label={label} onClick={onClose}>
        <span aria-hidden="true">✕</span>
      </button>
    </div>
  );
}
