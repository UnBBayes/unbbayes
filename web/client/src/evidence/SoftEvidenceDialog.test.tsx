import { vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';

import { messagesFor } from '../i18n';
import { SoftEvidenceDialog } from './SoftEvidenceDialog';

describe('SoftEvidenceDialog (#906)', () => {
  const messages = messagesFor('en');

  function open(finding: Parameters<typeof SoftEvidenceDialog>[0]['finding'] = null) {
    const onSend = vi.fn();
    const onClose = vi.fn();
    render(<SoftEvidenceDialog node="Rain" states={['yes', 'no']} finding={finding} messages={messages} onSend={onSend} onClose={onClose} />);
    return { onSend, onClose };
  }

  it('enters one weight per state and sends them as a likelihood', () => {
    const { onSend, onClose } = open();
    expect(screen.getByRole('dialog', { name: 'Soft evidence: Rain' })).toBeTruthy();
    expect(document.activeElement).toBe(screen.getByLabelText('Weight of Rain = yes'));
    fireEvent.change(screen.getByLabelText('Weight of Rain = yes'), { target: { value: '3' } });
    expect(screen.getByRole('row', { name: /^yes/ }).textContent).toContain('75.0%');
    fireEvent.click(screen.getByRole('button', { name: 'Apply' }));
    expect(onSend).toHaveBeenCalledWith({ action: 'set_evidence', args: { evidence: { Rain: { likelihood: [3, 1] } } } });
    expect(onClose).toHaveBeenCalled();
  });

  it('starts from the current likelihood and clears it', () => {
    const { onSend, onClose } = open({ likelihood: [0.8, 0.2] });
    expect((screen.getByLabelText('Weight of Rain = no') as HTMLInputElement).value).toBe('0.2');
    fireEvent.click(screen.getByRole('button', { name: 'Clear' }));
    expect(onSend).toHaveBeenCalledWith({ action: 'clear_evidence', args: { nodes: ['Rain'] } });
    expect(onClose).toHaveBeenCalled();
  });

  it("sends target probabilities by Jeffrey's rule, and remembers the choice (#967)", () => {
    localStorage.removeItem('unbbayes.softEvidenceMode');
    const { onSend } = open();
    expect((screen.getByLabelText('Likelihood (weights)') as HTMLInputElement).checked).toBe(true);
    fireEvent.click(screen.getByLabelText("Target probabilities (Jeffrey's rule)"));
    expect(screen.getByRole('columnheader', { name: 'Target' })).toBeTruthy();
    fireEvent.change(screen.getByLabelText('Weight of Rain = yes'), { target: { value: '0.7' } });
    fireEvent.change(screen.getByLabelText('Weight of Rain = no'), { target: { value: '0.3' } });
    fireEvent.click(screen.getByRole('button', { name: 'Apply' }));
    expect(onSend).toHaveBeenCalledWith({ action: 'set_evidence', args: { evidence: { Rain: { soft: [0.7, 0.3] } } } });
    expect(localStorage.getItem('unbbayes.softEvidenceMode')).toBe('soft');
    localStorage.removeItem('unbbayes.softEvidenceMode');
  });

  it('opens a soft finding in its own mode', () => {
    open({ soft: [0.25, 0.75] });
    expect((screen.getByLabelText("Target probabilities (Jeffrey's rule)") as HTMLInputElement).checked).toBe(true);
    expect((screen.getByLabelText('Weight of Rain = no') as HTMLInputElement).value).toBe('0.75');
  });

  it('says why weights can not be sent, and disables Apply', () => {
    const { onSend } = open();
    const apply = screen.getByRole('button', { name: 'Apply' }) as HTMLButtonElement;
    fireEvent.change(screen.getByLabelText('Weight of Rain = yes'), { target: { value: '-1' } });
    expect(screen.getByRole('alert').textContent).toBe('Each weight must be a number of 0 or more.');
    expect(screen.getByLabelText('Weight of Rain = yes').getAttribute('aria-invalid')).toBe('true');
    expect(apply.disabled).toBe(true);
    fireEvent.change(screen.getByLabelText('Weight of Rain = yes'), { target: { value: '0' } });
    fireEvent.change(screen.getByLabelText('Weight of Rain = no'), { target: { value: '0' } });
    expect(screen.getByRole('alert').textContent).toBe('At least one weight must be more than 0.');
    fireEvent.submit(apply.closest('form')!);
    expect(onSend).not.toHaveBeenCalled();
    // nothing to clear without a finding
    expect((screen.getByRole('button', { name: 'Clear' }) as HTMLButtonElement).disabled).toBe(true);
  });

  it('closes with Escape or Cancel without sending', () => {
    const { onSend, onClose } = open();
    fireEvent.keyDown(screen.getByLabelText('Weight of Rain = yes'), { key: 'Escape' });
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(onClose).toHaveBeenCalledTimes(2);
    expect(onSend).not.toHaveBeenCalled();
  });

  it('speaks Portuguese', () => {
    render(<SoftEvidenceDialog node="Chuva" states={['sim', 'não']} finding={null} messages={messagesFor('pt')} onSend={() => {}} onClose={() => {}} />);
    expect(screen.getByRole('dialog', { name: 'Evidência suave: Chuva' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Aplicar' })).toBeTruthy();
  });
});
