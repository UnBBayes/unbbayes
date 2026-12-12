import { vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';

import { messagesFor } from '../i18n';
import type { NetworkDoc } from '../protocol/types';
import { ConditionalLikelihoodDialog } from './ConditionalLikelihoodDialog';

const doc = {
  nodes: [
    { name: 'Disease', type: 'chance', states: ['yes', 'no'], parents: [], children: ['Test'] },
    { name: 'Test', type: 'chance', states: ['positive', 'negative'], parents: ['Disease'], children: [] },
  ],
  evidence: {},
} as unknown as NetworkDoc;

describe('ConditionalLikelihoodDialog (#966)', () => {
  it('gives the weights per combination of the given nodes and sends {conditional}', () => {
    const onSend = vi.fn();
    const onClose = vi.fn();
    render(<ConditionalLikelihoodDialog doc={doc} node={doc.nodes[1]} messages={messagesFor('en')} onSend={onSend} onClose={onClose} />);
    expect(screen.getByRole('dialog', { name: 'Conditional likelihood: Test' })).toBeTruthy();
    expect((screen.getByLabelText('Disease') as HTMLInputElement).checked).toBe(true);
    fireEvent.change(screen.getByLabelText('Weight of Test = positive given Disease = yes'), { target: { value: '0.9' } });
    fireEvent.change(screen.getByLabelText('Weight of Test = negative given Disease = yes'), { target: { value: '0.1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Apply' }));
    expect(onSend).toHaveBeenCalledWith({
      action: 'set_evidence',
      args: { evidence: { Test: { conditional: [{ given: { Disease: 'yes' }, weights: [0.9, 0.1] }, { given: { Disease: 'no' }, weights: [1, 1] }] } } },
    });
    expect(onClose).toHaveBeenCalled();
  });

  it('needs a given node', () => {
    render(<ConditionalLikelihoodDialog doc={doc} node={doc.nodes[1]} messages={messagesFor('en')} onSend={vi.fn()} onClose={vi.fn()} />);
    fireEvent.click(screen.getByLabelText('Disease'));
    expect(screen.getByRole('alert').textContent).toBe('Choose at least one node to condition on.');
    expect((screen.getByRole('button', { name: 'Apply' }) as HTMLButtonElement).disabled).toBe(true);
  });
});
