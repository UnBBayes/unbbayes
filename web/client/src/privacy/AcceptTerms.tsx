// The sentence that says that people accept the terms of use (#3863), in the sign-in dialog and in the guests' banner.

import type { Messages } from '../i18n';

export interface AcceptTermsProps {
  messages: Messages;
  /** The address of this server's terms, as AccountProvider gives it. */
  terms: string;
  /** What is around the link: for signing in or, for guests, for using the site. */
  sentence: { before: string; after: string };
}

export function AcceptTerms({ messages, terms, sentence }: AcceptTermsProps) {
  return (
    <>
      {sentence.before}
      <a href={terms} target="_blank" rel="noreferrer">
        {messages.privacy.terms}
        <span className="ub-visually-hidden"> ({messages.account.opensInNewTab})</span>
      </a>
      {sentence.after}
    </>
  );
}
