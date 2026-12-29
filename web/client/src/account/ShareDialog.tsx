// The owner's Share dialog (issue #1349, docs/design/web-sign-in-ux.md §8): links that open the network, and the people who joined.
import { useCallback, useEffect, useId, useRef, useState } from 'react';
import { flushSync } from 'react-dom';

import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import { AccountError, type Account } from './account';
import { useAccount } from './AccountProvider';
import { Ask } from './Ask';
import {
  LINK_DAYS,
  changeRole,
  copyText,
  linkAddress,
  linkEnd,
  listLinks,
  listMembers,
  makeLink,
  removeMember,
  revokeLink,
  someoneEdits,
  works,
  type LinkEnd,
  type Member,
  type NewShareLink,
  type Role,
  type ShareLink,
} from './sharing';
import { useDialogKeys } from './useDialogKeys';
import { WindowNotices } from './WindowNotices';

export interface ShareDialogProps {
  messages: Messages;
  networkId: string;
  name: string | null;
  account: Account;
  /** Whether nobody but the owner may edit now (#3888). */
  onlyOwnerEdits: boolean;
  /** Switches that; fails as the server did. */
  onSwitch: (onlyOwner: boolean) => Promise<void>;
  onClose: () => void;
  fetcher?: typeof fetch;
}

/** What the person is asked before it is done. */
type Question = { revoke: ShareLink } | { remove: Member };

/** Two names that look alike to a reader. */
const alike = (a: string, b: string) => a.normalize('NFKC').trim().toLowerCase() === b.normalize('NFKC').trim().toLowerCase();

