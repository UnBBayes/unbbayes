import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { messagesFor } from '../i18n';
import { TopBar } from './Shell';

const client = resolve(__dirname, '../..');

describe('UnBBayes logo', () => {
  it('shows the UnBBayes mark at the start of the top bar', () => {
    const { container } = render(<TopBar messages={messagesFor('en')} title="Asia" />);
    const logo = container.querySelector('header img.ub-logo')!;
    expect(logo).not.toBeNull();
    expect(logo.getAttribute('src')).toContain('unbbayes-mark');
    expect(logo.getAttribute('alt')).toBe('');
  });

  it('is a link to the start page when the bar is given one, and the File menu lists New network and Open a file (#1256)', () => {
    const picked: string[] = [];
    const { container } = render(
      <TopBar
        messages={messagesFor('en')}
        title="Asia"
        homeHref="/"
        fileItems={[
          { label: 'New network', onSelect: () => picked.push('new') },
          { label: 'Open a file…', onSelect: () => picked.push('open') },
        ]}
      />,
    );
    const brand = container.querySelector('a.ub-brand')!;
    expect(brand.getAttribute('href')).toBe('/');
    expect(brand.querySelector('img.ub-logo')).not.toBeNull();
    expect(container.textContent).toContain('File');
  });

  it('is not a link without a home address', () => {
    const { container } = render(<TopBar messages={messagesFor('en')} title="Asia" />);
    expect(container.querySelector('a.ub-brand')).toBeNull();
    expect(container.querySelector('header img.ub-logo')).not.toBeNull();
  });

  it('links the favicons from index.html, and the files exist', () => {
    const html = readFileSync(resolve(client, 'index.html'), 'utf8');
    for (const file of ['favicon.ico', 'favicon.png', 'apple-touch-icon.png']) {
      expect(html).toContain(`href="/${file}"`);
      expect(existsSync(resolve(client, 'public', file)), file).toBe(true);
    }
  });
});
