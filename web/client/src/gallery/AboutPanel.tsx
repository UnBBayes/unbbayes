// "About this model" beside a gallery model (#1339, docs/design/web-gallery.md §1): whose it is, where it comes from
// and under what licence. It never says who published it, or who has a copy.
import { useRef } from 'react';

import { useAccount } from '../account/AccountProvider';
import type { Messages } from '../i18n';
import { findModel } from './gallery';
import type { ModelAbout } from './model';

/** Only a web address becomes a link: the text comes from a server. */
const isWeb = (address: string) => /^https?:\/\//i.test(address);

export function AboutPanel({ messages, about, onClose }: { messages: Messages; about: ModelAbout; onClose: () => void }) {
  const words = messages.gallery;
  const { notify } = useAccount();
  const cited = useRef<HTMLParagraphElement>(null);
  // this page's own catalogue has these two in Portuguese too; it describes version 1, so a later one shows the server's
  const known = about.version === 1 ? findModel(about.id) : undefined;
  const licence = known ? words.licenceText[known.licence] : about.licence;
  const changes = known?.differs?.[words.and === 'e' ? 'pt' : 'en'] ?? about.changes;
  const copyCitation = async () => {
    try {
      await navigator.clipboard.writeText(about.citation!);
      notify({ text: words.citationCopied });
    } catch {
      // no clipboard here: the text is selected, to copy by hand
      window.getSelection()?.selectAllChildren(cited.current!);
    }
  };
  const link = (address: string, label: string) => (
    <a href={address} target="_blank" rel="noreferrer">
      {label}
    </a>
  );
  return (
    <aside className="node-panel about-panel" aria-label={words.aboutTitle}>
      <header className="panel-head">
        <span className="panel-title">{words.aboutTitle}</span>
        <button type="button" className="ub-icon-button panel-close" aria-label={messages.close} onClick={onClose}>
          <span aria-hidden="true">✕</span>
        </button>
      </header>
      <dl className="about-rows">
        <dt>{words.version}</dt>
        <dd>{about.version}</dd>
        {about.authors && (
          <>
            <dt>{words.modelBy}</dt>
            <dd>
              {about.authors}
              {about.year && ` (${about.year})`}
              {about.doi && (
                <>
                  <br />
                  {link(`https://doi.org/${about.doi}`, `doi:${about.doi}`)}
                </>
              )}
            </dd>
          </>
        )}
        {about.source && (
          <>
            <dt>{words.source}</dt>
            <dd>{isWeb(about.source) ? link(about.source, about.source) : about.source}</dd>
          </>
        )}
        {licence && (
          <>
            <dt>{words.licence}</dt>
            <dd>{licence}</dd>
          </>
        )}
        {changes && (
          <>
            <dt>{words.changes}</dt>
            <dd>{changes}</dd>
          </>
        )}
        <dt>{words.startingEvidence}</dt>
        <dd>{about.evidence.length ? about.evidence.join(', ') : words.noEvidence}</dd>
        {about.citation && (
          <>
            <dt>{words.citation}</dt>
            <dd>
              <p ref={cited}>{about.citation}</p>
              <button type="button" className="ub-button" onClick={() => void copyCitation()}>
                {words.copyCitation}
              </button>
            </dd>
          </>
        )}
      </dl>
      <p className="ub-hint">{words.cite}</p>
    </aside>
  );
}
