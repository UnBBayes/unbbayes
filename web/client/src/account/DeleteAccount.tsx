// The last section of the account page: deleting the account for good (issue #3824, docs/design/web-sign-in-ux.md §9).

import { useEffect, useId, useRef, useState, type FormEvent } from 'react';

import { fetchInfo } from '../api';
import { forgetOtherAccounts } from '../home/recent';
import type { Messages } from '../i18n';
import { accountWasDeleted } from '../protocol/unsent';
import { AccountError, START_PAGE, deleteAccount, fetchData, fetchDeletion, type Account, type Choices, type Deletion, type SharedNetwork } from './account';
import { download } from '../canvas/exportImage';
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

/** What is chosen for a network: the id of who gets it, or this to delete it for everybody (#3825). */
const DELETE = 'delete';
type Chosen = Record<string, string>;
type Refusals = Record<string, 'recipient_full' | 'choice_missing' | 'not_an_editor'>;

/** The choices are kept in this tab while the person signs in again. */
const chosenKey = (account: string | undefined) => `unbbayes.deletion-choices.${account ?? ''}`;

/** Only the choices that still fit what would be deleted now. */
function fitting(chosen: Chosen, networks: SharedNetwork[]): Chosen {
  return Object.fromEntries(
    networks.flatMap((n) => {
      const choice = chosen[n.id];
      return n.editors.length > 0 && (choice === DELETE || n.editors.some((e) => e.id === choice)) ? [[n.id, choice]] : [];
    }),
  );
}

function kept(account: string | undefined): Chosen {
  try {
    return (JSON.parse(sessionStorage.getItem(chosenKey(account)) ?? '{}') ?? {}) as Chosen;
  } catch {
    return {};
  }
}

function keep(account: string | undefined, chosen: Chosen | null): void {
  try {
    if (chosen) {
      sessionStorage.setItem(chosenKey(account), JSON.stringify(chosen));
    } else {
      sessionStorage.removeItem(chosenKey(account));
    }
  } catch {
    // storage off: the choices are made again after signing in
  }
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

  /** The sign-in is too old for this: ask to sign in again. */
  const signInAgain = (error: unknown): boolean => {
    if (error instanceof AccountError && error.code === 'recent_sign_in_required') {
      setAsking(null);
      openSignIn({ kind: 'again', deleting: true });
      return true;
    }
    return false;
  };

  const ask = async () => {
    setBusy(true);
    try {
      const [what, info] = await Promise.all([fetchDeletion(fetcher), fetchInfo(fetcher)]);
      setAsking({ what, days: info.deleteRetentionDays ?? DEFAULT_DAYS });
    } catch (error) {
      if (!signInAgain(error)) {
        explain(error);
      }
    } finally {
      setBusy(false);
    }
  };

  /** Deletes it and leaves the page. If that failed and may work later, why. */
  const remove = async (choices: Choices): Promise<AccountError | 'failed' | null> => {
    try {
      await deleteAccount(fetcher, choices);
    } catch (error) {
      if (signInAgain(error)) {
        return null;
      }
      if (error instanceof AccountError && error.status === 401) {
        setAsking(null);
        explain(error);
        return null;
      }
      return error instanceof AccountError ? error : 'failed';
    }
    if (account.id !== undefined) {
      accountWasDeleted(account.id); // the server has said so
    }
    keep(account.id, null);
    forgetOtherAccounts(null);
    leaveNotice({ text: words.accountDeleted, accountDeleted: true, gave: Object.keys(choices.handOver).length });
    leave(START_PAGE);
    return null;
  };

  /** What would be deleted now, after the server refused what was chosen; null if that can't be read. */
  const again = async (): Promise<Deletion | null> => {
    try {
      const what = await fetchDeletion(fetcher);
      setAsking((now) => now && { ...now, what });
      return what;
    } catch (error) {
      if (!signInAgain(error)) {
        explain(error);
      }
      return null;
    }
  };

  const close = () => {
    keep(account.id, null);
    setAsking(null);
  };

  return (
    <section aria-labelledby="account-delete">
      <h2 id="account-delete">{words.deleteAccount}</h2>
      <button type="button" className="ub-button danger" aria-disabled={busy} onClick={() => !busy && void ask()}>
        {words.deleteAccountOpen}
      </button>
      {asking && <DeleteDialog account={account} {...asking} messages={messages} fetcher={fetcher} onDelete={remove} onReload={again} onClose={close} />}
    </section>
  );
}

