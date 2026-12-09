import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { messagesFor } from '../i18n';
import { ServiceVersions, VersionLabel } from './Versions';

const base = { service: 'unbbayes-web-server', actions: [], staticBuffersOff: true };

describe('versions', () => {
  it('shows both versions in English and Portuguese', () => {
    const info = { ...base, version: '1.0.0-SNAPSHOT', coreVersion: '4.46.83' };
    const { unmount } = render(<VersionLabel info={info} messages={messagesFor('en')} />);
    expect(screen.getByTestId('versions').textContent).toContain('Web 1.0.0-SNAPSHOT · core 4.46.83');
    unmount();
    render(<VersionLabel info={info} messages={messagesFor('pt')} />);
    expect(screen.getByTestId('versions').textContent).toContain('núcleo 4.46.83');
  });

  it('shows nothing when the server sends no versions', () => {
    const { container } = render(<VersionLabel info={base} messages={messagesFor('en')} />);
    expect(container.textContent).toBe('');
  });

  it('fetches them from /api/info', async () => {
    const fetcher = (() => Promise.resolve(Response.json({ ...base, version: '1.0.0', coreVersion: '4.46.83' }))) as unknown as typeof fetch;
    render(<ServiceVersions messages={messagesFor('en')} fetcher={fetcher} />);
    expect((await screen.findByTestId('versions')).textContent).toContain('1.0.0');
  });

  it('shows nothing when /api/info fails', async () => {
    const fetcher = (() => Promise.reject(new Error('down'))) as unknown as typeof fetch;
    const { container } = render(<ServiceVersions messages={messagesFor('en')} fetcher={fetcher} />);
    await new Promise((r) => setTimeout(r, 10));
    expect(container.textContent).toBe('');
  });
});
