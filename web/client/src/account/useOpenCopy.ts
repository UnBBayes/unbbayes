// "Open a copy" and "Save a copy" (issue #1349, docs/design/web-sign-in-ux.md §7 and §8): a network of the person's own, made
// from one that is somebody else's.
import { useRef, useState } from 'react';

import { ServiceError, copyNetwork, explainServiceError } from '../api';
import type { Messages } from '../i18n';
import { useAccount } from './AccountProvider';

/** `openCopy` makes the copy and goes to it. It answers false if there is none, after saying why. */
export function useOpenCopy(messages: Messages, networkId: string, name: string | null, fetcher: typeof fetch) {
  const { notify, refused, goWith } = useAccount();
  const [copying, setCopying] = useState(false);
  // a second click can come before the page shows the first
  const busy = useRef(false);

  const openCopy = async (): Promise<boolean> => {
    if (busy.current) {
      return true;
    }
    busy.current = true;
    setCopying(true);
    try {
      goWith(messages.account.copyMade, (await copyNetwork(networkId, name || messages.untitled, fetcher)).id);
      return true;
    } catch (error) {
      busy.current = false;
      setCopying(false);
      if (!refused(error)) {
        notify({ text: error instanceof ServiceError ? explainServiceError(error, messages) : messages.unreachable, problem: true });
      }
      return false;
    }
  };
  return { copying, openCopy };
}
