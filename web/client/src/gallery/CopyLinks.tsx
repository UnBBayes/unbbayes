// Copy link (#1339, docs/design/web-gallery.md §4): two addresses of a model, one to look at it and one that asks
// everybody to open their own copy. Both name the version, so a course that began in March has the same model in June.
import { useId, useRef, useState } from 'react';

import { useAccount } from '../account/AccountProvider';
import { useDialogKeys } from '../account/useDialogKeys';
import { WindowNotices } from '../account/WindowNotices';
import type { Messages } from '../i18n';

/** @param model the model and its version, as in "asia@1" */
export function CopyLinks({ messages, model, version, onClose }: { messages: Messages; model: string; version: number; onClose: () => void }) {
  const words = messages.gallery;
  const { frame, onKeyDown } = useDialogKeys('.copy-link', onClose);
  const title = useId();
  const { state } = useAccount();
  const [said, setSaid] = useState('');
  const address = `${location.origin}/g/${model}`;
  return (
    <div className="ub-dialog-backdrop copy-links-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div ref={frame} className="ub-dialog copy-links" role="dialog" aria-modal="true" aria-labelledby={title} onKeyDown={onKeyDown}>
        <header className="panel-head">
          <h2 id={title} className="panel-title">
            {words.copyLinkTitle}
          </h2>
          <button type="button" className="ub-icon-button panel-close" aria-label={messages.close} onClick={onClose}>
            <span aria-hidden="true">✕</span>
          </button>
        </header>
        <Address words={words} label={words.linkToLook} address={address} say={setSaid} />
        <Address words={words} label={words.linkForClass} address={`${address}?copy=1`} say={setSaid} />
        <p className="copy-links-note">
          {words.linkStays(version)}{state === 'on' && ` ${words.linkGuest}`}
        </p>
        <p role="status">{said}</p>
        <WindowNotices />
      </div>
    </div>
  );
}

function Address({ words, label, address, say }: { words: Messages['gallery']; label: string; address: string; say: (text: string) => void }) {
  const field = useRef<HTMLInputElement>(null);
  const id = useId();
  const copy = async () => {
    say('');
    try {
      await navigator.clipboard.writeText(address);
      say(words.linkWasCopied);
    } catch {
      // the browser didn't allow it: the address is selected, to copy by hand
      field.current!.select();
      say(words.linkNotCopied);
    }
  };
  return (
    <div className="copy-links-row">
      <label htmlFor={id}>{label}</label>
      <input ref={field} id={id} type="text" readOnly value={address} onFocus={(e) => e.target.select()} />
      <button type="button" className="ub-button copy-link" aria-label={`${words.copyLinkButton}: ${label}`} onClick={() => void copy()}>
        {words.copyLinkButton}
      </button>
    </div>
  );
}
