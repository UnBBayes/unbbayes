import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import type { Account } from '../account/account';
import { AccountProvider } from '../account/AccountProvider';
import { messagesFor } from '../i18n';
import type { ModelShown } from './model';
import { ModelQuestion } from './ModelQuestion';

const messages = messagesFor('en');
const GUEST: Account = { signedIn: false, providers: [{ id: 'google', name: 'Google' }] };
const model: ModelShown = { version: 1, openCopy: () => undefined, newCopy: () => undefined, ask: () => undefined, own: null, copying: false, evidence: false, about: { evidence: [] } as unknown as ModelShown['about'], retrying: false };

afterEach(() => {
  cleanup();
  history.replaceState(null, '', '/');
});

describe('the question "Open a copy?"', () => {
  it('leads a guest to the sign-in that comes back to it, and waits while that window is open', async () => {
    const fetcher = ((url: string) =>
      Promise.resolve(Response.json(url.startsWith('/api/info') ? { service: 's', actions: [], signIn: true } : GUEST))) as typeof fetch;
    history.replaceState(null, '', '/g/asia@1');
    render(
      <AccountProvider messages={messages} fetcher={fetcher}>
        <ModelQuestion messages={messages} name="Asia" model={model} onClose={() => undefined} />
      </AccountProvider>,
    );
    fireEvent.click(await screen.findByRole('button', { name: messages.gallery.askSignIn }));
    expect(location.search).toBe('?copy=1');
    expect(screen.queryByText(messages.gallery.askWhy)).toBeNull();
    expect(screen.getByRole('dialog')).toBeTruthy();
  });
});
