// After a gallery model opens, the editor's page says so with the model's credit (#1800). The page is a new one, so
// the model's id comes in its address, and is taken out of it at once (readOpened).
import { useEffect, useState } from 'react';

import { NOTICE_MS } from '../account/AccountProvider';
import type { Messages } from '../i18n';
import { credit, findModel, type GalleryModel } from './gallery';

/** The model that was just opened, and the address without it, so a reload or a shared link does not repeat it. */
export function readOpened(url: string): { opened: GalleryModel | null; url: string } {
  const at = new URL(url);
  if (!at.searchParams.has('opened')) {
    return { opened: null, url };
  }
  const opened = findModel(at.searchParams.get('opened'));
  at.searchParams.delete('opened');
  return { opened, url: at.toString() };
}

export function OpenedToast({ messages, model }: { messages: Messages; model: GalleryModel }) {
  const words = messages.gallery;
  const [text, setText] = useState('');
  // the text comes after its region, so a screen reader reads it
  useEffect(() => setText(words.opened(model.title, credit(model, words.and))), [model, words]);
  const [shown, setShown] = useState(true);
  useEffect(() => {
    const timer = setTimeout(() => setShown(false), NOTICE_MS);
    return () => clearTimeout(timer);
  }, []);
  return (
    <div className="ub-toasts">
      <div role="status">
        {shown && text && (
          <div className="ub-toast">
            <span>{text}</span>
            <button type="button" className="ub-icon-button" aria-label={words.close} onClick={() => setShown(false)}>
              <span aria-hidden="true">✕</span>
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