export function ShareDialog({ messages, networkId, name, account, onlyOwnerEdits, onSwitch, onClose, fetcher = fetch }: ShareDialogProps) {
  const words = messages.account;
  const { explain } = useAccount();
  const [links, setLinks] = useState<ShareLink[] | null>(null);
  const [members, setMembers] = useState<Member[]>([]);
  const [unread, setUnread] = useState(false);
  const [made, setMade] = useState<NewShareLink | null>(null);
  const [problem, setProblem] = useState<string | null>(null);
  const [asked, setAsked] = useState<Question | null>(null);
  const [busy, setBusy] = useState(false);
  /** What the person asked the switch for, until the server has answered. */
  const [wanted, setWanted] = useState<boolean | null>(null);
  const onlyWatch = wanted ?? onlyOwnerEdits;
  /** What the switch did, or why not, until the next action. `spoken` is only for a screen reader: the text above it says the same. */
  const [switched, setSwitched] = useState<{ text: string; problem?: boolean; spoken?: boolean } | null>(null);
  /** Whether the new link could be copied, until the next action (#4039). */
  const [copied, setCopied] = useState<{ text: string; problem?: boolean } | null>(null);
  /** Who may only view since this dialog changed it: an edit link that still works would let them edit again. */
  const [lowered, setLowered] = useState<ReadonlySet<string>>(new Set());
  const { frame, onKeyDown } = useDialogKeys('.share-new', () => !busy && onClose());
  const switchHint = useId();
  const linksHead = useRef<HTMLHeadingElement>(null);
  const peopleHead = useRef<HTMLHeadingElement>(null);

  const whyFailed = (error: unknown) =>
    !(error instanceof AccountError) ? words.unreachable : error.status === 404 || error.status === 403 ? words.ended['no-access'] : words.failed;
  /** Signed out meanwhile: only signing in helps. Anything else may pass, and is said here. */
  const failed = (error: unknown) => {
    if (error instanceof AccountError && error.status === 401) {
      onClose();
      explain(error);
    } else {
      setProblem(whyFailed(error));
    }
  };
  const fail = useRef(failed);
  fail.current = failed;

  const read = useCallback(async () => {
    setUnread(false);
    setProblem(null);
    try {
      const [theLinks, thePeople] = await Promise.all([listLinks(networkId, fetcher), listMembers(networkId, fetcher)]);
      setLinks(theLinks);
      setMembers(thePeople);
    } catch (error) {
      setUnread(true);
      fail.current(error);
    }
  }, [networkId, fetcher]);
  useEffect(() => void read(), [read]);

  /** One change at a time; answers whether it was made. */
  const change = async (run: () => Promise<void>): Promise<boolean> => {
    if (busy) {
      return false;
    }
    setBusy(true);
    setProblem(null);
    setSwitched(null);
    setCopied(null);
    try {
      await run();
      return true;
    } catch (error) {
      failed(error);
      return false;
    } finally {
      setBusy(false);
    }
  };

  const working = (links ?? []).filter((l) => works(l));

  /** Shows at once, and goes back if the server doesn't do it. What it says stands right below the switch. */
  const flip = () => {
    const on = !onlyWatch;
    return change(async () => {
      setWanted(on);
      try {
        await onSwitch(on);
        // while the lists aren't read, nothing is claimed about them
        const nobody = !on && links !== null && !someoneEdits(links, members);
        setSwitched({ text: on ? words.nowOnlyWatch : nobody ? words.nowNobodyEdits : words.nowEditAgain, spoken: !nobody });
      } catch (error) {
        if (error instanceof AccountError && error.status === 401) {
          throw error;
        }
        setSwitched({ text: whyFailed(error), problem: true });
      } finally {
        setWanted(null);
      }
    });
  };

  const make = (role: Role, end: Date | null) =>
    change(async () => {
      try {
        const link = await makeLink(networkId, role, end, fetcher);
        setMade(link);
        setLinks((all) => [...(all ?? []), link]);
      } catch (error) {
        if (error instanceof AccountError && error.code === 'not_allowed') {
          setProblem(words.linksFull);
          return;
        }
        throw error;
      }
    });

  const answer = async (question: Question) => {
    const done = await change(async () => {
      if ('revoke' in question) {
        await revokeLink(networkId, question.revoke.id, fetcher);
        setLinks((all) => (all ?? []).filter((l) => l.id !== question.revoke.id));
        setMade((link) => (link?.id === question.revoke.id ? null : link));
      } else {
        await removeMember(networkId, question.remove.id, fetcher);
        setMembers((all) => all.filter((m) => m.id !== question.remove.id));
      }
    });
    // drawn at once, so that the focus moves before any key can be pressed (#3713)
    flushSync(() => setAsked(null));
    if (done) {
      // the row with the button that had the focus is gone
      ('revoke' in question ? linksHead : peopleHead).current?.focus();
    }
  };

  const setRole = (member: Member, role: Role) =>
    change(async () => {
      let now: Member;
      try {
        now = await changeRole(networkId, member.id, role, fetcher);
      } catch (error) {
        if (error instanceof AccountError && error.code === 'unknown_member') {
          // removed in another tab, or their account is deleted: the network is still the owner's
          flushSync(() => setMembers((all) => all.filter((m) => m.id !== member.id)));
          peopleHead.current?.focus();
          return;
        }
        throw error;
      }
      setMembers((all) => all.map((m) => (m.id === member.id ? now : m)));
      setLowered((ids) => {
        const next = new Set(ids);
        if (role === 'viewer') {
          next.add(member.id);
        } else {
          next.delete(member.id);
        }
        return next;
      });
    });

  const me = account.displayName ?? '';
  const providers = (ids: string[]) =>
    new Intl.ListFormat(document.documentElement.lang || undefined).format(ids.map((id) => account.providers.find((p) => p.id === id)?.name ?? id));
  return (
    <>
      <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && !busy && onClose()}>
        <div ref={frame} className="ub-dialog share-dialog" role="dialog" aria-modal="true" aria-labelledby="share-title" aria-describedby="share-about" onKeyDown={onKeyDown}>
          <div className="sign-in-head">
            <h2 id="share-title">{words.shareTitle(name || messages.untitled)}</h2>
            <button type="button" className="ub-icon-button" aria-label={words.close} onClick={() => !busy && onClose()}>
              <span aria-hidden="true">✕</span>
            </button>
          </div>
          <button type="button" role="switch" className="share-switch" aria-checked={onlyWatch} aria-disabled={busy} aria-describedby={switchHint} onClick={() => void flip()}>
            <span>{words.onlyWatch}</span>
            <span className="share-switch-track" aria-hidden="true" />
          </button>
          <p id={switchHint} className="account-hint">
            {onlyWatch ? words.onlyWatchOn : words.onlyWatchOff}
          </p>
          {/* there before their text, so that a screen reader reads the text when it comes */}
          <div role="status">{switched && !switched.problem && <p className={switched.spoken ? 'ub-visually-hidden' : 'share-switched'}>{switched.text}</p>}</div>
          <div role="alert">{switched?.problem && <p className="sign-in-problem">{switched.text}</p>}</div>
          <hr className="share-rule" />
          <p id="share-about">{words.shareAbout}</p>
          {/* there before its text, so that a screen reader reads the text when it comes */}
          <div role="alert">{problem && <p className="sign-in-problem">{problem}</p>}</div>
          {unread && (
            <button type="button" className="ub-button" onClick={() => void read()}>
              {words.tryAgain}
            </button>
          )}
          <section aria-labelledby="share-links">
            <h3 id="share-links" ref={linksHead} tabIndex={-1}>
              {words.links}
            </h3>
            <NewLink messages={messages} busy={busy || links === null} onMake={(role, end) => void make(role, end)} />
            {made && <Once key={made.id} link={made} networkId={networkId} later={onlyWatch} messages={messages} copied={copied} onCopied={setCopied} />}
            {working.length > 0 && (
              <ul className="share-rows">
                {[...working].reverse().map((link) => (
                  <LinkRow key={link.id} link={link} messages={messages} onRevoke={() => setAsked({ revoke: link })} />
                ))}
              </ul>
            )}
            {working.some((l) => l.id !== made?.id) && <p className="account-hint">{words.lostLink}</p>}
          </section>
          <section aria-labelledby="share-people" aria-busy={links === null && !unread}>
            <h3 id="share-people" ref={peopleHead} tabIndex={-1}>
              {words.people}
            </h3>
            <ul className="share-rows">
              <li>
                <span className="share-person" title={me}>
                  {words.you(me)}
                </span>
                <span>{words.owner}</span>
              </li>
              {members.map((member) => (
                <PersonRow
                  key={member.id}
                  member={member}
                  providers={providers(member.providers)}
                  messages={messages}
                  busy={busy}
                  twin={alike(me, member.displayName) || members.some((m) => m.id !== member.id && alike(m.displayName, member.displayName))}
                  canComeBack={member.role === 'viewer' && lowered.has(member.id) && working.some((l) => l.role === 'editor')}
                  onRole={(role) => void setRole(member, role)}
                  onRemove={() => setAsked({ remove: member })}
                />
              ))}
            </ul>
          </section>
          <WindowNotices />
        </div>
      </div>
      {asked && (
        <Ask
          text={'revoke' in asked ? words.revokeAsk : words.removeAsk(asked.remove.displayName, working.length > 0)}
          yes={'revoke' in asked ? words.revoke : words.remove}
          no={words.cancel}
          busy={busy}
          onYes={() => void answer(asked)}
          onNo={() => setAsked(null)}
        />
      )}
    </>
  );
}

