// The cookie bar (issue #3558, docs/design/web-sign-in-ux.md §11a, "Today") and what the footer and the Help menu need to
// link the privacy notice. All of it waits for the notice: the server names its address in /api/info, only with sign-in on
// and only once the operator has set it. Until then the site shows what it showed before.

import { createContext, useCallback, useContext, useLayoutEffect, useMemo, useRef, useState, type ReactNode } from 'react';

import { useAccount } from '../account/AccountProvider';
import type { Messages } from '../i18n';
import './privacy.css';

/** The bar was closed in this browser, for these {@link CHOICES}. */
const SEEN = 'unbbayes.cookie-bar';
/** What the bar tells people about. Raise it when a category is added, and the bar comes back once for everybody. */
const CHOICES = '1';

function seen(): boolean {
  try {
    return localStorage.getItem(SEEN) === CHOICES;
  } catch {
    return false;
  }
}

export interface PrivacyContextValue {
  /** The address of this server's privacy notice. Null if there is none: then nothing may link to it or speak of cookies. */
  notice: string | null;
  /** The address of this server's terms of use (#3863), or null: then nothing names them. */
  terms: string | null;
  /** Shows the bar again and moves the focus to it, for whoever asked for it. */
  showCookies: () => void;
}

const PrivacyContext = createContext<PrivacyContextValue>({ notice: null, terms: null, showCookies: () => undefined });

export function usePrivacy(): PrivacyContextValue {
  return useContext(PrivacyContext);
}

/** Puts the bar before the page, so it is first in the tab order. */
export function PrivacyProvider({ messages, children }: { messages: Messages; children: ReactNode }) {
  const { privacyNotice: notice, termsOfUse: terms, countsVisits } = useAccount();
  const [open, setOpen] = useState(() => !seen());
  /** Goes up each time somebody asks for the bar. */
  const [asked, setAsked] = useState(0);
  const top = useRef<HTMLDivElement>(null);
  /** What had the focus when somebody asked for the bar. */
  const opener = useRef<Element | null>(null);
  const showCookies = useCallback(() => {
    opener.current = document.activeElement;
    setOpen(true);
    setAsked((n) => n + 1);
  }, []);
  const value = useMemo(() => ({ notice, terms, showCookies }), [notice, terms, showCookies]);
  const close = () => {
    try {
      localStorage.setItem(SEEN, CHOICES);
    } catch {
      // storage off: closed until the page is left
    }
    setOpen(false);
    // the button that had the focus is gone; the page must not jump for somebody who had scrolled down
    const back = opener.current instanceof HTMLElement && opener.current !== document.body && opener.current.isConnected ? opener.current : top.current;
    opener.current = null;
    back?.focus({ preventScroll: true });
  };
  return (
    <PrivacyContext.Provider value={value}>
      {notice && <div ref={top} tabIndex={-1} className="page-top" />}
      {notice && open && <CookieBar messages={messages} notice={notice} counted={countsVisits} asked={asked} onClose={close} />}
      {children}
    </PrivacyContext.Provider>
  );
}

interface CookieBarProps {
  messages: Messages;
  notice: string;
  /** This server counts page views. */
  counted: boolean;
  asked: number;
  onClose: () => void;
}

/** A bar at the bottom of the window, not a dialog: the page works behind it, and ends above it (privacy.css). */
function CookieBar({ messages, notice, counted, asked, onClose }: CookieBarProps) {
  const words = messages.privacy;
  const bar = useRef<HTMLElement>(null);
  // the page gives up the bar's height, which changes with the window's width and the language
  useLayoutEffect(() => {
    const root = document.documentElement;
    const measure = () => root.style.setProperty('--ub-cookie-bar', `${bar.current?.offsetHeight ?? 0}px`);
    measure();
    const observer = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(measure);
    if (bar.current) {
      observer?.observe(bar.current, { box: 'border-box' });
    }
    return () => {
      observer?.disconnect();
      root.style.removeProperty('--ub-cookie-bar');
    };
  }, []);
  useLayoutEffect(() => {
    if (asked > 0) {
      bar.current?.focus({ preventScroll: true });
    }
  }, [asked]);
  return (
    <section ref={bar} tabIndex={-1} className="cookie-bar" aria-label={words.cookies}>
      <p>
        {words.bar}
        {counted && ` ${words.counted}`}
      </p>
      <div>
        <a href={notice} target="_blank" rel="noreferrer">
          {messages.account.privacyNotice}
          <span className="ub-visually-hidden"> ({messages.account.opensInNewTab})</span>
        </a>
        <button type="button" className="ub-button primary" onClick={onClose}>
          {words.ok}
        </button>
      </div>
    </section>
  );
}
