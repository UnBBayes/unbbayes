// What somebody who may only view a network sees in place of editing it (issue #1349, docs/design/web-sign-in-ux.md §8): the
// chip beside the network's name, and its text with "Open a copy", which also opens where they tried to change something.
import type { MouseEvent } from 'react';

import type { Messages } from '../i18n';
import { NoteBeside } from './NoteBeside';
import { useOpenCopy } from './useOpenCopy';

/** The id of the reason, for the `aria-describedby` of everything that can't be used. */
export const VIEW_ONLY_WHY = 'view-only-why';

/** Shows the reason beside an element. */
export type Explain = (beside: HTMLElement) => void;

/**
 * What makes a button one that only says why it does nothing. It is not `disabled`, so that the keyboard and a phone reach it.
 */
export function onlyExplains(explain: Explain) {
  return {
    'aria-disabled': true,
    'aria-describedby': VIEW_ONLY_WHY,
    onClick: (event: MouseEvent<HTMLElement>) => {
      event.stopPropagation();
      explain(event.currentTarget);
    },
  } as const;
}

export function ViewOnlyChip({ messages, explain }: { messages: Messages; explain: Explain }) {
  const words = messages.account;
  return (
    <>
      <button type="button" className="view-only-chip" aria-haspopup="dialog" aria-describedby={VIEW_ONLY_WHY} onClick={(event) => explain(event.currentTarget)}>
        {words.viewOnly}
      </button>
      <span id={VIEW_ONLY_WHY} hidden>
        {words.viewOnlyWhy}
      </span>
    </>
  );
}

export interface ViewOnlyNoteProps {
  messages: Messages;
  networkId: string;
  name: string | null;
  /** The chip, or what the person tried to use. */
  beside: HTMLElement;
  onClose: () => void;
  fetcher?: typeof fetch;
}

export function ViewOnlyNote({ messages, networkId, name, beside, onClose, fetcher = fetch }: ViewOnlyNoteProps) {
  const words = messages.account;
  const { copying, openCopy } = useOpenCopy(messages, networkId, name, fetcher);
  return (
    <NoteBeside
      label={words.viewOnly}
      text={words.viewOnlyWhy}
      beside={beside}
      button={{ label: words.openCopy, busy: copying, run: () => void openCopy().then((went) => went || onClose()) }}
      onClose={onClose}
    />
  );
}