function NewLink({ messages, busy, onMake }: { messages: Messages; busy: boolean; onMake: (role: Role, end: Date | null) => void }) {
  const words = messages.account;
  const [role, setRole] = useState<Role>('viewer');
  const [ends, setEnds] = useState<LinkEnd>('never');
  const [day, setDay] = useState('');
  const picker = useRef<HTMLInputElement>(null);
  const end = linkEnd(ends, day);
  const make = () => {
    if (busy) {
      return;
    }
    if (end === undefined) {
      picker.current?.focus();
      picker.current?.reportValidity();
      return;
    }
    onMake(role, end);
  };
  return (
    <div className="share-make">
      <button type="button" className="ub-button share-new" aria-disabled={busy} onClick={make}>
        <Icon name="plus" />
        {words.newLink}
      </button>
      <select aria-label={words.linkAllows} value={role} onChange={(e) => setRole(e.target.value as Role)}>
        <option value="viewer">{words.roles.viewer}</option>
        <option value="editor">{words.roles.editor}</option>
      </select>
      <label>
        {words.ends}{' '}
        <select value={ends} onChange={(e) => setEnds(e.target.value === 'never' || e.target.value === 'pick' ? e.target.value : (Number(e.target.value) as LinkEnd))}>
          <option value="never">{words.never}</option>
          {LINK_DAYS.map((days) => (
            <option key={days} value={days}>
              {words.days(days)}
            </option>
          ))}
          <option value="pick">{words.pickDate}</option>
        </select>
      </label>
      {ends === 'pick' && <input ref={picker} type="date" required aria-label={words.ends} min={today()} max="9999-12-30" value={day} onChange={(e) => setDay(e.target.value)} />}
    </div>
  );
}

