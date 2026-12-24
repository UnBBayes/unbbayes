// What somebody who may only view a network sees in place of editing it (issue #1349, docs/design/web-sign-in-ux.md §8): the
// chip beside the network's name, and its text with "Open a copy", which also opens where they tried to change something.
import { useEffect, useLayoutEffect, useRef, useState, type KeyboardEvent, type MouseEvent } from 'react';

import type { Messages } from '../i18n';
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

/** The space between the text and what it stands beside, and at the window's edges. */
const GAP = 8;

interface Box {
  left: number;
  top: number;
  right: number;
  bottom: number;
}

/** Where the text goes: to the right of the box, else to its left, else (and always for the chip) under it; inside the window. */
export function placeBeside(box: Box, size: { width: number; height: number }, view: { width: number; height: number }, under: boolean) {
  const inside = (at: number, length: number, room: number) => Math.max(GAP, Math.min(at, room - length - GAP));
  const right = box.right + GAP;
  const left = box.left - GAP - size.width;
  if (!under && right + size.width + GAP <= view.width) {
    return { left: right, top: inside(box.top, size.height, view.height) };
  }
  if (!under && left >= GAP) {
    return { left, top: inside(box.top, size.height, view.height) };
  }
  return { left: inside(box.left, size.width, view.width), top: inside(box.bottom + GAP, size.height, view.height) };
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
  const frame = useRef<HTMLDivElement>(null);
  const [at, setAt] = useState({ left: 0, top: 0 });
  const close = useRef(onClose);
  close.current = onClose;

  useLayoutEffect(() => {
    const note = frame.current;
    if (note) {
      const box = (beside.closest('.belief-node') ?? beside).getBoundingClientRect();
      setAt(placeBeside(box, note.getBoundingClientRect(), { width: window.innerWidth, height: window.innerHeight }, beside.closest('.ub-topbar') !== null));
      note.querySelector('button')?.focus({ preventScroll: true });
    }
  }, [beside]);

  // it stands still, so it goes when the person turns to something else, moves the canvas or resizes the window
  useEffect(() => {
    const outside = (event: Event) => {
      if (!(event.target instanceof Node && frame.current?.contains(event.target))) {
        close.current();
      }
    };
    const events = ['pointerdown', 'wheel', 'focusin', 'resize'];
    events.forEach((type) => window.addEventListener(type, outside, true));
    return () => events.forEach((type) => window.removeEventListener(type, outside, true));
  }, []);

  const onKeyDown = (event: KeyboardEvent) => {
    if (event.key === 'Escape') {
      event.stopPropagation();
      onClose();
      beside.focus();
    }
  };

  return (
    <div ref={frame} className="view-only-note" role="dialog" aria-label={words.viewOnly} aria-describedby={VIEW_ONLY_WHY} style={at} onKeyDown={onKeyDown}>
      <p>{words.viewOnlyWhy}</p>
      <button type="button" className="ub-button primary" aria-disabled={copying} onClick={() => void openCopy().then((went) => went || onClose())}>
        {words.openCopy}
      </button>
    </div>
  );
}
