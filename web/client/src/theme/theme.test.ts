import { describe, expect, it, vi } from 'vitest';

import { applyChoice, loadChoice, resolve, saveChoice } from './theme';

function memoryStore() {
  const data = new Map<string, string>();
  return {
    getItem: (k: string) => data.get(k) ?? null,
    setItem: (k: string, v: string) => void data.set(k, v),
    removeItem: (k: string) => void data.delete(k),
    data,
  };
}

function fakeMedia(dark: boolean) {
  const listeners = new Set<() => void>();
  const query = {
    matches: dark,
    addEventListener: (_: string, l: () => void) => void listeners.add(l),
    removeEventListener: (_: string, l: () => void) => void listeners.delete(l),
  };
  return {
    media: vi.fn(() => query) as unknown as Parameters<typeof resolve>[1] & ((q: string) => typeof query),
    set(value: boolean) {
      query.matches = value;
      listeners.forEach((l) => l());
    },
    listeners,
  };
}

describe('theme choice', () => {
  it('defaults to the system and keeps light or dark', () => {
    const store = memoryStore();
    expect(loadChoice(store)).toBe('system');
    saveChoice('dark', store);
    expect(loadChoice(store)).toBe('dark');
    saveChoice('system', store);
    expect(store.data.size).toBe(0);
    store.setItem('unbbayes.theme', 'purple');
    expect(loadChoice(store)).toBe('system');
  });

  it('works without storage', () => {
    expect(loadChoice(null)).toBe('system');
    expect(() => saveChoice('dark', null)).not.toThrow();
  });

  it('resolves the system choice from prefers-color-scheme', () => {
    expect(resolve('system', fakeMedia(true).media)).toBe('dark');
    expect(resolve('system', fakeMedia(false).media)).toBe('light');
    expect(resolve('system', null)).toBe('light');
    expect(resolve('light', fakeMedia(true).media)).toBe('light');
  });

  it('follows the system while the choice is system, and stops when asked', () => {
    const root = document.createElement('html');
    const system = fakeMedia(false);
    const stop = applyChoice('system', root, system.media);
    expect(root.dataset.theme).toBe('light');
    system.set(true);
    expect(root.dataset.theme).toBe('dark');
    stop();
    expect(system.listeners.size).toBe(0);
  });

  it('ignores the system for an explicit choice', () => {
    const root = document.createElement('html');
    const system = fakeMedia(true);
    applyChoice('light', root, system.media);
    expect(root.dataset.theme).toBe('light');
    expect(system.listeners.size).toBe(0);
  });
});
