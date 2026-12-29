// After a gallery model opens, the editor's page says so with the model's credit (#1800). The page is a new one, so
// the model's id comes in its address, and is taken out of it at once (readOpened).
import { useEffect } from 'react';

import { useAccount } from '../account/AccountProvider';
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

/** Says so with the page's other messages, so that it waits for an open window like them (#4039). */
export function OpenedToast({ messages, model }: { messages: Messages; model: GalleryModel }) {
  const words = messages.gallery;
  const { notify } = useAccount();
  useEffect(() => notify({ text: words.opened(model.title, credit(model, words.and)) }), [notify, model, words]);
  return null;
}
