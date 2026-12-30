// "Open a copy?" (#1339, docs/design/web-gallery.md §3): a link that ends in ?copy=1 asks it, for a class, and so does
// "Open a copy…" of somebody who has a changed one. Closing it makes nothing.
import { useId } from 'react';

import { useAccount } from '../account/AccountProvider';
import { useDialogKeys } from '../account/useDialogKeys';
import { WindowNotices } from '../account/WindowNotices';
import type { Messages } from '../i18n';
import { useCopyChoice } from './copyChoice';
import type { ModelShown } from './model';

/** Shown only when the account's own windows are done with (design §3), or it would take their keyboard. */
export function ModelQuestion(props: Parameters<typeof Question>[0]) {
  return useAccount().mayAsk ? <Question {...props} /> : null;
}

function Question({ messages, name, model, onClose }: { messages: Messages; name: string; model: ModelShown; onClose: () => void }) {
  const words = messages.gallery;
  const { guest, sentence, buttons } = useCopyChoice(messages, model);
  const { openSignIn } = useAccount();
  // the way back from the sign-in ends on the question, also when it was not asked by the address
  const signIn = () => {
    history.replaceState(history.state, '', `${location.pathname}?copy=1`);
    openSignIn();
  };
  const { frame, onKeyDown } = useDialogKeys('.ask-no', onClose);
  const title = useId();
  const evidence = model.about.evidence;
  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div ref={frame} className="ub-dialog share-ask" role="dialog" aria-modal="true" aria-labelledby={title} onKeyDown={onKeyDown}>
        <header className="panel-head">
          <h2 id={title} className="panel-title">
            {words.askTitle(name)}
          </h2>
          <button type="button" className="ub-icon-button panel-close" aria-label={messages.close} onClick={onClose}>
            <span aria-hidden="true">✕</span>
          </button>
        </header>
        <p>{words.askWhy}</p>
        {evidence.length > 0 && <p>{words.askEvidence(evidence.join(', '))}</p>}
        {sentence ? <p>{sentence}</p> : guest && <p>{words.askGuest}</p>}
        {guest && (
          <p>
            <button type="button" className="ub-link" onClick={signIn}>
              {words.askSignIn}
            </button>
          </p>
        )}
        <WindowNotices />
        <div className="keep-actions">
          <button type="button" className="ub-button ask-no" onClick={onClose}>
            {words.onlyLook}
          </button>
          {buttons}
        </div>
      </div>
    </div>
  );
}
