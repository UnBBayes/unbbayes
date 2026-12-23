import { describe, expect, it } from 'vitest';
import { COOKIE_PATHS, emptyObserved, outsideHost, problems } from './observedStorage';

describe('the observed_storage block (#2142)', () => {
  it('an empty observation has every key privacycheck.py needs', () => {
    const block = emptyObserved();
    expect(problems(block)).toEqual([]);
    expect(Object.keys(block).sort()).toEqual(
      ['cookies', 'document_cookie', 'files', 'hosts', 'local_storage', 'session_storage', 'set_cookie'],
    );
    expect(Object.keys(block.set_cookie).sort()).toEqual([...COOKIE_PATHS].sort());
  });

  it('names what is missing or of the wrong type', () => {
    expect(problems({})).toEqual(
      expect.arrayContaining(['cookies', 'local_storage', 'session_storage', 'hosts', 'files', 'document_cookie', 'set_cookie']),
    );
    const block = { ...emptyObserved(), hosts: 'gc.zgo.at' as unknown as string[] };
    expect(problems(block)).toEqual(['hosts']);
    const noPath = emptyObserved();
    delete (noPath.set_cookie as Record<string, unknown>)['/api/info'];
    expect(problems(noPath)).toEqual(['set_cookie[/api/info]']);
    expect(problems(null)).not.toEqual([]);
  });

  it('counts only requests to another web origin as outside hosts', () => {
    const origin = 'https://web.unbbayes.org';
    expect(outsideHost('https://web.unbbayes.org/api/info', origin)).toBeNull();
    expect(outsideHost('https://unbbayes-web.goatcounter.com/count?p=/', origin)).toBe('unbbayes-web.goatcounter.com');
    expect(outsideHost('data:image/png;base64,AAAA', origin)).toBeNull();
    expect(outsideHost('blob:https://web.unbbayes.org/x', origin)).toBeNull();
    expect(outsideHost('not a url', origin)).toBeNull();
    expect(outsideHost('http://web.unbbayes.org/', origin)).toBe('web.unbbayes.org');
  });
});
