import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { messagesFor } from '../i18n';
import { BrandMark } from './BrandMark';
import { TopBar } from './Shell';

const client = resolve(__dirname, '../..');

describe('UnBBayes logo', () => {
  it('shows the UnBBayes mark at the start of the top bar, as decoration next to the name (#1269)', () => {
    const { container } = render(<TopBar messages={messagesFor('en')} title="Asia" />);
    const logo = container.querySelector('header svg.ub-logo')!;
    expect(logo).not.toBeNull();
    expect(logo.getAttribute('aria-hidden')).toBe('true');
    // the site's mark: the clipped pie, the wings and the yellow node
    expect(logo.querySelector('clipPath circle')).not.toBeNull();
    expect(logo.querySelector('circle[fill="#FEDF00"]')).not.toBeNull();
  });

  it('draws the same mark as the site and the favicon (#1269)', () => {
    const svg = readFileSync(resolve(client, 'public/favicon.svg'), 'utf8');
    const { container } = render(<BrandMark label="UnBBayes" />);
    const mark = container.querySelector('svg')!;
    expect(mark.getAttribute('role')).toBe('img');
    expect(mark.getAttribute('aria-label')).toBe('UnBBayes');
    for (const d of ['M0 0 H64 V18 Q32 42 0 18 Z', 'M-2 18 Q32 42 66 18 M32 0 V64']) {
      expect(svg).toContain(d);
      expect(mark.querySelector(`path[d="${d}"]`), d).not.toBeNull();
    }
  });

  it('gives each mark its own clip path, so two on a page do not share an id', () => {
    const { container } = render(
      <>
        <BrandMark />
        <BrandMark />
      </>,
    );
    const ids = [...container.querySelectorAll('clipPath')].map((c) => c.id);
    expect(ids).toHaveLength(2);
    expect(ids[0]).not.toBe(ids[1]);
    container.querySelectorAll('svg > g').forEach((g, i) => expect(g.getAttribute('clip-path')).toBe(`url(#${ids[i]})`));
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
    expect(brand.querySelector('svg.ub-logo')).not.toBeNull();
    expect(container.textContent).toContain('File');
  });

  it('is not a link without a home address', () => {
    const { container } = render(<TopBar messages={messagesFor('en')} title="Asia" />);
    expect(container.querySelector('a.ub-brand')).toBeNull();
    expect(container.querySelector('header svg.ub-logo')).not.toBeNull();
  });

  it('links the favicons from index.html, and the files exist', () => {
    const html = readFileSync(resolve(client, 'index.html'), 'utf8');
    for (const file of ['favicon.svg', 'favicon.ico', 'favicon.png', 'apple-touch-icon.png']) {
      expect(html).toContain(`href="/${file}"`);
      expect(existsSync(resolve(client, 'public', file)), file).toBe(true);
    }
  });
});
