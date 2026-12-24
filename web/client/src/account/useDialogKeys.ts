// The keyboard in the account's dialogs: Tab stays inside, Escape closes, and the focus goes back to where it was.
import { useLayoutEffect, useRef, type KeyboardEvent, type RefObject } from 'react';

/** @param first selects what gets the focus when the dialog opens; the first button if there is no such element */
export function useDialogKeys(first: string, onClose: () => void): { frame: RefObject<HTMLDivElement | null>; onKeyDown: (event: KeyboardEvent) => void } {
  const frame = useRef<HTMLDivElement>(null);
  // before the dialog is painted, so that no key pressed once it shows is missed
  useLayoutEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    (frame.current?.querySelector<HTMLElement>(first) ?? frame.current?.querySelector<HTMLElement>('button'))?.focus();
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
      const stops = [...(frame.current?.querySelectorAll<HTMLElement>('a[href], button:not(:disabled), input:not(:disabled)') ?? [])];
      const [start, end] = [stops[0], stops[stops.length - 1]];
      if (event.shiftKey ? document.activeElement === start : document.activeElement === end) {
        event.preventDefault();
        (event.shiftKey ? end : start)?.focus();
      }
    }
  };
  return { frame, onKeyDown };
}
