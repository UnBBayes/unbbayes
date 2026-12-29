// The start page's lists with sign-in on (issue #1349, docs/design/web-sign-in-ux.md §6): the person's own networks, those
// shared with them, and the examples, each in a tab. Without sign-in the page keeps its one list (Home.tsx).
import { useCallback, useEffect, useLayoutEffect, useRef, useState, type KeyboardEvent, type ReactNode } from 'react';

import { ServiceError, deleteNetwork, editorUrl, explainServiceError, fetchInfo, listNetworks, ownerToken, restoreNetwork, type ListedNetwork } from '../api';
import { useAccount } from '../account/AccountProvider';
import { Ask } from '../account/Ask';
import { ClaimDialog } from '../account/LegacyBanner';
import { ShareDialog } from '../account/ShareDialog';
import { listLinks, listMembers, switchEditing } from '../account/sharing';
import type { Messages } from '../i18n';
import { clearOpened, forgetNetwork, recentNetworks, type RecentNetwork } from './recent';

/** The most the server lists, and the most networks an account can have. */
const ALL = 200;
/** How many rows a list shows at first, and how many more each time. */
const STEP = 50;

// the gallery is second, so that it is on the first line on a phone (#4042)
const TABS = ['networks', 'gallery', 'shared'] as const;
type Tab = (typeof TABS)[number];

/** The tab that the address names, `#home-networks` and so on; links to the page use it. */
function namedTab(): Tab | null {
  return TABS.find((tab) => location.hash === `#home-${tab}`) ?? null;
}

/** So that loading the page again keeps the tab, and that it opens when the tabs come. */
export function rememberTab(tab: Tab) {
  history.replaceState(history.state, '', `#home-${tab}`);
}

/** For comparing what is typed with a name: neither capitals nor accents count. */
const plain = (text: string) => text.normalize('NFKD').replace(/\p{M}/gu, '').toLowerCase();

export interface AccountNetworksProps {
  messages: Messages;
  fetcher: typeof fetch;
  /** The examples, for their tab, and how many there are. */
  gallery: ReactNode;
  models: number;
  /** Goes up each time the person asks for the gallery (#4042). It may have happened before the tabs were there. */
  browsed: number;
  onBrowse: () => void;
}

type Lists = { mine: ListedNetwork[]; shared: ListedNetwork[]; recent: RecentNetwork[] };

/** What the person is asked, or the dialog that is open, for one network. */
type Open = { kind: 'delete'; id: string; name: string; shared: boolean } | { kind: 'claim' | 'share'; id: string; name: string } | { kind: 'clear' };

