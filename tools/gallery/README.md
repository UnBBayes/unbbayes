# Gallery importer (issue #1317)

This tool converts bnlearn networks into gallery files with provenance. The models are listed and their licences discussed in [docs/gallery/list.md](../../docs/gallery/list.md) (#1316).

| File | What it is |
|---|---|
| `catalogue.py` | the importable bnlearn models: download URL, pinned SHA-256, citation, DOI, size, licence evidence |
| `import_bnlearn.py` | the importer: download, check, convert through the UnBBayes MCP server, write `gallery.yaml` |
| `crosscheck_huji.py` | compares a bnlearn copy with the HUJI repository's original file, table row by table row (#1894); results in docs/gallery/list.md |
| `downloads.py` | the gallery's downloads (#1799): each downloadable model's `.net` file with the credit in its header, `CREDITS.txt`, the "download all" archive, and the entries of the gallery page; the MkDocs hook `tools/mkdocs/gallery_downloads.py` runs it on every docs build |
| `make_reference_marginals.py` | writes the reference marginals computed with pgmpy (on bnlearn's BIF copies; each fixture records the pgmpy version and the BIF file's SHA-256), which the tests check against; run it with `uv run` (`--own` writes the references for UnBBayes's own Asia and ALARM, whose numbers aren't bnlearn's) |
| `catalogue_bnma.py` | the published models from the BNMA repository (#4141): the 16 that we copy, with authors, pinned SHA-256 and licence, and the 5 that we only link, with the reason |
| `import_bnma.py` | their importer: Netica file in, `.net` file with the licence notice out, `examples/gallery/bnma/` |
| `netica_answers.py` | calculates their answers from the original files without UnBBayes; the core's `BnmaGalleryTest` compares |
| `tests/` | unit tests and hand calculations (no network, no Java), and end-to-end tests (opt-in) |

## Use

The importer is standard-library Python 3.8+ and needs Java 21. It talks to the UnBBayes MCP server jar, which it finds in `$UNBBAYES_MCP_JAR` or `mcp/target/unbbayes-mcp.jar`.

```bash
python3 -I tools/gallery/import_bnlearn.py asia alarm child   # or --all
```

For each model it writes into `tools/gallery/out/` (not committed):

- `<id>.net`, laid out by the MCP server's `layout_network` (causes above effects, no two nodes overlapping in the editor or as compiled cards): bnlearn's files have no positions, and without it every node was saved at (0, 0) (#2467);
- `<id>.net.provenance.json`, where every table has `source: literature` and the model's DOI or citation;
- `gallery.yaml`, which records:
  - the title and the file's hash;
  - the source URL and the download hash;
  - the date retrieved;
  - the citation;
  - the licence evidence;
  - `ship: false`.

Five networks are shipped (`catalogue.SHIPPED`, #1894): Sachs, CHILD, Insurance, Hailfinder and Win95pts. bnlearn's author permitted redistribution of the network files (permission from M. Scutari by email, 14 Dec 2026). They are imported into `examples/gallery/bnlearn/` and committed:

```bash
python3 -I tools/gallery/import_bnlearn.py --shipped --out examples/gallery/bnlearn
```

Each entry of that folder's `gallery.yaml` carries `ship: true`, the permission, and an `attribution` block: the bnlearn file, the HUJI page its parameters come from (none for CHILD, which isn't in HUJI, or Sachs, re-learned from its paper's data), the paper, and the HUJI cross-check result. The other models stay linked and are imported into a local folder only.

The importer refuses:

- any URL that isn't https on www.bnlearn.com;
- downloads over 4 MB, or over 64 MB once unpacked;
- any file whose hash differs from the one pinned in the catalogue.

Files are parsed by the core. Nothing in them is executed.

## Models from the BNMA repository

```bash
python3 -I tools/gallery/import_bnma.py                              # downloads the 16 files, or:
python3 -I tools/gallery/import_bnma.py --originals <folder>         # with <number>.dne in it
uv run tools/gallery/netica_answers.py --originals <folder>          # the expected answers
```

These models are other people's work under CC BY 3.0. The licence ends with the first mistake in its notice, so the import stops, and leaves no copy behind, if:

- the title, authors, page, licence with its version and link, our changes, or the words on warranty and endorsement are missing, in the file or in `gallery.yaml`;
- the original isn't the file whose checksum is in the catalogue;
- the copy has an e-mail address or a phone number;
- the conversion lost something that the notice has no words for;
- the saved file doesn't give back the same tables.

**To add a model:** it needs an entry in `catalogue_bnma.py`, and Rommel's yes. The rules for copying or linking are the Uber TL's rulings on #4141. **If an author asks,** take the model or the name out.

## Tests

```bash
python3 -I -m unittest discover -s tools/gallery/tests                          # unit tests
UNBBAYES_GALLERY_E2E=1 python3 -I -m unittest discover -s tools/gallery/tests   # plus end-to-end
```

The end-to-end tests download Asia, ALARM and CHILD and check three things:

- **Provenance:** every table has its provenance.
- **Layout:** every imported node has its own position (`unbbayes.io.BundledGalleryLayoutTest` checks that the bundled files have no overlapping nodes or cards).
- **Round trip:** import → save `.net` → reopen gives the same structure, tables and provenance, and the tables equal those of the bnlearn file opened directly.
- **Beliefs:** the marginals, with and without evidence, match the reference marginals computed with pgmpy within 1e-5. Cancer is checked too, opened straight from its pinned download; it's never imported.

bnlearn's pages publish no marginals, so the reference is pgmpy running exact inference on the BIF copy of each network. That makes it an independent parser and an independent algorithm. `make_reference_marginals.py` explains this further. `tests/test_hand_calculation.py` checks the Asia and Cancer fixtures against sums worked out by hand and against brute-force enumeration of the joint distribution. Their tables are typed in from the papers, so the chain is: hand = pgmpy = UnBBayes.
