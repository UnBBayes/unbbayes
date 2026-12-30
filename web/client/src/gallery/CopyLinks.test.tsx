import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { messagesFor } from '../i18n';
import { CopyLinks } from './CopyLinks';

const messages = messagesFor('en');
const words = messages.gallery;

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('Copy link', () => {
  it('gives the address with the version, and the one that asks to open a copy', async () => {
    const copied: string[] = [];
    vi.stubGlobal('navigator', { clipboard: { writeText: async (text: string) => void copied.push(text) } });
    render(<CopyLinks messages={messages} model="asia@1" version={1} onClose={() => undefined} />);
    expect(screen.getByLabelText<HTMLInputElement>(words.linkToLook).value).toBe(`${location.origin}/g/asia@1`);
    fireEvent.click(screen.getByRole('button', { name: `${words.copyLinkButton}: ${words.linkForClass}` }));
    await screen.findByText(words.linkWasCopied);
    expect(copied).toEqual([`${location.origin}/g/asia@1?copy=1`]);
  });

  it('says nothing of signing in where the server has no sign-in', () => {
    render(<CopyLinks messages={messages} model="asia@1" version={1} onClose={() => undefined} />);
    expect(screen.getByRole('dialog').textContent).not.toContain(words.linkGuest);
  });

  it('selects the address when the browser does not allow copying', async () => {
    vi.stubGlobal('navigator', { clipboard: { writeText: () => Promise.reject(new Error('no')) } });
    render(<CopyLinks messages={messages} model="asia@1" version={1} onClose={() => undefined} />);
    fireEvent.click(screen.getByRole('button', { name: `${words.copyLinkButton}: ${words.linkToLook}` }));
    await screen.findByText(words.linkNotCopied);
    const field = screen.getByLabelText<HTMLInputElement>(words.linkToLook);
    expect(field.selectionEnd).toBe(field.value.length);
  });
});