export function AccountNetworks({ messages, fetcher, gallery, models, browsed, onBrowse }: AccountNetworksProps) {
  const { account, claimable, claimed, keptTimes, notify, openSignIn, refresh, refused } = useAccount();
  const words = messages.account;
  const accountId = account?.signedIn ? account.id : undefined;
  const signedIn = !!account?.signedIn;
  const [lists, setLists] = useState<Lists | null>(null);
  const [failed, setFailed] = useState(false);
  const [chosen, setChosen] = useState<Tab | null>(namedTab);
  const [open, setOpen] = useState<Open | null>(null);
  const [busy, setBusy] = useState(false);
  const [canDelete, setCanDelete] = useState(false);
  const [keptDays, setKeptDays] = useState(7);
  const [search, setSearch] = useState('');
  const [shown, setShown] = useState(STEP);
  const frame = useRef<HTMLElement>(null);
  const heading = useRef<HTMLHeadingElement>(null);
  /** Where the focus goes once the lists are drawn again: the button that had it is gone. */
  const focusNext = useRef<{ id: string; on: 'a' | 'button' } | null>(null);

  useEffect(() => {
    let current = true;
    fetchInfo(fetcher).then(
      (info) => {
        if (current) {
          setCanDelete(info.deleteAllowed === true);
          setKeptDays(info.deleteRetentionDays ?? 7);
        }
      },
      () => undefined, // no Delete then
    );
    return () => {
      current = false;
    };
  }, [fetcher]);

  const reads = useRef(0);
  const read = useCallback(async () => {
    const mine = ++reads.current;
    setFailed(false);
    try {
      const [own, shared] = await Promise.all([
        listNetworks(fetcher, ALL, '&scope=mine&deleted=true'),
        accountId ? listNetworks(fetcher, ALL, '&scope=shared') : [],
      ]);
      if (mine === reads.current) {
        setLists({ mine: own, shared, recent: recentNetworks().filter((n) => n.account === undefined || n.account === accountId) });
      }
    } catch {
      if (mine === reads.current) {
        setLists(null);
        setFailed(true);
      }
    }
  }, [fetcher, accountId]);
  useEffect(() => {
    void read();
    return () => {
      reads.current++; // an answer for another account, or for a page that is gone, is not wanted any more
    };
  }, [read, keptTimes]);

  useLayoutEffect(() => {
    const next = focusNext.current;
    if (lists && next) {
      focusNext.current = null;
      const row = [...(frame.current?.querySelectorAll<HTMLElement>('li[data-network]') ?? [])].find((li) => li.dataset.network === next.id);
      (row?.querySelector<HTMLElement>(next.on) ?? heading.current)?.focus();
    }
  }, [lists]);

  // from the account's menu on this very page, only the address changes
  useEffect(() => {
    const follow = () => {
      setChosen(namedTab());
      if (namedTab()) {
        frame.current?.scrollIntoView?.(); // the browser found no such place while another tab was open
        void read(); // another page may have changed them meanwhile
      }
    };
    window.addEventListener('hashchange', follow);
    return () => window.removeEventListener('hashchange', follow);
  }, [read]);
  // the page came with the address of a tab: not there yet when the browser looked for it, nor long enough before its rows
  const arriving = useRef(namedTab() !== null);
  useEffect(() => {
    if (arriving.current && (lists || failed)) {
      arriving.current = false;
      frame.current?.scrollIntoView?.();
    }
  }, [lists, failed]);

  const wasThere = useRef(false);
  useEffect(() => {
    const late = !wasThere.current; // the tabs come only now
    wasThere.current = true;
    if (browsed === 0) {
      return;
    }
    if (late && document.activeElement !== document.body) {
      arriving.current = false; // the person has gone on to something else
      return;
    }
    setChosen('gallery');
    frame.current?.scrollIntoView?.();
    document.getElementById('home-tab-gallery')?.focus({ preventScroll: true });
  }, [browsed]);

  // what somebody gave this account stands at the top until its note is closed (#3825)
  const live = [...(lists?.mine.filter((n) => !n.deletedAt) ?? [])].sort((a, b) => Number(b.given === true) - Number(a.given === true));
  const deleted = lists?.mine.filter((n) => n.deletedAt) ?? [];
  const known = new Set([...(lists?.mine ?? []), ...(lists?.shared ?? [])].map((n) => n.id));
  const here = (lists?.recent ?? []).filter((n) => !known.has(n.id));
  // from before accounts: this browser has their key. The server says which of them an account can still claim
  const legacy = here.filter((n) => ownerToken(n.id) !== null && (!signedIn || claimable.some((c) => c.id === n.id)));
  // by a link: one made here as a guest and not kept is not, and the strip with `Keep…` has it
  const opened = here.filter((n) => ownerToken(n.id) === null && !(signedIn && claimable.some((c) => c.id === n.id)));
  const count = live.length + legacy.length;

  // a guest who has nothing yet finds the examples; anybody else their networks
  const nothing = lists !== null && count + deleted.length + opened.length === 0;
  const tab: Tab = chosen && (chosen !== 'shared' || signedIn) ? chosen : !signedIn && nothing ? 'gallery' : 'networks';
  const tabs = TABS.filter((t) => t !== 'shared' || signedIn);
  const label = (t: Tab) =>
    t === 'gallery'
      ? `${words.galleryTab} (${models})`
      : `${t === 'shared' ? words.sharedWithMe : signedIn ? words.myNetworks : words.guestNetworksHeading}${lists ? ` (${t === 'shared' ? lists.shared.length : count})` : ''}`;
  const choose = (t: Tab) => {
    setChosen(t);
    rememberTab(t);
  };
  const onTabKey = (event: KeyboardEvent) => {
    const at = tabs.indexOf(tab);
    const to = { ArrowRight: at + 1, ArrowLeft: at - 1 + tabs.length, Home: 0, End: tabs.length - 1 }[event.key];
    if (to !== undefined) {
      event.preventDefault();
      choose(tabs[to % tabs.length]);
      document.getElementById(`home-tab-${tabs[to % tabs.length]}`)?.focus();
    }
  };

  const wanted = plain(search.trim());
  const found = (n: { name: string | null }) => plain(n.name || messages.untitled).includes(wanted);
  const rows = [
    ...live.filter(found).map((n) => ({ kind: 'live' as const, n })),
    ...legacy.filter(found).map((n) => ({ kind: 'legacy' as const, n })),
    ...deleted.filter(found).map((n) => ({ kind: 'deleted' as const, n })),
  ];
  const openedFound = opened.filter(found);

  /** One change at a time; what went wrong is said in a toast. */
  const change = async (id: string, on: 'a' | 'button', run: () => Promise<void>, problem: string) => {
    if (busy) {
      return;
    }
    setBusy(true);
    try {
      await run();
      focusNext.current = { id, on };
      void refresh(); // the guest's banner counts the networks
      await read();
    } catch (error) {
      if (!refused(error)) {
        notify({ text: error instanceof ServiceError && error.code === 'example_copy' ? messages.deleteExampleCopy : error instanceof ServiceError ? problem : words.unreachable, problem: true });
      }
    } finally {
      setBusy(false);
      setOpen(null);
    }
  };
  const remove = (id: string) =>
    change(
      id,
      'button',
      async () => {
        await deleteNetwork(id, fetcher);
        forgetNetwork(id); // it must not come back from this browser's list
      },
      messages.deleteNetworkFailed,
    );
  const restore = (id: string) =>
    change(
      id,
      'a',
      () =>
        restoreNetwork(id, fetcher).catch((error: unknown) => {
          if (error instanceof ServiceError && error.guestLimit === undefined && error.code === 'not_allowed') {
            notify({ text: explainServiceError(error, messages), problem: true });
            return;
          }
          throw error;
        }),
      messages.restoreFailed,
    );
  const askDelete = async (n: ListedNetwork) => {
    if (busy) {
      return;
    }
    let shared = false;
    if (signedIn) {
      setBusy(true);
      try {
        const [links, members] = await Promise.all([listLinks(n.id, fetcher), listMembers(n.id, fetcher)]);
        shared = links.length + members.length > 0;
      } catch {
        shared = true; // not known: the warning does no harm
      }
      setBusy(false);
    }
    setOpen({ kind: 'delete', id: n.id, name: n.name || messages.untitled, shared });
  };

  return (
    <section ref={frame} className="home-lists" id={`home-${tab}`}>
      <div className="home-tabs">
        <div role="tablist" aria-label={words.networksLabel} onKeyDown={onTabKey}>
          {tabs.map((t) => (
            <button key={t} type="button" role="tab" id={`home-tab-${t}`} aria-selected={t === tab} aria-controls="home-list" tabIndex={t === tab ? 0 : -1} onClick={() => choose(t)}>
              {label(t)}
            </button>
          ))}
        </div>
        {tab === 'networks' && !nothing && lists && (
          <input
            type="search"
            aria-label={words.searchNetworks}
            placeholder={words.searchNetworks}
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setShown(STEP);
            }}
          />
        )}
      </div>
      <div role="tabpanel" id="home-list" aria-labelledby={`home-tab-${tab}`} aria-busy={tab !== 'gallery' && !lists && !failed}>
        {tab === 'gallery' ? (
          gallery
        ) : failed ? (
          <div className="home-failed" role="alert">
            <p>{words.networksFailed}</p>
            <button type="button" className="ub-button" onClick={() => void read()}>
              {words.tryAgain}
            </button>
          </div>
        ) : !lists ? (
          <div className="home-waiting" aria-hidden="true">
            <span />
            <span />
            <span />
          </div>
        ) : tab === 'shared' ? (
          <Shared networks={lists.shared} messages={messages} providers={account?.providers ?? []} />
        ) : (
          <>
            {/* the focus comes here when the row that had it is gone */}
            <h2 ref={heading} tabIndex={-1} className="home-list-heading">
              {signedIn ? words.myNetworks : words.guestNetworksHeading}
            </h2>
            {count + deleted.length === 0 && (
              <p className="home-note">
                {words.noNetworks}{' '}
                <button type="button" className="ub-button" onClick={onBrowse}>
                  {words.browseGallery}
                </button>
              </p>
            )}
            <p role="status" className="home-note">
              {wanted && rows.length + openedFound.length === 0 && words.noneFound}
            </p>
            {rows.length > 0 && (
              <ul className="home-rows">
                {rows.slice(0, shown).map((row) => {
                  const name = row.n.name || messages.untitled;
                  if (row.kind === 'deleted') {
                    const { id, deletedAt, restorableUntil } = row.n;
                    return (
                      <Row key={id} id={id} name={name} detail={signedIn ? words.deletedRow(messages.changedAgo(deletedAt!), new Date(restorableUntil!)) : words.deletedOn(new Date(deletedAt!))}>
                        <button type="button" className="ub-button" aria-label={`${messages.restoreNetwork}: ${name}`} aria-disabled={busy} onClick={() => void restore(id)}>
                          {messages.restoreNetwork}
                        </button>
                      </Row>
                    );
                  }
                  if (row.kind === 'legacy') {
                    const { id } = row.n;
                    return (
                      <Row key={id} id={id} name={name} opens detail={words.beforeAccounts}>
                        <button type="button" className="ub-button" aria-label={`${signedIn ? words.claim : words.signInToClaim}: ${name}`} onClick={() => (signedIn ? setOpen({ kind: 'claim', id, name }) : openSignIn())}>
                          {signedIn ? words.claim : words.signInToClaim}
                        </button>
                      </Row>
                    );
                  }
                  const { id, lastChange, version, onlyOwnerEdits, given } = row.n;
                  return (
                    <Row key={id} id={id} name={name} opens detail={[given && words.givenToYou, words.edited(messages.changedAgo(lastChange)), onlyOwnerEdits && words.onlyWatchRow].filter(Boolean).join(' · ')} title={`${messages.editCount(version)} · ${new Date(lastChange).toLocaleString()}`}>
                      <>
                        {signedIn && (
                          <button type="button" className="ub-button" aria-label={`${words.share}: ${name}`} onClick={() => setOpen({ kind: 'share', id, name })}>
                            {words.share}
                          </button>
                        )}
                        {canDelete && (
                          <button type="button" className="ub-button" aria-label={`${messages.deleteNetwork}: ${name}`} aria-disabled={busy} onClick={() => void askDelete(row.n)}>
                            {messages.deleteNetwork}
                          </button>
                        )}
                      </>
                    </Row>
                  );
                })}
              </ul>
            )}
            {rows.length > shown && (
              <button type="button" className="ub-button" onClick={() => setShown(shown + STEP)}>
                {words.showMore}
              </button>
            )}
            {openedFound.length > 0 && (
              <section aria-labelledby="home-opened" className="home-opened">
                <div>
                  <h3 id="home-opened" title={words.onlyThisBrowser}>
                    {words.openedHere}
                  </h3>
                  <button type="button" className="ub-button" onClick={() => setOpen({ kind: 'clear' })}>
                    {words.clearList}
                  </button>
                </div>
                <ul className="home-rows">
                  {openedFound.map((n) => (
                    <Row key={n.id} id={n.id} name={n.name || messages.untitled} opens detail={words.openedOn(new Date(n.openedAt))} />
                  ))}
                </ul>
              </section>
            )}
          </>
        )}
      </div>
      {open?.kind === 'delete' && (
        <Ask text={words.deleteAsk(open.name, keptDays, open.shared)} yes={messages.deleteNetwork} no={words.cancel} busy={busy} onYes={() => void remove(open.id)} onNo={() => setOpen(null)} />
      )}
      {open?.kind === 'clear' && (
        <Ask
          text={words.clearAsk}
          yes={words.clear}
          no={words.cancel}
          onYes={() => {
            clearOpened();
            focusNext.current = { id: '', on: 'a' }; // to the heading
            setOpen(null);
            void read();
          }}
          onNo={() => setOpen(null)}
        />
      )}
      {open?.kind === 'share' && account && (
        <ShareDialog
          messages={messages}
          networkId={open.id}
          name={open.name}
          account={account}
          fetcher={fetcher}
          onlyOwnerEdits={lists?.mine.find((n) => n.id === open.id)?.onlyOwnerEdits === true}
          onSwitch={async (onlyOwner) => {
            await switchEditing(open.id, onlyOwner, fetcher);
            setLists((all) => all && { ...all, mine: all.mine.map((n) => (n.id === open.id ? { ...n, onlyOwnerEdits: onlyOwner } : n)) });
          }}
          onClose={() => setOpen(null)}
        />
      )}
      {open?.kind === 'claim' && (
        <ClaimDialog
          messages={messages}
          networkId={open.id}
          name={open.name}
          fetcher={fetcher}
          onClose={() => setOpen(null)}
          onClaimed={() => {
            focusNext.current = { id: open.id, on: 'a' };
            setOpen(null);
            notify({ text: words.claimedNow(open.name) });
            claimed(open.id); // reads the lists again
          }}
        />
      )}
    </section>
  );
}

