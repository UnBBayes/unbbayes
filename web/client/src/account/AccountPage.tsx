// The account page, /account (docs/design/web-sign-in-ux.md §9): name, sign-in methods, sessions, downloading
// one's data and deleting the account.

import { useEffect, useState, type FormEvent } from 'react';

import type { Messages } from '../i18n';
import { SiteFooter } from '../privacy/SiteFooter';
import { TopBar } from '../shell/Shell';
import { download } from '../canvas/exportImage';
import { START_PAGE, fetchData, rename, signOutEverywhere, unlink, waysIn, AccountError, type Account } from './account';
import { useAccount } from './AccountProvider';
import { DeleteAccount } from './DeleteAccount';
import { ProviderForm, ProviderMark, useLeaving } from './ProviderForm';
import { TOKENS_PAGE } from './tokens';

const MAX_NAME = 40;

export interface AccountPageProps {
  messages: Messages;
  fetcher?: typeof fetch;
  /** Goes to another page of the editor; for tests. */
  leave?: (url: string) => void;
}

export function AccountPage({ messages, fetcher = fetch, leave = (url) => location.assign(url) }: AccountPageProps) {
  const { account, openSignIn, state, privacyNotice } = useAccount();
  const words = messages.account;
  return (
    <div className="account-page">
      <TopBar messages={messages} title={words.accountPage} homeHref={START_PAGE} />
      <main className="account">
        {privacyNotice && (
          <p className="account-privacy">
            <a href={privacyNotice} target="_blank" rel="noreferrer">
              {words.privacyNotice}
              <span className="ub-visually-hidden"> ({words.opensInNewTab})</span>
            </a>
          </p>
        )}
        {state === 'on' &&
          (account?.signedIn ? (
            <>
              <Name account={account} messages={messages} fetcher={fetcher} />
              <Methods account={account} messages={messages} fetcher={fetcher} />
              <Sessions messages={messages} fetcher={fetcher} leave={leave} />
              <YourData messages={messages} fetcher={fetcher} />
              <DeleteAccount account={account} messages={messages} fetcher={fetcher} leave={leave} />
            </>
          ) : (
            <section>
              <p>{words.signInToSee}</p>
              <button type="button" className="ub-button primary" onClick={() => openSignIn()}>
                {words.signIn}
              </button>
            </section>
          ))}
      </main>
      <SiteFooter messages={messages} fetcher={fetcher} />
    </div>
  );
}

interface SectionProps {
  account: Account;
  messages: Messages;
  fetcher: typeof fetch;
}

function Name({ account, messages, fetcher }: SectionProps) {
  const words = messages.account;
  const { refresh, notify, explain } = useAccount();
  const current = account.displayName ?? '';
  const [draft, setDraft] = useState(current);
  const [invalid, setInvalid] = useState(false);
  const [busy, setBusy] = useState(false);
  useEffect(() => setDraft(current), [current]);
  const name = draft.trim();
  const save = async (event: FormEvent) => {
    event.preventDefault();
    if (name === '' || Array.from(name).length > MAX_NAME) {
      setInvalid(true);
      return;
    }
    setBusy(true);
    try {
      await rename(fetcher, name);
      setInvalid(false);
      await refresh();
      notify({ text: words.saved });
    } catch (error) {
      if (error instanceof AccountError && error.code === 'invalid_name') {
        setInvalid(true);
      } else {
        explain(error);
      }
    } finally {
      setBusy(false);
    }
  };
  return (
    <section aria-labelledby="account-name">
      <h2 id="account-name">{words.nameTitle}</h2>
      <form className="account-row" onSubmit={(e) => void save(e)}>
        <input
          type="text"
          aria-label={words.nameLabel}
          aria-describedby="account-name-hint"
          aria-invalid={invalid}
          autoComplete="nickname"
          value={draft}
          onChange={(e) => {
            setDraft(e.target.value);
            setInvalid(false);
          }}
        />
        <button type="submit" className="ub-button primary" disabled={busy || name === current}>
          {words.save}
        </button>
      </form>
      <p id="account-name-hint" className={invalid ? 'account-invalid' : 'account-hint'} role={invalid ? 'alert' : undefined}>
        {invalid ? words.nameInvalid : words.nameHint}
      </p>
    </section>
  );
}

