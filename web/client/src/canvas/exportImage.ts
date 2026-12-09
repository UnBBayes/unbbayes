// The canvas as an image (issue #909): the nodes and arcs as they are drawn, in the current
// theme, fitted to the network with a margin, as SVG or PNG. html-to-image copies the computed
// styles, so the export looks like the canvas; handles, the grid, the minimap and the controls
// are left out. html-to-image is loaded on the first export, so it stays out of the first bundle.

import { getViewportForBounds, type Rect } from '@xyflow/react';

export type ImageFormat = 'svg' | 'png';

/** Padding around the network, in pixels at zoom 1. */
const MARGIN = 32;

/** The largest export side, so a huge network doesn't make a huge PNG. */
const MAX_SIDE = 4096;

/** The size and transform that show {@code bounds} at zoom 1 (smaller if too big), with a margin. */
export function exportFrame(bounds: Rect): { width: number; height: number; transform: string } {
  const scale = Math.min(1, MAX_SIDE / (bounds.width + 2 * MARGIN), MAX_SIDE / (bounds.height + 2 * MARGIN));
  const width = Math.ceil((bounds.width + 2 * MARGIN) * scale);
  const height = Math.ceil((bounds.height + 2 * MARGIN) * scale);
  const viewport = getViewportForBounds(bounds, width, height, scale, scale, 0);
  return { width, height, transform: `translate(${viewport.x}px, ${viewport.y}px) scale(${viewport.zoom})` };
}

/** File name for the export: the network's name, made safe, with the format's extension. */
export function imageFileName(network: string, format: ImageFormat): string {
  const base = network.trim().replace(/[\\/:*?"<>|]+/g, '_') || 'network';
  return `${base}.${format}`;
}

/**
 * Writes each arc's stroke on the path itself while {@code render} runs: html-to-image copies
 * the styles of HTML elements but not of the paths inside React Flow's SVG, which would export
 * as arrowheads without lines. Also marks the canvas as exporting, so selection rings are left out.
 */
async function withExportStyles<T>(viewport: HTMLElement, render: () => Promise<T>): Promise<T> {
  const paths = Array.from(viewport.querySelectorAll<SVGPathElement>('.react-flow__edge-path'));
  for (const path of paths) {
    const style = getComputedStyle(path);
    path.setAttribute('stroke', style.stroke);
    path.setAttribute('stroke-width', style.strokeWidth);
  }
  const root = viewport.closest('.react-flow');
  root?.classList.add('ub-exporting');
  try {
    return await render();
  } finally {
    root?.classList.remove('ub-exporting');
    for (const path of paths) {
      path.removeAttribute('stroke');
      path.removeAttribute('stroke-width');
    }
  }
}

/**
 * Renders the viewport element as an image file, on the canvas colour, or on nothing when
 * {@code plain} (for paper, #958).
 */
export async function renderImage(viewport: HTMLElement, bounds: Rect, format: ImageFormat, plain = false): Promise<Blob> {
  const { toBlob, toSvg } = await import('html-to-image');
  const frame = exportFrame(bounds);
  const background = plain ? null : getComputedStyle(viewport.closest('.editor') ?? document.documentElement).getPropertyValue('--ub-canvas').trim() || '#ffffff';
  const options = {
    // html-to-image puts an SVG's background on the moved viewport, so it would sit off the
    // network: the SVG gets its own background rectangle instead (svgBlob)
    backgroundColor: format === 'png' && background ? background : undefined,
    width: frame.width,
    height: frame.height,
    style: { width: `${frame.width}px`, height: `${frame.height}px`, transform: frame.transform },
    filter: (node: HTMLElement) => !node.classList?.contains('react-flow__handle'),
    pixelRatio: format === 'png' ? 2 : 1,
  };
  return withExportStyles(viewport, async () => {
    if (format === 'svg') {
      return svgBlob(await toSvg(viewport, options), background);
    }
    const png = await toBlob(viewport, options);
    if (!png) {
      throw new Error('no image');
    }
    return png;
  });
}

/**
 * The SVG in html-to-image's data URL ("data:image/svg+xml;charset=utf-8,<encoded>") as a file,
 * with a rectangle of {@code background} under everything when one is given.
 */
export function svgBlob(dataUrl: string, background: string | null = null): Blob {
  const comma = dataUrl.indexOf(',');
  let svg = decodeURIComponent(dataUrl.slice(comma + 1));
  if (background) {
    const fill = background.replace(/[^#(),.%\w\s-]/g, '');
    svg = svg.replace(/^(<svg[^>]*>)/, `$1<rect width="100%" height="100%" fill="${fill}"/>`);
  }
  return new Blob([svg], { type: 'image/svg+xml' });
}

/** Saves the file through an object URL, freed once the click has started the download. */
export function download(file: Blob, fileName: string) {
  const url = URL.createObjectURL(file);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 0);
}
