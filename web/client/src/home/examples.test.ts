import { EXAMPLES, file } from './examples';

describe('examples (#904)', () => {
  it('finds every example file in the repository', async () => {
    for (const example of EXAMPLES) {
      expect((await example.load()).length).toBeGreaterThan(100);
    }
  });

  it('fails only when a missing example is opened, not while the page loads', async () => {
    const load = file('asia.net', {});
    await expect(load()).rejects.toThrow('no example asia.net');
  });
});
