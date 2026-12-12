// The expected utilities of an influence diagram's decisions (#908), read again whenever the
// network or its evidence changes, so decision cards show them as the desktop's do after
// compiling. Nothing is read for a network without decisions.

import { useEffect, useState } from 'react';

import type { NetworkStore } from '../protocol/store';
import type { NetworkDoc } from '../protocol/types';
import { utilitiesOf, type DecisionUtilities } from './graph';

export interface ExpectedUtilities {
  /** By decision name; null until a read has answered for this network. */
  utilities: ReadonlyMap<string, DecisionUtilities> | null;
  /** Why the last read failed (an unfinished diagram, say); null if it didn't. */
  error: string | null;
}

const NONE: ExpectedUtilities = { utilities: null, error: null };

export function useExpectedUtilities(store: NetworkStore, doc: NetworkDoc | null, editable: boolean): ExpectedUtilities {
  const key = doc && editable && doc.nodes.some((n) => n.type === 'decision') ? `${doc.networkId}|${doc.version}|${JSON.stringify(doc.evidence)}` : null;
  const [answer, setAnswer] = useState<{ key: string; value: ExpectedUtilities } | null>(null);
  useEffect(() => {
    if (key === null) {
      return;
    }
    let live = true;
    void store.read('expected_utilities', {}).then((a) => {
      if (!live) {
        return;
      }
      const utilities = a.result?.ok ? utilitiesOf(a.result.data) : null;
      setAnswer({
        key,
        value: utilities ? { utilities, error: null } : { utilities: null, error: a.error?.message ?? a.result?.summary ?? a.type },
      });
    });
    return () => {
      live = false;
    };
  }, [key, store]);
  if (key === null || answer === null) {
    return NONE;
  }
  // until the new answer comes, keep showing the last numbers rather than blanking the cards
  return answer.value;
}
