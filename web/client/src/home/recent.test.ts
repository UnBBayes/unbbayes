import { beforeEach, describe, expect, it } from 'vitest';

import { clearOpened, forgetNetwork, forgetOtherAccounts, forgetUnopenable, noteOpened, recentNetworks, rememberNetwork } from './recent';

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

  it('never drops one from before accounts whose key is here (#1349)', () => {
    localStorage.setItem('unbbayes.owner.old', 'key');
    rememberNetwork('old', 'Lab model');
    for (let i = 0; i < 40; i++) {
      rememberNetwork(`n${i}`, null);
    }
    expect(recentNetworks()).toHaveLength(31);
    clearOpened();
    forgetUnopenable('old');
    expect(recentNetworks().map((n) => n.id)).toEqual(['old']);
    rememberNetwork('n1', null);
    forgetUnopenable('n1');
    expect(recentNetworks().map((n) => n.id)).toEqual(['old']);
  });

  it('forgets one, and survives bad stored data', () => {
    rememberNetwork('a', 'A');
    rememberNetwork('b', 'B');
    forgetNetwork('a');
    expect(recentNetworks().map((n) => n.id)).toEqual(['b']);
    localStorage.setItem('unbbayes.recent', '{not json');
    expect(recentNetworks()).toEqual([]);
  });

  it('notes for a signed-in person only what does not come from the server, and private networks for that account (#1349)', () => {
    // made or opened before signing in, so already in the list
    for (const id of ['mine', 'joined', 'old', 'linked']) {
      noteOpened(id, id, null, 'own');
    }
    noteOpened('mine', 'mine', 'ana', 'own');
    noteOpened('joined', 'joined', 'ana', 'own');
    noteOpened('old', 'old', 'ana', 'legacy');
    noteOpened('linked', 'linked', 'ana', 'link');
    expect(recentNetworks().map((n) => [n.id, n.account])).toEqual([
      ['linked', 'ana'],
      ['old', undefined],
    ]);
  });

  it('takes one account\'s networks off the list for another, and for nobody (#1349)', () => {
    noteOpened('guest', 'By a guest', null, 'link');
    noteOpened('ana', 'Secret', 'ana', 'link');
    forgetOtherAccounts('ana');
    expect(recentNetworks()).toHaveLength(2);
    forgetOtherAccounts('bruno');
    expect(recentNetworks().map((n) => n.id)).toEqual(['guest']);
    noteOpened('ana', 'Secret', 'ana', 'link');
    forgetOtherAccounts(null);
    expect(localStorage.getItem('unbbayes.recent')).not.toContain('Secret');
  });
});
