// Tooltips for the editor's icon buttons (#1264): one shared component on Radix Tooltip, so every
// button shows what it does on hover (after a short delay) and on keyboard focus, and hides on Esc.

import * as Tooltip from '@radix-ui/react-tooltip';
import { cloneElement, createContext, isValidElement, useContext, type ReactElement, type ReactNode } from 'react';

import { keys as shortcutText } from '../palette/commands';

/** Hover time before a tooltip opens; keyboard focus opens it at once. */
export const TIP_DELAY_MS = 500;

/** True inside {@link TipProvider}, so a {@link Tip} knows it needn't bring its own provider. */
const Provided = createContext(false);

/**
 * Shares one tooltip timer across the app: after one tooltip has shown, moving to the next button
 * shows its tooltip without waiting again. Put it once at the root.
 */
export function TipProvider({ children }: { children: ReactNode }) {
  return (
    <Tooltip.Provider delayDuration={TIP_DELAY_MS} skipDelayDuration={300}>
      <Provided value={true}>{children}</Provided>
    </Tooltip.Provider>
  );
}

export interface TipProps {
  /**
   * What the control does. For an icon-only button pass the same i18n entry as its `aria-label`,
   * so the two can't drift (#1264).
   */
  label: string;
  /**
   * Its shortcut, written as in the command palette ("Mod+Z", "F2"): shown after the label as
   * "⌘Z" on a Mac and "Ctrl+Z" elsewhere, and set as the control's `aria-keyshortcuts`.
   */
  shortcut?: string;
  /** Which side of the control it opens on; Radix flips it when there's no room. */
  side?: 'top' | 'right' | 'bottom' | 'left';
  /** The control: one element that takes a ref (a button, a link, a Radix trigger). */
  children: ReactElement<{ disabled?: boolean }>;
}

/**
 * Wraps one control with a tooltip. A disabled button gets no pointer events, so a control that
 * can be disabled (it has a `disabled` prop, even `false`) sits in a span that takes the hover:
 * hovering it while off still says what it does and why. The span is there whether or not the
 * control is disabled right now, so turning it on or off never remounts it (it keeps focus).
 * Focus inside the span bubbles to it, so tabbing to the control still opens the tooltip.
 */
export function Tip({ label, shortcut, side = 'bottom', children }: TipProps) {
  const provided = useContext(Provided);
  const control = shortcut ? cloneElement(children, { 'aria-keyshortcuts': ariaShortcut(shortcut) } as object) : children;
  const canDisable = isValidElement(children) && 'disabled' in children.props;
  const trigger = canDisable ? <span className="ub-tip-wrap">{control}</span> : control;
  const tip = (
    <Tooltip.Root>
      {/* not for a focus that a tap or a click moved here, which would leave the tooltip open over the page (#3745) */}
      <Tooltip.Trigger asChild onFocus={(event) => !event.target.matches(':focus-visible') && event.preventDefault()}>{trigger}</Tooltip.Trigger>
      <Tooltip.Portal>
        <Tooltip.Content className="ub-tip" side={side} sideOffset={6} collisionPadding={8}>
          {label}
          {shortcut && <kbd>{shortcutText(shortcut)}</kbd>}
        </Tooltip.Content>
      </Tooltip.Portal>
    </Tooltip.Root>
  );
  // a component rendered on its own (a unit test, a story) works without the app's provider
  return provided ? tip : <Tooltip.Provider delayDuration={TIP_DELAY_MS}>{tip}</Tooltip.Provider>;
}

/** "Mod+Z" → "Meta+Z Control+Z", the form `aria-keyshortcuts` takes (both platforms' keys). */
export function ariaShortcut(shortcut: string): string {
  if (!shortcut.includes('Mod+')) {
    return shortcut;
  }
  return `${shortcut.replace(/Mod\+/g, 'Meta+')} ${shortcut.replace(/Mod\+/g, 'Control+')}`;
}
