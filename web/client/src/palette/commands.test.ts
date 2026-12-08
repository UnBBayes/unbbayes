import { keys, search, type Command } from './commands';

const c = (id: string, label: string, node: string | null = null, description?: string): Command => ({ id, label, node, description, run: () => {} });

describe('command search (#905)', () => {
  const commands = [
    c('layout', 'Auto layout'),
    c('clear', 'Clear evidence'),
    c('goto:Rain', 'Go to node', 'Rain', 'Did it rain?'),
    c('impact:Rain', 'Evidence impact on it', 'Rain', 'Did it rain?'),
    c('goto:Drain', 'Go to node', 'Drain'),
    c('goto:Grass', 'Go to node', 'Grass', 'Wet after rain'),
  ];

  it('lists the editor’s commands without a query', () => {
    expect(search(commands, '  ').map((x) => x.id)).toEqual(['layout', 'clear']);
  });

  it('finds nodes by name before description, and each match lists the node’s commands', () => {
    expect(search(commands, 'rain').map((x) => x.id)).toEqual(['goto:Rain', 'impact:Rain', 'goto:Drain', 'goto:Grass']);
  });

  it('needs every word to match, in name, label or description', () => {
    expect(search(commands, 'rain impact').map((x) => x.id)).toEqual(['impact:Rain']);
    expect(search(commands, 'layout').map((x) => x.id)).toEqual(['layout']);
    expect(search(commands, 'zzz')).toEqual([]);
  });

  it('writes shortcuts with ⌘ on a Mac and Ctrl elsewhere', () => {
    expect(keys('Mod+Shift+Z', true)).toBe('⌘⇧Z');
    expect(keys('Mod+K', false)).toBe('Ctrl+K');
    expect(keys('L', false)).toBe('L');
  });
});
