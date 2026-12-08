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

function file(name: string): () => Promise<string> {
  const key = Object.keys(files).find((k) => k.endsWith(`/${name}`));
  if (!key) {
    throw new Error(`no example ${name}`);
  }
  return files[key];
}

export const EXAMPLES: Example[] = [
  { id: 'asia', fileName: 'asia.net', nodes: 8, load: file('asia.net') },
  { id: 'sprinkler', fileName: 'WetGrass.xml', nodes: 4, load: file('WetGrass.xml') },
  { id: 'oil', fileName: 'oil-wildcatter.net', nodes: 6, load: file('oil-wildcatter.net') },
  { id: 'alarm', fileName: 'alarm.net', nodes: 37, load: file('alarm.net') },
];
