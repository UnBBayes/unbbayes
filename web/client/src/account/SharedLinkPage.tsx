// The page of a share link (issue #1349, docs/design/web-sign-in-ux.md §8). It opens the network, or says why it can't.
import { useEffect, useState } from 'react';

import { editorUrl } from '../api';
import type { Messages } from '../i18n';
import { SiteFooter } from '../privacy/SiteFooter';
import { TopBar } from '../shell/Shell';
import { START_PAGE } from './account';
import { useAccount } from './AccountProvider';
import { linkProblem, linkToken, redeemLink, type LinkProblem } from './sharing';

export interface SharedLinkPageProps {
  messages: Messages;
  /** The network the address names. */
  networkId: string;
  fetcher?: typeof fetch;
  /** Goes to the editor in place of this page, so that the link's token does not stay in the browser's history. */
  enter?: (url: string) => void;
}

export function SharedLinkPage({ messages, networkId, fetcher = fetch, enter = (url) => location.replace(url) }: SharedLinkPageProps) {
  const { state } = useAccount();
  const [token, setToken] = useState(() => linkToken(location.hash));
  const [problem, setProblem] = useState<LinkProblem | null>(null);
  const [attempt, setAttempt] = useState(0);
  const words = messages.account;

  useEffect(() => {
    // another link to the same network, pasted into this tab, changes only what follows #: the page isn't loaded again
    const changed = () => setToken(linkToken(location.hash));
    addEventListener('hashchange', changed);
    return () => removeEventListener('hashchange', changed);
  }, []);

  useEffect(() => {
    if (state === 'unknown') {
      return; // the answer about the account brings the token that a signed-in request needs (csrf.ts)
    }
    let current = true;
    setProblem(null);
    if (token === null) {
      // only the network's address: the editor says whether this browser may open it
      enter(START_PAGE + editorUrl(networkId));
      return;
    }
    redeemLink(token, fetcher).then(
      // the server says which network it is: the one in the address may have been mistyped
      (id) => current && enter(START_PAGE + editorUrl(id)),
      (error: unknown) => current && setProblem(linkProblem(error, state === 'on')),
    );
    return () => {
      current = false;
    };
    // enter is a new function on every render
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state, token, attempt, networkId, fetcher]);

  return (
    <div className="account-page">
      <TopBar messages={messages} title="" homeHref={START_PAGE} />
      <main className="link-page">
        {/* the region is there before its text, so a screen reader reads the text when it comes */}
        <div role="alert">
          {problem === 'broken' ? (
            <>
              <h1>{words.linkBroken}</h1>
              <p>{words.linkBrokenWhy}</p>
              <a className="ub-button" href={START_PAGE}>
                {words.goToStart}
              </a>
            </>
          ) : (
            problem && (
              <>
                <p>{problem === 'full' ? words.linkFull : problem === 'failed' ? words.failed : problem === 'unreachable' ? words.unreachable : words.tooFast(problem.wait)}</p>
                <button type="button" className="ub-button" onClick={() => setAttempt(attempt + 1)}>
                  {words.tryAgain}
                </button>
              </>
            )
          )}
        </div>
      </main>
      <SiteFooter messages={messages} fetcher={fetcher} />
    </div>
  );
}
