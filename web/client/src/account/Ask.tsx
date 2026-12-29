// A question before something is done that the person may not want: a small dialog with two buttons.
import { useId } from 'react';

import { useDialogKeys } from './useDialogKeys';
import { WindowNotices } from './WindowNotices';

export interface AskProps {
  text: string;
  yes: string;
  no: string;
  busy?: boolean;
  onYes: () => void;
  onNo: () => void;
}

/** It opens with the focus on `no`. */
export function Ask({ text, yes, no, busy = false, onYes, onNo }: AskProps) {
  const { frame, onKeyDown } = useDialogKeys('.ask-no', () => !busy && onNo());
  const said = useId();
  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && !busy && onNo()}>
      <div ref={frame} className="ub-dialog share-ask" role="alertdialog" aria-modal="true" aria-label={yes} aria-describedby={said} onKeyDown={onKeyDown}>
        <p id={said}>{text}</p>
        <WindowNotices />
        <div className="keep-actions">
          <button type="button" className="ub-button ask-no" aria-disabled={busy} onClick={() => !busy && onNo()}>
            {no}
          </button>
          <button type="button" className="ub-button primary" aria-disabled={busy} onClick={() => !busy && onYes()}>
            {yes}
          </button>
        </div>
      </div>
    </div>
  );
}
