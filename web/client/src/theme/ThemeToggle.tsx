// The light/dark switch (#897). Slice 2 (#898) moves it into the top bar with the other icons.

import { useSyncExternalStore } from 'react';

import type { Messages } from '../i18n';
import { Tip } from '../shell/Tip';
import { currentTheme, onThemeChange, toggleTheme } from './theme';

// Lucide "moon" and "sun" (ISC), the desktop toolbar's icons
const MOON = <path d="M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401" />;
const SUN = (
  <>
    <circle cx="12" cy="12" r="4" />
    {['M12 2v2', 'M12 20v2', 'm4.93 4.93 1.41 1.41', 'm17.66 17.66 1.41 1.41', 'M2 12h2', 'M20 12h2', 'm6.34 17.66-1.41 1.41', 'm19.07 4.93-1.41 1.41'].map((d) => (
      <path key={d} d={d} />
    ))}
  </>
);

/** The theme now, and the command that changes it: its label says what it changes to. */
export function useThemeSwitch(messages: Messages) {
  const theme = useSyncExternalStore(onThemeChange, () => currentTheme()); // the page's, so that two places never disagree
  return { theme, label: theme === 'dark' ? messages.switchToLight : messages.switchToDark, change: () => void toggleTheme() };
}

export function ThemeToggle({ messages }: { messages: Messages }) {
  const { theme, label, change } = useThemeSwitch(messages);
  return (
    <Tip label={label}>
      <button type="button" className="ub-icon-button" aria-label={label} onClick={change}>
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          {theme === 'dark' ? SUN : MOON}
        </svg>
      </button>
    </Tip>
  );
}
