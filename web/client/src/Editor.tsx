// The editor for one network (issue #795): a NetworkStore connected for as long as it is shown.

import { useEffect, useState } from 'react';

import { ownerToken } from './api';
import { Canvas } from './canvas/Canvas';
import type { Messages } from './i18n';
import { watchLeaving } from './protocol/leaving';
import { NetworkStore, type StoreOptions } from './protocol/store';

export interface EditorProps {
  networkId: string;
  author: string;
  messages: Messages;
  /** For tests: the store's socket and timing options. */
  storeOptions?: Partial<StoreOptions>;
}

export function Editor({ networkId, author, messages, storeOptions }: EditorProps) {
  const [store] = useState(() => new NetworkStore({ networkId, author, ownerToken: () => ownerToken(networkId), ...storeOptions }));

  useEffect(() => {
    store.connect();
    const stop = watchLeaving(store);
    return () => {
      stop();
      store.close();
    };
  }, [store]);

  return <Canvas store={store} messages={messages} />;
}

/** This tab's author name for the op log: kept for the tab's life, so a reload resends as the same author. */
export function tabAuthor(storage: Pick<Storage, 'getItem' | 'setItem'> = sessionStorage): string {
  const key = 'unbbayes.author';
  let author = storage.getItem(key);
  if (!author) {
    author = `web-${typeof crypto !== 'undefined' && 'randomUUID' in crypto ? crypto.randomUUID() : Date.now().toString(36)}`;
    storage.setItem(key, author);
  }
  return author;
}