function Methods({ account, messages, fetcher }: SectionProps) {
  const words = messages.account;
  const { refresh, notify, explain } = useAccount();
  const [leaving, leave] = useLeaving();
  const [busy, setBusy] = useState(false);
  const identities = account.identities ?? [];
  const working = waysIn(account);
  const others = account.providers.filter((p) => !identities.some((i) => i.provider === p.id));
  const remove = async (provider: string, name: string) => {
    setBusy(true);
    try {
      await unlink(fetcher, provider);
      await refresh();
      notify({ text: words.unlinked(name) });
    } catch (error) {
      if (error instanceof AccountError && (error.code === 'last_sign_in_method' || error.code === 'not_linked')) {
        // another tab changed the list: show it as it is now, with the reason next to the last one
        await refresh();
      } else {
        explain(error);
      }
    } finally {
      setBusy(false);
    }
  };
  return (
    <section aria-labelledby="account-methods">
      <h2 id="account-methods">{words.methodsTitle}</h2>
      <p>{words.methodsLead}</p>
      <ul className="account-methods">
        {identities.map((identity) => {
          const id = identity.provider;
          const name = account.providers.find((p) => p.id === id)?.name ?? id;
          const last = !working.some((other) => other !== id);
          return (
            <li key={id} className="account-row">
              <ProviderMark id={id} />
              <div className="account-method">
                <strong>{name}</strong>
                <span className="account-hint">
                  {words.linkedOn(new Date(identity.linkedAt).toLocaleDateString(document.documentElement.lang || undefined, { dateStyle: 'medium' }))}
                </span>
                {!working.includes(id) && <span className="account-hint">{words.notHere}</span>}
                {last && (
                  <span className="account-hint" id={`account-last-${id}`}>
                    {words.lastMethod}
                  </span>
                )}
              </div>
              <button
                type="button"
                className="ub-button"
                aria-label={words.unlinkLabel(name)}
                aria-describedby={last ? `account-last-${id}` : undefined}
                disabled={last || busy}
                onClick={() => void remove(id, name)}
              >
                {words.unlink}
              </button>
            </li>
          );
        })}
      </ul>
      {others.map((p) => (
        <ProviderForm key={p.id} action="/account/link/" provider={p} className="ub-button" leaving={leaving} onLeave={leave}>
          {words.link(p.name)}
        </ProviderForm>
      ))}
    </section>
  );
}

function YourData({ messages, fetcher }: { messages: Messages; fetcher: typeof fetch }) {
  const words = messages.account;
  const { explain } = useAccount();
  const [busy, setBusy] = useState(false);
  const save = async () => {
    setBusy(true);
    try {
      download(await fetchData(fetcher), 'unbbayes-my-data.zip');
    } catch (error) {
      explain(error);
    } finally {
      setBusy(false);
    }
  };
  return (
    <section aria-labelledby="account-data">
      <h2 id="account-data">{words.yourData}</h2>
      <button type="button" className="ub-button" disabled={busy} onClick={() => void save()}>
        {words.downloadData}
      </button>
    </section>
  );
}

function Sessions({ messages, fetcher, leave }: { messages: Messages; fetcher: typeof fetch; leave: (url: string) => void }) {
  const words = messages.account;
  const { explain } = useAccount();
  const [busy, setBusy] = useState(false);
  const everywhere = async () => {
    setBusy(true);
    try {
      await signOutEverywhere(fetcher);
      leave(START_PAGE);
    } catch (error) {
      explain(error);
      setBusy(false);
    }
  };
  return (
    <section aria-labelledby="account-sessions">
      <h2 id="account-sessions">{words.sessionsTitle}</h2>
      <p>{words.sessionsLead}</p>
      <p>
        {words.sessionsCheck} {words.sessionsTokens.before}
        <a href={TOKENS_PAGE}>{words.sessionsTokens.link}</a>
        {words.sessionsTokens.after}
      </p>
      <button type="button" className="ub-button" disabled={busy} onClick={() => void everywhere()}>
        {words.signOutEverywhere}
      </button>
    </section>
  );
}