/** Today as a date field writes it, in the person's own time zone. */
function today(): string {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
}

interface OnceProps {
  link: NewShareLink;
  networkId: string;
  /** Nobody but the owner may edit now. */
  later: boolean;
  messages: Messages;
  /** What came of copying it. */
  copied: { text: string; problem?: boolean } | null;
  onCopied: (copied: { text: string; problem?: boolean } | null) => void;
}

/** The new link, which is only here: the server keeps a fingerprint of it, and no list has it. */
function Once({ link, networkId, later, messages, copied, onCopied }: OnceProps) {
  const words = messages.account;
  const field = useRef<HTMLInputElement>(null);
  const said = useId();
  const copy = async () => {
    onCopied(null); // so that the same answer is read again
    if (await copyText(field.current!.value)) {
      onCopied({ text: later && link.role === 'editor' ? words.linkCopiedForLater : words.linkCopied(link.role === 'editor') });
    } else {
      field.current!.select();
      onCopied({ text: words.copyRefused, problem: true });
    }
  };
  return (
    <div className="share-once">
      <p id={said}>{words.copyNow}</p>
      <div>
        <input ref={field} type="text" readOnly spellCheck={false} aria-labelledby={said} value={linkAddress(networkId, link.token)} onFocus={(e) => e.target.select()} />
        {/* it takes the focus, so a screen reader reads the text above with it */}
        <button type="button" className="ub-button primary" autoFocus aria-describedby={said} onClick={() => void copy()}>
          {words.copy}
        </button>
      </div>
      {/* there before their text, so that a screen reader reads the text when it comes */}
      <div role="status">{copied && !copied.problem && <p>{copied.text}</p>}</div>
      <div role="alert">{copied?.problem && <p className="sign-in-problem">{copied.text}</p>}</div>
    </div>
  );
}

function LinkRow({ link, messages, onRevoke }: { link: ShareLink; messages: Messages; onRevoke: () => void }) {
  const words = messages.account;
  const said = useId();
  return (
    <li>
      <span id={said}>
        {words.roles[link.role]} · {words.madeOn(new Date(link.createdAt))} · {link.expiresAt ? words.until(new Date(link.expiresAt)) : words.noEnd}
      </span>
      <button type="button" className="ub-button" aria-describedby={said} onClick={onRevoke}>
        {words.revoke}
      </button>
    </li>
  );
}

interface PersonRowProps {
  member: Member;
  /** The names of what they sign in with: a name anybody can choose. */
  providers: string;
  messages: Messages;
  busy: boolean;
  /** Somebody else here has the same name. */
  twin: boolean;
  canComeBack: boolean;
  onRole: (role: Role) => void;
  onRemove: () => void;
}

function PersonRow({ member, providers, messages, busy, twin, canComeBack, onRole, onRemove }: PersonRowProps) {
  const words = messages.account;
  const who = useId();
  return (
    <li>
      <span className="share-who" id={who}>
        <span className="share-person" title={member.displayName}>
          {member.displayName}
        </span>{' '}
        <span className="account-hint">
          {providers && `(${providers}) · `}
          {words.joinedOn(new Date(member.addedAt))}
        </span>
        {twin && <span className="account-hint share-line">{words.sameName}</span>}
      </span>
      <select aria-labelledby={who} aria-disabled={busy} value={member.role} onChange={(e) => onRole(e.target.value as Role)}>
        <option value="viewer">{words.roles.viewer}</option>
        <option value="editor">{words.roles.editor}</option>
      </select>
      <button type="button" className="ub-button" aria-describedby={who} onClick={onRemove}>
        {words.remove}
      </button>
      {/* there before its text, so that a screen reader reads the text when it comes */}
      <span role="status" className="share-line">
        {canComeBack && words.canEditAgain(member.displayName)}
      </span>
    </li>
  );
}