interface RowProps {
  id: string;
  name: string;
  detail: string;
  title?: string;
  /** Whether the name is a link to the editor. */
  opens?: boolean;
  /** The buttons. */
  children?: ReactNode;
}

function Row({ id, name, detail, title, opens = false, children }: RowProps) {
  return (
    <li data-network={id}>
      <span className="home-row-name" title={name}>
        {opens ? <a href={editorUrl(id)}>{name}</a> : name}
      </span>
      <span className="home-row-detail" title={title}>
        {detail}
      </span>
      {children && <span className="home-row-actions">{children}</span>}
    </li>
  );
}

function Shared({ networks, messages, providers }: { networks: ListedNetwork[]; messages: Messages; providers: { id: string; name: string }[] }) {
  const words = messages.account;
  if (networks.length === 0) {
    return <p className="home-note">{words.nothingShared}</p>;
  }
  return (
    <ul className="home-rows">
      {networks.map((n) => {
        // names can be chosen freely, so what the owner signs in with is there too
        const by = n.byProviders?.map((id) => providers.find((p) => p.id === id)?.name ?? id).join(', ');
        return (
          <li key={n.id} data-network={n.id}>
            <span className="home-row-name" title={n.name || messages.untitled}>
              <a href={editorUrl(n.id)}>{n.name || messages.untitled}</a>
            </span>
            <span className="home-row-detail">
              {n.by}
              {by && ` (${by})`} · {words.edited(messages.changedAgo(n.lastChange))}
            </span>
            {n.role && <span className="home-role">{words.roles[n.role]}</span>}
          </li>
        );
      })}
    </ul>
  );
}
