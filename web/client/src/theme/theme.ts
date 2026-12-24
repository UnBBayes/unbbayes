// Light and dark themes (issue #897). The user's choice is kept in local storage; without one the
// editor follows the system (prefers-color-scheme) and changes with it. The colours themselves are
// CSS variables in tokens.css, switched by data-theme on <html>.

export type Theme = 'light' | 'dark';
export type ThemeChoice = Theme | 'system';

const KEY = 'unbbayes.theme';

type Store = Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>;
type Media = (query: string) => Pick<MediaQueryList, 'matches' | 'addEventListener' | 'removeEventListener'>;

function systemMedia(): Media | null {
  return typeof window !== 'undefined' && typeof window.matchMedia === 'function' ? (q) => window.matchMedia(q) : null;
}

function localStore(): Store | null {
  try {
    return typeof localStorage !== 'undefined' ? localStorage : null;
  } catch {
    return null; // storage can be blocked (private mode, sandboxed frames)
  }
}

/** The stored choice; 'system' when there is none or it is not one we know. */
export function loadChoice(store: Store | null = localStore()): ThemeChoice {
  const value = store?.getItem(KEY);
  return value === 'light' || value === 'dark' ? value : 'system';
}

/** Keeps the choice; 'system' forgets it, so the system's theme applies again. */
export function saveChoice(choice: ThemeChoice, store: Store | null = localStore()): void {
  if (!store) {
    return;
  }
  if (choice === 'system') {
    store.removeItem(KEY);
  } else {
    store.setItem(KEY, choice);
  }
}

/** The theme a choice gives now. */
export function resolve(choice: ThemeChoice, media: Media | null = systemMedia()): Theme {
  if (choice !== 'system') {
    return choice;
  }
  return media?.('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

/**
 * Shows a theme choice on the page and, for 'system', follows the system's changes.
 *
 * @returns a function that stops following them
 */
export function applyChoice(
  choice: ThemeChoice,
  root: HTMLElement = document.documentElement,
  media: Media | null = systemMedia(),
): () => void {
  root.dataset.theme = resolve(choice, media);
  if (choice !== 'system' || !media) {
    return () => {};
  }
  const query = media('(prefers-color-scheme: dark)');
  const follow = () => {
    root.dataset.theme = query.matches ? 'dark' : 'light';
    changed();
  };
  query.addEventListener('change', follow);
  return () => query.removeEventListener('change', follow);
}

/** The theme shown on the page now. */
export function currentTheme(root: HTMLElement = document.documentElement): Theme {
  return root.dataset.theme === 'dark' ? 'dark' : 'light';
}

const listeners = new Set<() => void>();
const changed = () => listeners.forEach((listener) => listener());

/** Calls back after each change of the theme on the page, whoever made it; returns a function that stops that. */
export function onThemeChange(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

let stopFollowing: () => void = () => {};

/** Applies the stored choice when the page starts. */
export function startTheme(): void {
  stopFollowing();
  stopFollowing = applyChoice(loadChoice());
}

/** Switches to the other theme and keeps that as the user's choice. */
export function toggleTheme(): Theme {
  const next: Theme = currentTheme() === 'dark' ? 'light' : 'dark';
  saveChoice(next);
  stopFollowing();
  stopFollowing = applyChoice(next);
  changed();
  return next;
}
