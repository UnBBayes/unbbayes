import { describe, expect, it } from 'vitest';

import { messagesFor } from '../i18n';
import { describeEdit } from './messages';

describe('describeEdit (#3075)', () => {
  const { edits } = messagesFor('en').account;

  it('reads as a plain line, and a batch as its steps, each once', () => {
    expect(describeEdit({ action: 'add_edge', args: { from: 'A', to: 'B' } }, edits)).toBe('Add the arc from A to B');
    const move = { action: 'move_node', args: { name: 'A', x: 1, y: 2 } };
    expect(describeEdit({ action: 'batch', args: { actions: [move, move, { action: 'remove_node', args: { name: 'B' } }] } }, edits)).toBe('Move A; Delete B');
    expect(describeEdit({ action: 'something_new', args: null }, edits)).toBe('something_new');
  });

  it('has the same edits in both languages', () => {
    expect(Object.keys(messagesFor('pt').account.edits)).toEqual(Object.keys(edits));
  });
});
