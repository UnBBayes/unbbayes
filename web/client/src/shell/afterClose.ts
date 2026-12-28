import { useRef } from 'react';

/**
 * For a menu item that opens a dialog. A closing menu gives the focus back to its button, which would take it from a
 * dialog that is already open. So the dialog opens after that, and then finds the button to give the focus back to.
 */
export function useAfterClose() {
  const button = useRef<HTMLButtonElement>(null);
  const next = useRef<(() => void) | null>(null);
  return {
    button,
    later: (run: () => void) => () => {
      next.current = run;
    },
    onCloseAutoFocus: (event: Event) => {
      const run = next.current;
      next.current = null;
      if (run) {
        event.preventDefault();
        button.current?.focus();
        run();
      }
    },
  };
}
