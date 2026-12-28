// The desktop's toolbar icons (issue #898, design web-editor-ux.md): Lucide (ISC, see
// src/main/resources/icons/svg/lucide/LICENSE) and the UnBBayes node icons, read from the core's
// resources at build time, so the desktop and the web show the same pictures. What only the web has
// is in ./icons.

const files = import.meta.glob(['../../../../src/main/resources/icons/svg/*/*.svg', './icons/*.svg'], {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>;

/** Icon name (file name without .svg) to the SVG's inner markup. */
export const ICONS: Record<string, string> = Object.fromEntries(
  Object.entries(files).map(([path, text]) => {
    const name = path.slice(path.lastIndexOf('/') + 1, -'.svg'.length);
    const inner = /<svg[^>]*>([\s\S]*)<\/svg>/.exec(text)?.[1] ?? '';
    // no text between the elements, so an icon adds nothing to its button's text
    return [name, inner.replace(/<!--[\s\S]*?-->/g, '').replace(/>\s+</g, '><').trim()];
  }),
);

export interface IconProps {
  name: string;
  size?: number;
  className?: string;
}

/** An icon as inline SVG in the current text colour; decorative, so screen readers skip it. */
export function Icon({ name, size = 16, className }: IconProps) {
  return (
    <svg
      className={className ? `ub-icon ${className}` : 'ub-icon'}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      dangerouslySetInnerHTML={{ __html: ICONS[name] ?? '' }}
    />
  );
}
