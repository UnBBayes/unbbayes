// The store's state as React sees it (issue #795): one snapshot that changes only when the store does.

import { useCallback, useRef, useSyncExternalStore } from 'react';

import type { NetworkStore, Rejection, StoreStatus } from '../protocol/store';
import type { BeliefsMessage, NetworkDoc } from '../protocol/types';

export interface NetworkSnapshot {
  doc: NetworkDoc | null;
  beliefs: BeliefsMessage | null;
  /** True when the beliefs are older than the network shown. */
  stale: boolean;
  status: StoreStatus;
  rejection: Rejection | null;
}

export function useNetwork(store: NetworkStore): NetworkSnapshot {
  const cache = useRef<NetworkSnapshot | null>(null);
  const subscribe = useCallback((listener: () => void) => store.subscribe(listener), [store]);
  const snapshot = useCallback((): NetworkSnapshot => {
    const next: NetworkSnapshot = {
      doc: store.view(),
      beliefs: store.beliefs,
      stale: store.beliefsStale(),
      status: store.status,
      rejection: store.lastRejection,
    };
    const old = cache.current;
    if (
      old &&
      old.doc === next.doc &&
      old.beliefs === next.beliefs &&
      old.stale === next.stale &&
      old.status === next.status &&
      old.rejection === next.rejection
    ) {
      return old;
    }
    cache.current = next;
    return next;
  }, [store]);
  return useSyncExternalStore(subscribe, snapshot);
}
