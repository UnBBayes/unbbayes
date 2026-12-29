// The API tokens page, /account/tokens (issue #1352, docs/design/web-sign-in-ux.md §10): make a token, see it once, revoke it.

import { useCallback, useEffect, useState, type FormEvent } from 'react';

import type { Messages } from '../i18n';
import { SiteFooter } from '../privacy/SiteFooter';
import { TopBar } from '../shell/Shell';
import { START_PAGE, AccountError } from './account';
import { useAccount } from './AccountProvider';
import { createToken, LIFETIMES, listTokens, revokeToken, type ApiToken, type Lifetime, type NewApiToken, type Scope } from './tokens';
import './tokens.css';

const MAX_NAME = 40;

interface PageProps {
  messages: Messages;
  fetcher?: typeof fetch;
}

export function TokensPage({ messages, fetcher = fetch }: PageProps) {
  const { account, openSignIn, state } = useAccount();
  const words = messages.tokens;
  return (
    <div className="account-page">
      <TopBar messages={messages} title={words.title} homeHref={START_PAGE} />
      <main className="account">
        {state === 'on' &&
          (account?.signedIn ? (
            <Tokens messages={messages} fetcher={fetcher} />
          ) : (
            <section>
              <p>{words.signInToSee}</p>
              <button type="button" className="ub-button primary" onClick={() => openSignIn()}>
                {messages.account.signIn}
              </button>
            </section>
          ))}
      </main>
      <SiteFooter messages={messages} fetcher={fetcher} />
    </div>
  );
}

function Tokens({ messages, fetcher }: { messages: Messages; fetcher: typeof fetch }) {
  const words = messages.tokens;
  const { notify, explain } = useAccount();
  const [tokens, setTokens] = useState<ApiToken[] | null>(null);
  const [failed, setFailed] = useState(false);
  const [made, setMade] = useState<NewApiToken | null>(null);
  const [busy, setBusy] = useState(false);
  const load = useCallback(async () => {
    try {
      setTokens(await listTokens(fetcher));
      setFailed(false);
    } catch {
      setFailed(true);
    }
  }, [fetcher]);
  useEffect(() => void load(), [load]);
  const revoke = async (token: ApiToken) => {
    setBusy(true);
    try {
      await revokeToken(fetcher, token.id);
      notify({ text: words.revoked(token.name) });
      if (made?.id === token.id) {
        setMade(null);
      }
    } catch (error) {
      if (!(error instanceof AccountError && error.code === 'unknown_token')) {
        explain(error);
      } // else another tab revoked it: the new list says so
    } finally {
      setBusy(false);
    }
    await load();
  };
  return (
    <>
      <section aria-labelledby="tokens-list">
        <h2 id="tokens-list">{words.title}</h2>
        <p>{words.lead}</p>
        {failed && (
          <p className="account-invalid" role="alert">
            {words.loadFailed}
          </p>
        )}
        {tokens?.length === 0 && <p>{words.empty}</p>}
        {tokens !== null && tokens.length > 0 && (
          <ul className="account-methods">
            {tokens.map((token) => (
              <Row key={token.id} token={token} messages={messages} busy={busy} onRevoke={() => void revoke(token)} />
            ))}
          </ul>
        )}
      </section>
      {made ? (
        <Once key={made.id} token={made} messages={messages} onDone={() => setMade(null)} />
      ) : (
        <NewToken
          messages={messages}
          fetcher={fetcher}
          onMade={(token) => {
            setMade(token);
            void load();
          }}
        />
      )}
    </>
  );
}

function Row({ token, messages, busy, onRevoke }: { token: ApiToken; messages: Messages; busy: boolean; onRevoke: () => void }) {
  const words = messages.tokens;
  const date = (at: string) => new Date(at).toLocaleDateString(document.documentElement.lang || undefined, { dateStyle: 'medium' });
  const expired = new Date(token.expiresAt).getTime() <= Date.now();
  return (
    <li className="account-row">
      <div className="account-method">
        <span className="token-name">
          <strong>{token.name}</strong>
          {token.scopes.map((scope) => (
            <span key={scope} className="token-scope">
              {scope}
            </span>
          ))}
        </span>
        <span className="account-hint">
          {words.created(date(token.createdAt))} · {token.lastUsedAt ? words.lastUsed(date(token.lastUsedAt)) : words.neverUsed}
        </span>
        <span className={expired ? 'account-invalid' : 'account-hint'}>
          {expired ? words.expiredOn(date(token.expiresAt)) : words.expiresOn(date(token.expiresAt))}
        </span>
      </div>
      <button type="button" className="ub-button" aria-label={words.revokeLabel(token.name)} disabled={busy} onClick={onRevoke}>
        {words.revoke}
      </button>
    </li>
  );
}

