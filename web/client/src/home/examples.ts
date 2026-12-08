// The examples on the home page (#904): the repository's own example files, read in when one is
// opened (each is its own small chunk) and imported like a file the user chose.

export interface Example {
  id: 'asia' | 'sprinkler' | 'oil' | 'alarm';
  fileName: string;
  nodes: number;
  /** Loads the file's text. */
  load: () => Promise<string>;
}

const files = import.meta.glob(['../../../../examples/bn/net/{asia,alarm,oil-wildcatter}.net', '../../../../examples/bn/xml-bif/WetGrass.xml'], {
  query: '?raw',
  import: 'default',
}) as Record<string, () => Promise<string>>;

/**
 * The loader of one example file. A file missing from the build (examples/bn not in the build
 * context) fails only when that example is opened, never while the page loads (#942 review).
 */
export function file(name: string, found: Record<string, () => Promise<string>> = files): () => Promise<string> {
  const key = Object.keys(found).find((k) => k.endsWith(`/${name}`));
  return key ? found[key] : () => Promise.reject(new Error(`no example ${name} in this build`));
}

export const EXAMPLES: Example[] = [
  { id: 'asia', fileName: 'asia.net', nodes: 8, load: file('asia.net') },
  { id: 'sprinkler', fileName: 'WetGrass.xml', nodes: 4, load: file('WetGrass.xml') },
  { id: 'oil', fileName: 'oil-wildcatter.net', nodes: 6, load: file('oil-wildcatter.net') },
  { id: 'alarm', fileName: 'alarm.net', nodes: 37, load: file('alarm.net') },
];
