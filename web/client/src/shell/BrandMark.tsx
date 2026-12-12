// The UnBBayes mark (#1269), the same drawing as the site's (UnBBayes/unbbayes-site,
// src/components/Logo.astro and public/favicon.svg): concept C, "pie with wings". The original
// logo's circle (a probability pie) in Brazil's green and blue, cut by Brasília's Plano Piloto
// (a straight monumental axis and a curved "wings" axis), with a yellow node where they cross.
// Inline SVG, so it stays sharp at any size and follows the theme.

import { useId } from 'react';

export interface BrandMarkProps {
  /** Width and height in CSS pixels. */
  size?: number;
  /**
   * Its accessible name. Leave it out where the mark sits next to the name "UnBBayes" (the top
   * bar): it is then decoration, hidden from screen readers.
   */
  label?: string;
  className?: string;
}

/**
 * Draws the mark. The axes' cut lines take the colour of what is behind the mark
 * (`--ub-mark-gap`, the top bar's or the page's background), as on the site, so the mark reads as
 * cut on both themes; the blue is lighter on the dark theme (tokens.css), as on the site.
 */
export function BrandMark({ size = 28, label, className }: BrandMarkProps) {
  // one clip path per mark: two marks on a page must not share an id
  const clip = `ub-mark-clip-${useId().replace(/[^a-zA-Z0-9_-]/g, '')}`;
  const decorative = label === undefined;
  return (
    <svg
      className={`ub-mark${className ? ` ${className}` : ''}`}
      width={size}
      height={size}
      viewBox="0 0 64 64"
      role={decorative ? undefined : 'img'}
      aria-label={label}
      aria-hidden={decorative ? true : undefined}
      focusable="false"
    >
      <defs>
        <clipPath id={clip}>
          <circle cx="32" cy="32" r="30" />
        </clipPath>
      </defs>
      <g clipPath={`url(#${clip})`}>
        <rect className="ub-mark-azul" width="64" height="64" />
        <path d="M0 0 H64 V18 Q32 42 0 18 Z" fill="#009C3B" />
        <path className="ub-mark-gap" d="M-2 18 Q32 42 66 18 M32 0 V64" fill="none" strokeWidth="3.5" />
      </g>
      <circle className="ub-mark-gap" cx="32" cy="30" r="5.5" fill="#FEDF00" strokeWidth="2" />
    </svg>
  );
}
