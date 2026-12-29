// The keyboard in the account's dialogs: Tab stays inside, Escape closes, and the focus goes back to where it was.
import { useLayoutEffect, useRef, type KeyboardEvent, type RefObject } from 'react';

/** @param first selects what gets the focus when the dialog opens; the first button if there is none that is enabled */
export function useDialogKeys(first: string, onClose: () => void): { frame: RefObject<HTMLDivElement | null>; onKeyDown: (event: KeyboardEvent) => void } {
  const frame = useRef<HTMLDivElement>(null);
  // before the dialog is painted, so that no key pressed once it shows is missed
  useLayoutEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    // a click on the dialog's text puts the focus on the dialog, not on the page behind, where Escape would not reach it (#3444)
    frame.current?.setAttribute('tabindex', '-1');
    // a disabled one can't take the focus, and without the focus in the dialog Escape would not reach it
    const enabled = (selector: string) => [...(frame.current?.querySelectorAll<HTMLElement>(selector) ?? [])].find((e) => !e.matches(':disabled'));
    (enabled(first) ?? enabled('button'))?.focus();
    return () => opener?.focus?.();
    // only when it opens
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const onKeyDown = (event: KeyboardEvent) => {
    // the editor's own shortcuts listen on the window
    event.stopPropagation();
    if (event.key === 'Escape') {
      onClose();
    } else if (event.key === 'Tab') {
      const stops = [...(frame.current?.querySelectorAll<HTMLElement>('a[href], button:not(:disabled), input:not(:disabled), select:not(:disabled)') ?? [])];
      const [start, end] = [stops[0], stops[stops.length - 1]];
      // the focus can also be on something Tab does not stop at, such as a heading, with no stop after (or before) it
      const now = document.activeElement;
      const beyond = event.shiftKey ? Node.DOCUMENT_POSITION_PRECEDING : Node.DOCUMENT_POSITION_FOLLOWING;
      if (now && !stops.some((stop) => stop !== now && now.compareDocumentPosition(stop) & beyond)) {
        event.preventDefault();
        (event.shiftKey ? end : start)?.focus();
      }
    }
  };
  return { frame, onKeyDown };
}
