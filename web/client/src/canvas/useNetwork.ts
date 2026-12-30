// The store's state as React sees it (issue #795): one snapshot that changes only when the store does.

import { useCallback, useRef, useSyncExternalStore } from 'react';

import type { Shared } from '../account/sharing';
import type { AccessEnd, NetworkStore, DroppedEdit, Full, NotMade, Rejection, StoreStatus, UndoCounts } from '../protocol/store';
import type { BeliefsMessage, NetworkDoc } from '../protocol/types';

export interface NetworkSnapshot {
  doc: NetworkDoc | null;
  beliefs: BeliefsMessage | null;
  /** True when the beliefs are older than the network shown. */
  stale: boolean;
  status: StoreStatus;
  /** True when the network was deleted while open (#1261). */
  deleted: boolean;
  rejection: Rejection | null;
  /** How many edits this tab can undo and redo. */
  history: UndoCounts;
  /** Whether this browser may rename the network (#2972). */
  canRename: boolean;
  /** Whether it is a guest's network (#1348). */
  guest: boolean;
  /** Whether it was made before accounts, and when it stops opening by its link (#1349). */
  legacy: boolean;
  linkEnds: string | null;
  /** Set if it is somebody else's private network (#1349). */
  shared: Shared | null;
  /** A deleted account gave it to the one signed in, which has not closed the note yet (#3825). */
  given: boolean;
  teacher: boolean;
  /** Whether this browser may look at it but not change it (#1349). */
  viewOnly: boolean;
  /** Whether the owner has switched editing off for everybody else (#3888). */
  onlyOwnerEdits: boolean;
  /** Whether this browser could edit it otherwise. */
  watching: boolean;
  /** Why this browser may not edit it any more (#3075). */
  ended: AccessEnd | null;
  /** Whose limit keeps this editor waiting for room (#3592). */
  full: Full | null;
  /** Whether edits wait in this page for the connection. */
  waiting: boolean;
  /** An edit has waited for so long that the status line says so (#3809). */
  late: boolean;
  /** Goes up when edits from an earlier visit were made (#3809). */
  keptMade: number;
  /** The network is open again, without the account whose sign-in ended (#3075). */
  signInEnded: boolean;
  /** Edits that could not be made (#3075). */
  dropped: DroppedEdit[];
  /** Changes that were too large to send (#3670). */
  notMade: NotMade | null;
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
      deleted: store.deleted,
      rejection: store.lastRejection,
      history: store.history,
      canRename: store.canRename,
      guest: store.guest,
      legacy: store.legacy,
      linkEnds: store.linkEnds,
      shared: store.shared,
      given: store.given,
      teacher: store.teacher,
      viewOnly: store.viewOnly,
      onlyOwnerEdits: store.onlyOwnerEdits,
      watching: store.watching,
      ended: store.ended,
      full: store.full,
      waiting: store.status !== 'ready' && store.pending.length > 0,
      late: store.late,
      keptMade: store.keptMade,
      signInEnded: store.signInEnded,
      dropped: store.dropped,
      notMade: store.notMade,
    };
    const old = cache.current;
    if (
      old &&
      old.doc === next.doc &&
      old.beliefs === next.beliefs &&
      old.stale === next.stale &&
      old.status === next.status &&
      old.deleted === next.deleted &&
      old.rejection === next.rejection &&
      old.history === next.history &&
      old.canRename === next.canRename &&
      old.guest === next.guest &&
      old.legacy === next.legacy &&
      old.linkEnds === next.linkEnds &&
      old.shared === next.shared &&
      old.given === next.given &&
      old.teacher === next.teacher &&
      old.viewOnly === next.viewOnly &&
      old.onlyOwnerEdits === next.onlyOwnerEdits &&
      old.watching === next.watching &&
      old.ended === next.ended &&
      old.full === next.full &&
      old.waiting === next.waiting &&
      old.late === next.late &&
      old.keptMade === next.keptMade &&
      old.signInEnded === next.signInEnded &&
      old.dropped === next.dropped &&
      old.notMade === next.notMade
    ) {
      return old;
    }
    cache.current = next;
    return next;
  }, [store]);
  return useSyncExternalStore(subscribe, snapshot);
}