function NewToken({ messages, fetcher, onMade }: { messages: Messages; fetcher: typeof fetch; onMade: (token: NewApiToken) => void }) {
  const words = messages.tokens;
  const { explain } = useAccount();
  const [name, setName] = useState('');
  const [read, setRead] = useState(true);
  const [write, setWrite] = useState(false);
  const [days, setDays] = useState<Lifetime>(90);
  const [problem, setProblem] = useState<'name' | 'scopes' | 'many' | null>(null);
  const [busy, setBusy] = useState(false);
  const create = async (event: FormEvent) => {
    event.preventDefault();
    const clean = name.trim();
    if (clean === '' || Array.from(clean).length > MAX_NAME) {
      setProblem('name');
      return;
    }
    const scopes: Scope[] = write ? ['read', 'write'] : read ? ['read'] : [];
    if (scopes.length === 0) {
      setProblem('scopes');
      return;
    }
    setProblem(null);
    setBusy(true);
    try {
      onMade(await createToken(fetcher, clean, scopes, days));
    } catch (error) {
      setBusy(false);
      const code = error instanceof AccountError ? error.code : '';
      if (code === 'invalid_name') {
        setProblem('name');
      } else if (code === 'too_many_tokens') {
        setProblem('many');
      } else {
        explain(error);
      }
    }
  };
  return (
    <section aria-labelledby="tokens-new">
      <h2 id="tokens-new">{words.newTitle}</h2>
      <form className="token-form" onSubmit={(e) => void create(e)}>
        <label>
          {words.name}
          <input
            type="text"
            autoComplete="off"
            aria-describedby="token-name-hint"
            aria-invalid={problem === 'name'}
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
        </label>
        <p
          id="token-name-hint"
          className={problem === 'name' ? 'account-invalid' : 'account-hint'}
          role={problem === 'name' ? 'alert' : undefined}
        >
          {problem === 'name' ? words.nameInvalid : words.nameHint}
        </p>
        <fieldset>
          <legend>{words.allows}</legend>
          <label className="token-check">
            {/* write includes it */}
            <input type="checkbox" checked={read || write} disabled={write} onChange={(e) => setRead(e.target.checked)} />
            {words.read}
          </label>
          <label className="token-check">
            <input type="checkbox" checked={write} onChange={(e) => setWrite(e.target.checked)} />
            {words.write}
          </label>
          {problem === 'scopes' && (
            <p className="account-invalid" role="alert">
              {words.scopeMissing}
            </p>
          )}
        </fieldset>
        <label>
          {words.expires}
          <select value={days} onChange={(e) => setDays(Number(e.target.value) as Lifetime)}>
            {LIFETIMES.map((d) => (
              <option key={d} value={d}>
                {words.lifetime[d]}
              </option>
            ))}
          </select>
        </label>
        {problem === 'many' && (
          <p className="account-invalid" role="alert">
            {words.tooMany}
          </p>
        )}
        <button type="submit" className="ub-button primary" disabled={busy}>
          {words.create}
        </button>
      </form>
    </section>
  );
}

/** The token's text, which is only here: not in the list, the address or the browser's storage. */
function Once({ token, messages, onDone }: { token: NewApiToken; messages: Messages; onDone: () => void }) {
  const words = messages.tokens;
  const [copy, setCopy] = useState<'copied' | 'copyFailed' | null>(null);
  const toClipboard = async () => {
    try {
      await navigator.clipboard.writeText(token.token);
      setCopy('copied');
    } catch {
      setCopy('copyFailed');
    }
  };
  return (
    <section aria-labelledby="tokens-once">
      <h2 id="tokens-once">{words.copyNow}</h2>
      <div className="account-row token-once">
        <input
          type="text"
          readOnly
          autoFocus
          spellCheck={false}
          aria-label={words.tokenLabel(token.name)}
          // the field takes the focus, so a screen reader reads this with it
          aria-describedby="tokens-once"
          value={token.token}
          onFocus={(e) => e.target.select()}
        />
        <button type="button" className="ub-button primary" onClick={() => void toClipboard()}>
          {words.copy}
        </button>
      </div>
      <p role="status" className={copy === 'copyFailed' ? 'account-invalid' : 'account-hint'}>
        {copy && words[copy]}
      </p>
      <p>{words.howToUse}</p>
      <button type="button" className="ub-button" onClick={onDone}>
        {words.done}
      </button>
    </section>
  );
}
