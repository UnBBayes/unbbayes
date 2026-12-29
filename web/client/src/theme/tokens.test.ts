// The web editor's colours are the desktop's (issue #897, design web-editor-ux.md D6): this test
// reads CanvasPalette.java and tokens.css and fails when a palette colour differs, or when the
// palette gains a colour that tokens.css does not have.

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { describe, expect, it } from 'vitest';

// Vitest runs from web/client (jsdom gives import.meta.url no file: scheme)
const palettePath = resolve(process.cwd(), '../../src/main/java/unbbayes/draw/CanvasPalette.java');
const tokensPath = resolve(process.cwd(), 'src/theme/tokens.css');

interface Rgba {
  r: number;
  g: number;
  b: number;
  a: number;
}

/** Each Builder call of CanvasPalette and the tokens its arguments become, in order. */
const TOKENS: Record<string, string[]> = {
  canvas: ['canvas'],
  grid: ['grid'],
  surface: ['surface'],
  explanationFill: ['explanation-fill'],
  typeFills: ['decision-fill', 'utility-fill'],
  nodeBorder: ['node-border'],
  text: ['text'],
  mutedText: ['muted'],
  arc: ['arc'],
  accent: ['accent'],
  selectionFill: ['selection'],
  shadow: ['shadow-color'],
  divider: ['divider'],
  interval: ['interval'],
  badges: ['badge-chance', 'badge-decision', 'badge-utility'],
  evidence: ['evidence'],
  tableHeader: ['table-header', 'table-header-text'],
  warning: ['warning', 'warning-fill'],
  outline: ['outline'],
  resident: ['resident', 'resident-fill'],
  input: ['input', 'input-fill'],
  context: ['context', 'context-fill'],
  variable: ['variable', 'variable-fill'],
};

/** Palette colours that the web leaves out: the desktop keeps `bars` for its old look, the web has one bar colour (#3034). */
const LEFT_OUT = ['bars'];

function number(text: string): number {
  return Number(text.trim());
}

/** `0xRRGGBB` or `new Color(r, g, b[, a])`, as in the Builder calls. */
function javaColor(arg: string): Rgba {
  const trimmed = arg.trim();
  const hex = /^0x([0-9a-fA-F]{6})$/.exec(trimmed);
  if (hex) {
    const v = parseInt(hex[1], 16);
    return { r: (v >> 16) & 255, g: (v >> 8) & 255, b: v & 255, a: 1 };
  }
  const color = /^new Color\(([^)]*)\)$/.exec(trimmed);
  if (color) {
    const [r, g, b, a] = color[1].split(',').map(number);
    return { r, g, b, a: a === undefined ? 1 : a / 255 };
  }
  throw new Error(`not a colour: ${arg}`);
}

function splitArgs(args: string): string[] {
  const out: string[] = [];
  let depth = 0;
  let current = '';
  for (const ch of args) {
    if (ch === ',' && depth === 0) {
      out.push(current);
      current = '';
      continue;
    }
    depth += ch === '(' ? 1 : ch === ')' ? -1 : 0;
    current += ch;
  }
  out.push(current);
  return out;
}

/** The Builder calls of LIGHT or DARK: method name to its colours. */
function palette(source: string, name: 'LIGHT' | 'DARK'): Map<string, Rgba[]> {
  const start = source.indexOf(`${name} = new Builder(`);
  const end = source.indexOf('.build();', start);
  expect(start, `${name} in CanvasPalette.java`).toBeGreaterThan(0);
  const chain = source.slice(source.indexOf(')', start) + 1, end);
  const calls = new Map<string, Rgba[]>();
  for (const m of chain.matchAll(/\.(\w+)\(((?:[^()]|\([^()]*\))*)\)/g)) {
    calls.set(m[1], splitArgs(m[2]).map(javaColor));
  }
  return calls;
}

/** `--ub-x: value;` declarations of one CSS block. */
function block(css: string, selector: string): Map<string, string> {
  const start = css.indexOf(`${selector} {`);
  expect(start, `${selector} in tokens.css`).toBeGreaterThanOrEqual(0);
  const body = css.slice(start, css.indexOf('}', start));
  return new Map([...body.matchAll(/--ub-([\w-]+):\s*([^;]+);/g)].map((m) => [m[1], m[2].trim()]));
}

function cssColor(value: string): Rgba {
  const hex = /^#([0-9a-fA-F]{6})$/.exec(value);
  if (hex) {
    const v = parseInt(hex[1], 16);
    return { r: (v >> 16) & 255, g: (v >> 8) & 255, b: v & 255, a: 1 };
  }
  const rgba = /^rgba\(([^)]*)\)$/.exec(value);
  if (rgba) {
    const [r, g, b, a] = rgba[1].split(',').map(number);
    return { r, g, b, a };
  }
  throw new Error(`not a #rrggbb or rgba() colour: ${value}`);
}

const source = readFileSync(palettePath, 'utf8');
const css = readFileSync(tokensPath, 'utf8');

describe.each([
  ['LIGHT', ':root'],
  ['DARK', ":root[data-theme='dark']"],
] as const)('tokens.css matches CanvasPalette.%s', (name, selector) => {
  const calls = palette(source, name);
  const tokens = block(css, selector);

  it('has a token for every palette colour', () => {
    expect([...calls.keys()].sort()).toEqual([...Object.keys(TOKENS), ...LEFT_OUT].sort());
  });

  it.each(Object.entries(TOKENS))('%s', (method, names) => {
    const colours = calls.get(method)!;
    expect(colours).toHaveLength(names.length);
    names.forEach((token, i) => {
      const value = tokens.get(token);
      expect(value, `--ub-${token}`).toBeDefined();
      const actual = cssColor(value!);
      const expected = colours[i];
      expect({ r: actual.r, g: actual.g, b: actual.b }, `--ub-${token}`).toEqual({ r: expected.r, g: expected.g, b: expected.b });
      expect(actual.a, `--ub-${token} alpha`).toBeCloseTo(expected.a, 2);
    });
  });
});

describe('the parsers', () => {
  it('read hex and Color arguments', () => {
    expect(javaColor('0x2563EB')).toEqual({ r: 0x25, g: 0x63, b: 0xeb, a: 1 });
    expect(javaColor('new Color(16, 24, 40, 9)')).toEqual({ r: 16, g: 24, b: 40, a: 9 / 255 });
    expect(javaColor('new Color(0x25, 0x63, 0xEB, 30)').b).toBe(0xeb);
    expect(splitArgs('new Color(1, 2, 3), 0x000000')).toHaveLength(2);
  });
});
