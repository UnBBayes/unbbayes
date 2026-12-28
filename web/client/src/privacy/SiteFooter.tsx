// The footer of every page except the editor, whose Help menu has the same links (issue #3558,
// docs/design/web-sign-in-ux.md §11).

import type { Messages } from '../i18n';
import { ServiceVersions } from '../shell/Versions';
import { usePrivacy } from './PrivacyProvider';

export const SOURCE_URL = 'https://github.com/UnBBayes/unbbayes';
export const LICENCE_URL = `${SOURCE_URL}/blob/main/LICENSE.txt`;

/** Nothing on a server without a privacy notice, which then looks as it did before the footer. */
export function SiteFooter({ messages, fetcher }: { messages: Messages; fetcher?: typeof fetch }) {
  const { notice, terms, showCookies } = usePrivacy();
  if (!notice) {
    return null;
  }
  const words = messages.privacy;
  const link = (href: string, text: string) => (
    <li>
      <a href={href} target="_blank" rel="noreferrer">
        {text}
        <span className="ub-visually-hidden"> ({messages.account.opensInNewTab})</span>
      </a>
    </li>
  );
  return (
    <footer className="site-footer" aria-label={words.footerLabel}>
      <ul>
        {link(notice, words.privacy)}
        <li>
          <button type="button" className="site-footer-cookies" onClick={showCookies}>
            {words.cookies}
          </button>
        </li>
        {terms && link(terms, words.terms)}
        {link(LICENCE_URL, words.licence)}
        {link(SOURCE_URL, words.source)}
        {link(messages.userGuideUrl, messages.userGuide)}
      </ul>
      <ServiceVersions messages={messages} fetcher={fetcher} />
    </footer>
  );
}
