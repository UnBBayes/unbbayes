// What somebody who may only view a network sees in place of editing it (issue #1349, docs/design/web-sign-in-ux.md §8): the
// chip beside the network's name, and its text with "Open a copy", which also opens where they tried to change something.
import type { MouseEvent } from 'react';

import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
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

/** Why somebody can't change the network: they may only view it, or the owner has switched editing off for now (#3888). */
export const whyViewOnly = (messages: Messages, watching: boolean) => (watching ? messages.account.watchOnlyWhy : messages.account.viewOnlyWhy);

export function ViewOnlyChip({ messages, watching = false, explain }: { messages: Messages; watching?: boolean; explain: Explain }) {
  const words = messages.account;
  return (
    <>
      <button type="button" className="view-only-chip" aria-haspopup="dialog" aria-describedby={VIEW_ONLY_WHY} onClick={(event) => explain(event.currentTarget)}>
        {words.viewOnly}
      </button>
      <span id={VIEW_ONLY_WHY} hidden>
        {whyViewOnly(messages, watching)}
      </span>
    </>
  );
}

/**
 * The owner's chip while nobody else may edit (#3888): in a small window only the eye. Its tooltip is on the eye, which a screen
 * reader skips: on the button it would be a description, and the same words would be read twice.
 */
export function OnlyWatchChip({ messages, onOpen }: { messages: Messages; onOpen: (chip: HTMLElement) => void }) {
  return (
    <button type="button" className="view-only-chip only-watch-chip" aria-haspopup="dialog" onClick={(event) => onOpen(event.currentTarget)}>
      <span className="only-watch-eye" title={messages.account.onlyWatchChip} aria-hidden="true">
        <Icon name="bn-watch" size={14} />
      </span>
      <span className="only-watch-words">{messages.account.onlyWatchChip}</span>
    </button>
  );
}

/** Its text, with the button that lets people edit again. */
export function OnlyWatchNote({ messages, beside, onSwitchOff, onClose }: { messages: Messages; beside: HTMLElement; onSwitchOff: () => void; onClose: () => void }) {
  const words = messages.account;
  return (
    <NoteBeside
      label={words.onlyWatchChip}
      text={words.onlyWatchWhy}
      beside={beside}
      button={{
        label: words.switchOff,
        run: () => {
          onSwitchOff();
          onClose();
        },
      }}
      onClose={onClose}
    />
  );
}

export interface ViewOnlyNoteProps {
  messages: Messages;
  networkId: string;
  name: string | null;
  /** They could edit if the owner had not switched it off. */
  watching?: boolean;
  /** A homework's teacher (#3892): the server makes them no copy. */
  teacher?: boolean;
  /** The chip, or what the person tried to use. */
  beside: HTMLElement;
  onClose: () => void;
  fetcher?: typeof fetch;
}

export function ViewOnlyNote({ messages, networkId, name, watching = false, teacher = false, beside, onClose, fetcher = fetch }: ViewOnlyNoteProps) {
  const words = messages.account;
  const { copying, openCopy } = useOpenCopy(messages, networkId, name, fetcher);
  return (
    <NoteBeside
      label={words.viewOnly}
      text={whyViewOnly(messages, watching)}
      beside={beside}
      button={teacher ? undefined : { label: words.openCopy, busy: copying, run: () => void openCopy().then((went) => went || onClose()) }}
      onClose={onClose}
    />
  );
}