interface DeleteDialogProps {
  account: Account;
  what: Deletion;
  days: number;
  messages: Messages;
  fetcher: typeof fetch;
  onDelete: (choices: Choices) => Promise<AccountError | 'failed' | null>;
  onReload: () => Promise<Deletion | null>;
  onClose: () => void;
}

function DeleteDialog({ account, what, days, messages, fetcher, onDelete, onReload, onClose }: DeleteDialogProps) {
  const words = messages.account;
  const { explain } = useAccount();
  const name = account.displayName ?? '';
  const { networks, deletedBefore } = what;
  const all = what.handOver ?? [];
  const asked = all.filter((n) => n.editors.length > 0);
  const only = all.filter((n) => n.editors.length === 0);
  const [typed, setTyped] = useState('');
  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [chosen, setChosen] = useState<Chosen>(() => fitting(kept(account.id), all));
  const [refused, setRefused] = useState<Refusals>({});
  const [fullName, setFullName] = useState('');
  /** Goes up after a refusal, to move the focus to the first list it concerns. */
  const [refusals, setRefusals] = useState(0);
  /** A network that had somebody who could edit it has nobody now: the sentence about it is read out. */
  const [moved, setMoved] = useState(false);
  const lists = useRef(new Map<string, HTMLSelectElement>());
  const field = useRef<HTMLInputElement>(null);
  const close = () => !busy && onClose();
  const { frame, onKeyDown } = useDialogKeys('select, input', close);
  const id = useId();

  const pending = asked.filter((n) => !chosen[n.id]);
  const given = asked.filter((n) => chosen[n.id] && chosen[n.id] !== DELETE).length;
  const deleted = networks - given - pending.length;
  const off = busy || saving || pending.length > 0 || !sameName(typed, name);

  useEffect(() => {
    if (refusals > 0) {
      const first = asked.find((n) => refused[n.id]) ?? asked.find((n) => !chosen[n.id]);
      (first ? lists.current.get(first.id) : field.current)?.focus();
    }
    // only after a refusal
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [refusals]);

  const choose = (changes: Chosen, clear: string[]) => {
    const next = { ...chosen, ...changes };
    clear.forEach((n) => delete next[n]);
    setChosen(next);
    keep(account.id, next);
    setRefused((now) => Object.fromEntries(Object.entries(now).filter(([n]) => !(n in changes))) as Refusals);
  };

  /** Loads the people again and says beside each network why nothing happened. */
  const reload = async (error: AccountError) => {
    const now = await onReload();
    if (!now) {
      return;
    }
    const networksNow = now.handOver ?? [];
    const next = fitting(chosen, networksNow);
    const why: Refusals = {};
    for (const n of networksNow) {
      if (n.editors.length === 0) {
        continue;
      }
      if (chosen[n.id] && !next[n.id]) {
        why[n.id] = 'not_an_editor';
      } else if (!next[n.id] && !asked.some((before) => before.id === n.id)) {
        why[n.id] = 'choice_missing';
      }
    }
    if (error.network !== undefined && networksNow.some((n) => n.id === error.network && n.editors.length > 0)) {
      why[error.network] = error.code as Refusals[string];
      if (error.code === 'recipient_full') {
        // the choice goes like any other, or the dialog would still count it; only the sentence keeps the name
        const person = networksNow.find((n) => n.id === error.network)?.editors.find((e) => e.id === chosen[error.network as string]);
        setFullName(person?.name ?? '');
      }
      delete next[error.network];
    }
    setMoved(asked.some((before) => networksNow.some((n) => n.id === before.id && n.editors.length === 0)));
    setChosen(next);
    keep(account.id, next);
    setRefused(why);
    setRefusals((n) => n + 1);
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (off) {
      return;
    }
    setBusy(true);
    setFailed(false);
    const handOver: Record<string, string> = {};
    const toDelete: string[] = [];
    for (const n of asked) {
      if (chosen[n.id] === DELETE) {
        toDelete.push(n.id);
      } else {
        handOver[n.id] = chosen[n.id];
      }
    }
    const problem = await onDelete({ handOver, delete: toDelete });
    if (problem === null) {
      return;
    }
    if (problem !== 'failed' && ['recipient_full', 'choice_missing', 'not_an_editor'].includes(problem.code)) {
      await reload(problem);
    } else {
      setFailed(true);
    }
    setBusy(false);
  };

  const save = async () => {
    setSaving(true);
    try {
      download(await fetchData(fetcher), 'unbbayes-my-data.zip');
    } catch (error) {
      explain(error);
    } finally {
      setSaving(false);
    }
  };

  const language = document.documentElement.lang || undefined;
  const titled = (n: SharedNetwork) => n.name || messages.untitled;
  /** The entries of one list; two that would read the same also say since when each takes part. */
  const entries = (n: SharedNetwork) => {
    const labels = n.editors.map((e) => words.giveTo(e.name, new Intl.ListFormat(language).format(e.providers.map((p) => account.providers.find((known) => known.id === p)?.name ?? p))));
    return n.editors.map((e, i) => ({
      id: e.id,
      label: labels.indexOf(labels[i]) === labels.lastIndexOf(labels[i]) ? labels[i] : words.sinceWhen(labels[i], new Date(e.joined).toLocaleDateString(language)),
    }));
  };
  const why = (n: SharedNetwork) => {
    const code = refused[n.id];
    if (code === 'recipient_full') {
      return words.roomless(fullName);
    }
    return code === 'choice_missing' ? words.choiceMissing : words.notAnEditor;
  };
  const warning = given === 0 ? words.deletesNow : deleted > 0 || pending.length > 0 ? words.stopSome : words.stopTokens;
  const until = networks > 0 ? days : null;

  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && close()}>
      <div ref={frame} className="ub-dialog delete-account" role="dialog" aria-modal="true" aria-labelledby={`${id}-title`} aria-describedby={`${id}-lead`} onKeyDown={onKeyDown}>
        <h2 id={`${id}-title`}>{words.deleteAccount}</h2>
        {all.length > 0 && (
          <fieldset className="delete-shared">
            <legend>{words.sharedTitle}</legend>
            {asked.length > 0 && <p>{words.sharedLead}</p>}
            <ul>
              {asked.map((n, i) => (
                <li key={n.id}>
                  <label htmlFor={`${id}-${i}`}>{titled(n)}</label>
                  <select
                    id={`${id}-${i}`}
                    ref={(element) => {
                      if (element) {
                        lists.current.set(n.id, element);
                      }
                    }}
                    value={chosen[n.id] ?? ''}
                    disabled={busy}
                    aria-describedby={refused[n.id] ? `${id}-${i}-why` : undefined}
                    onChange={(e) => (e.target.value ? choose({ [n.id]: e.target.value }, []) : choose({}, [n.id]))}
                  >
                    <option value="">{words.choose}</option>
                    {entries(n).map((entry) => (
                      <option key={entry.id} value={entry.id}>
                        {entry.label}
                      </option>
                    ))}
                    <option value={DELETE}>{words.deleteForAll}</option>
                  </select>
                  {refused[n.id] && (
                    <p id={`${id}-${i}-why`} className="account-invalid" role="alert">
                      {why(n)}
                    </p>
                  )}
                </li>
              ))}
              {only.map((n) => (
                <li key={n.id}>
                  <span>{titled(n)}</span> <span className="account-hint">{words.deletedForAll}</span>
                </li>
              ))}
            </ul>
            {pending.length > 5 && (
              <button type="button" className="ub-button" onClick={() => choose(Object.fromEntries(pending.map((n) => [n.id, DELETE])), [])}>
                {words.deleteOthers(pending.length)}
              </button>
            )}
            {only.length > 0 && (
              <p role={moved ? 'alert' : undefined}>
                {words.nobodyCanEdit(only.length === 1 ? titled(only[0]) : only.length)} <a href={`${START_PAGE}#home-networks`}>{words.goToMyNetworks}</a>
              </p>
            )}
          </fieldset>
        )}
        <div id={`${id}-lead`}>
          <div role="status">
            {pending.length > 0 && <p>{words.stillToChoose(pending.length)}</p>}
            <p>
              <strong>{words.deletes(deleted)}</strong>
              {given > 0 && ` ${words.goesTo(given)}`} {warning}
            </p>
          </div>
          {deletedBefore && <p>{words.deletedBefore}</p>}
          {networks > 0 && (
            <p>
              {words.keepCopy}{' '}
              <button type="button" className="ub-button" disabled={saving || busy} onClick={() => void save()}>
                {words.downloadData}
              </button>
            </p>
          )}
        </div>
        <form onSubmit={(e) => void submit(e)}>
          <label htmlFor={`${id}-name`}>{words.confirmName(name)}</label>
          <input ref={field} id={`${id}-name`} type="text" autoComplete="off" spellCheck={false} aria-describedby={`${id}-when`} readOnly={busy} value={typed} onChange={(e) => setTyped(e.target.value)} />
          <p id={`${id}-when`} className="account-hint">
            {asked.length > 0 ? words.deletedWhenShared(until === 0 || (given === networks && pending.length === 0) ? null : until) : words.deletedWhen(until)}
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
