// Where a message that can't wait shows while a window is open (issues #3888 and #4039, section 3 of its design): in the window,
// above its buttons. At the bottom of the page it would be behind the window, and a screen reader would not reach it.
import { useLayoutEffect, useRef } from 'react';

import { useAccount } from './AccountProvider';

/** Belongs into every modal window, also because no message lies over a window that has it. The region is there before its text, so that a screen reader reads the text when it comes. */
export function WindowNotices() {
  const { openWindow } = useAccount();
  const place = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => openWindow(place.current!), [openWindow]);
  return <div ref={place} role="status" className="window-notices" />;
}
