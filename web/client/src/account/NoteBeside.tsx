// A sentence, with at most one button, beside what the person tried to use and may not (issue #1349,
// docs/design/web-sign-in-ux.md §8).
import { useEffect, useId, useLayoutEffect, useRef, useState, type KeyboardEvent } from 'react';

/** The space between the text and what it stands beside, and at the window's edges. */
const GAP = 8;

interface Box {
  left: number;
  top: number;
  right: number;
  bottom: number;
}

/** Where the text goes: to the right of the box, else to its left, else (and always for the top bar) under it; inside the window. */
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

export interface NoteBesideProps {
  /** Its name for a screen reader. */
  label: string;
  text: string;
  beside: HTMLElement;
  button?: { label: string; busy?: boolean; run: () => void };
  onClose: () => void;
}

export function NoteBeside({ label, text, beside, button, onClose }: NoteBesideProps) {
  const frame = useRef<HTMLDivElement>(null);
  const said = useId();
  const [at, setAt] = useState({ left: 0, top: 0 });
  const close = useRef(onClose);
  close.current = onClose;

  useLayoutEffect(() => {
    const note = frame.current;
    if (note) {
      const box = (beside.closest('.belief-node') ?? beside).getBoundingClientRect();
      // the cookie bar is drawn over the end of the window while it is open (#3558)
      const height = document.querySelector('.cookie-bar')?.getBoundingClientRect().top ?? window.innerHeight;
      setAt(placeBeside(box, note.getBoundingClientRect(), { width: window.innerWidth, height }, beside.closest('.ub-topbar') !== null));
      (note.querySelector('button') ?? note).focus({ preventScroll: true });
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
    <div ref={frame} className="note-beside" role="dialog" aria-label={label} aria-describedby={said} tabIndex={-1} style={at} onKeyDown={onKeyDown}>
      <p id={said}>{text}</p>
      {button && (
        <button type="button" className="ub-button primary" aria-disabled={button.busy ?? false} onClick={button.run}>
          {button.label}
        </button>
      )}
    </div>
  );
}
