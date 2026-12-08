import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { ICONS, Icon } from './Icon';

describe('Icon', () => {
  it('reads the desktop icons, Lucide and UnBBayes', () => {
    for (const name of ['moon', 'sun', 'save', 'mouse-pointer-2', 'bn-node-probabilistic', 'bn-reset-evidence', 'expand', 'circle-question-mark']) {
      expect(ICONS[name], name).toMatch(/<(path|rect|circle|polyline|line)/);
    }
  });

  it('draws an icon in the text colour, hidden from screen readers', () => {
    const { container } = render(<Icon name="moon" size={18} />);
    const svg = container.querySelector('svg')!;
    expect(svg.getAttribute('aria-hidden')).toBe('true');
    expect(svg.getAttribute('stroke')).toBe('currentColor');
    expect(svg.getAttribute('width')).toBe('18');
    expect(svg.innerHTML).toContain('<path');
  });
});
