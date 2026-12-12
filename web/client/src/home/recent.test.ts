import { beforeEach, describe, expect, it } from 'vitest';

import { forgetNetwork, recentNetworks, rememberNetwork } from './recent';

describe('recent networks (#1332)', () => {
  beforeEach(() => localStorage.clear());

  it('keeps the latest first, once each, with the newest name', () => {
    rememberNetwork('a', 'Alpha', new Date('2026-12-11T10:00:00Z'));
    rememberNetwork('b', 'Beta', new Date('2026-12-11T11:00:00Z'));
    rememberNetwork('a', 'Alpha renamed', new Date('2026-12-11T12:00:00Z'));
    expect(recentNetworks().map((n) => [n.id, n.name])).toEqual([
      ['a', 'Alpha renamed'],
      ['b', 'Beta'],
    ]);
  });

  it('keeps at most 30', () => {
    for (let i = 0; i < 40; i++) {
      rememberNetwork(`n${i}`, null);
    }
    const list = recentNetworks();
    expect(list).toHaveLength(30);
    expect(list[0].id).toBe('n39');
  });

  it('forgets one, and survives bad stored data', () => {
    rememberNetwork('a', 'A');
    rememberNetwork('b', 'B');
    forgetNetwork('a');
    expect(recentNetworks().map((n) => n.id)).toEqual(['b']);
    localStorage.setItem('unbbayes.recent', '{not json');
    expect(recentNetworks()).toEqual([]);
  });
});
