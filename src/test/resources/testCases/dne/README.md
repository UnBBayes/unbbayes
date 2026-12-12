# .dne fixtures (issue #83)

Used by `src/test/java/unbbayes/io/DneRoundTripTest.java`.

## Threat_Assessment.dne

- Source: a copy of `release-examples/bn/dne/Threat_Assessment.dne`, a release example of this
  repository (present at least since d19362b, 2021). Its header says it was "created by ChangK
  at GMU using Netica 3.25 on Oct 05, 2009".
- Why this file: it is written by Netica itself, so it checks that UnBBayes reads real Netica
  output. Its `belief` lines are the marginals Netica computed (no findings), which the test
  compares with the marginals UnBBayes computes.
- License: distributed with UnBBayes (GMU/UnB) as a release example, under the repository's
  license (LGPL, see `LICENSE.txt`). The file is unchanged (same bytes).
- Not used: the example nets of the Netica documentation and the Norsys net library. Their
  license for inclusion in an LGPL repository was not established, and www.norsys.com could not
  be reached from the environment where the tests were written.

## oil-wildcatter.dne

- Hand-written for UnBBayes (not created by Netica), following the Netica `.dne` syntax: the oil
  wildcatter influence diagram of `../id/oil-wildcatter.net`, without its explanation.
- Repro of issue #85 (UnBBayes could not load or save influence diagrams in `.dne`).
- Syntax check (#85): compared, outside this repository, with three influence diagrams saved by
  Netica and published on GitHub (the Netica 5.12 tutorial examples "03 - Umbrella.dne" and
  "04 - Car Buyer Neapolitan.dne", written by Netica 5.02, and `inst/sampleNets/CostOfTesting.dne`
  of the RNetica package). They write decision nodes as `kind = DECISION; discrete = TRUE;`
  (newer files add `chance = DETERMIN;`, and a solved network a `functable` of state names: the
  policy), and utility nodes as `kind = UTILITY; discrete = FALSE; [measure = RATIO;] chance =
  DETERMIN; parents = (...); functable = ...;` with one number per configuration of the parents,
  the last parent varying fastest, nested or not. This file uses that syntax; it was not opened in
  Netica itself (www.norsys.com and its documentation could not be reached). Those files are not
  copied here (their license was not established).
- License: written for this repository, under its license (LGPL).

## asia-saved-before-111.dne, oil-wildcatter-saved-before-111.dne, Threat_Assessment-saved-before-111.dne (issue #111)

- Source: `../asia.net`, `oil-wildcatter.dne` and `Threat_Assessment.dne`, loaded and saved as `.dne`
  by `DneIO` as of #85 (PR #90), before #111 changed the escapes and the charset of strings.
- Why: files whose strings have no quote, backslash, line break or non-ASCII character must be
  written byte for byte as before.
- License: generated from fixtures of this repository, under its license (LGPL).

## netica-strings.dne (issue #111)

- Hand-written for UnBBayes (not created by Netica), following the string syntax of files saved by
  Netica: `\"`, `\\`, `\n`, a backslash at the end of a line to continue a string on the next line
  (whose indentation is not part of the string), `\|` to end that indentation, and `\XX` (two
  uppercase hexadecimal digits) for the Windows-1252 code of a non-ASCII character. It also has
  quoted strings equal to keywords (`"node"`, `"}"`) and a network-level `title` and `comment`.
- Syntax check (#111): compared, outside this repository, with about 90 `.dne` files saved by
  Netica 1.06 to 7.01 and published on GitHub (fetched from raw.githubusercontent.com, e.g. the
  Netica 5.12 example nets in `i-Gamma/BN_Mapping` and the sample nets of RNetica). They continue
  long `comment` and `title` strings with a backslash at the end of the line, use `\|`, and one
  (Netica 3.25, "Bouncing.dne") writes `\A0` and `\92` for a no-break space and a right single
  quotation mark. None has a raw non-ASCII byte or a `\\`. Those files are not copied here (their
  license was not established).
- Used by `src/test/java/unbbayes/io/DneStringEscapeTest.java`, also with CRLF line breaks and
  with raw UTF-8 and Windows-1252 bytes.
- License: written for this repository, under its license (LGPL).

## netica-user-block.dne (issue #113)

- Hand-written for UnBBayes (not created by Netica): nodes with a `user U1 { ... };` block of
  user-defined fields, one before the `title` and `visual` of the node (where Netica 6 writes it),
  one before the `parents`. A field value has a quoted `}` and a continued line.
- Syntax check (#113): compared, outside this repository, with two files saved by Netica 6.05
  and 6.06 and published on GitHub ("Derm" networks of `minhvoio/baymin` and
  `voracity/x-cat-summer`), which have
  `user U1 { X_CBN_info = "..."; };` after `belief` and before `visual`. Those files are not copied
  here (their license was not established).
- Used by `src/test/java/unbbayes/io/DneConstructsTest.java`, also with CRLF line breaks.
- License: written for this repository, under its license (LGPL).

## netica-statetitles.dne (issue #113)

- Hand-written for UnBBayes (not created by Netica): nodes with both `states` and `statetitles`,
  as Netica writes them (`statetitles` right after `states`, an empty entry for a state without a
  title), and a deterministic node whose `functable` names states by their identifiers.
- Syntax check (#113): compared, outside this repository, with files saved by Netica 2.17 to 6.09
  and published on GitHub (e.g. networks of `minhvoio/baymin` and `bsrthyle/RepositoryForBBNPaper`
  and sample nets of RNetica), which write e.g. `statetitles = ("visited", "not visited");` and
  `statetitles = (, , , , "UseIrrigationAndFertilizerApplication", , );`. Those files are not
  copied here (their license was not established).
- Used by `src/test/java/unbbayes/io/DneConstructsTest.java`, also with CRLF line breaks.
- License: written for this repository, under its license (LGPL).

## netica-time-delay.dne (issue #113)

- Hand-written for UnBBayes (not created by Netica): a dynamic ("time delay") network, in which
  each node is its own parent through a link delayed by one time step (`delays = ((1), ...);`, one
  entry per parent), and a delayed parent is declared after its child.
- Syntax check (#113): compared, outside this repository, with the "Bouncing" example of Netica
  (saved by Netica 3.25 and 5.04, published on GitHub in `i-Gamma/BN_Mapping`), whose node `x` has
  `parents = (x, v);` and `delays = ((1), (1));`, `v` being declared after `x`. Those files are
  not copied here (their license was not established).
- UnBBayes has no dynamic networks: the test checks that the load fails with a message naming
  the construct.
- Used by `src/test/java/unbbayes/io/DneConstructsTest.java`, also with CRLF line breaks.
- License: written for this repository, under its license (LGPL).

## netica-param.dne (issue #113)

- Hand-written for UnBBayes (not created by Netica): a network fragment whose only parent is a
  `param` block (a disconnected input node: states, `kind = DISCONNECTED`, no table), referenced
  in `parents` and named in `inputs`.
- Syntax check (#113): compared, outside this repository, with the sample nets of RNetica
  (`ralmond/RNetica`, `inst/sampleNets`): "ReadingTask", "SpeakingTask" and "WritingTask" (Netica
  6.09) have this syntax; "Easy3EM", "Medium3EM" and "Hard3EM" (saved by Netica in 2006, version
  not stated, with CR line breaks) have
  `param Param1 { discrete = TRUE; states = (High, Medium, Low); };` (tested inline). Those
  files are not copied here (their license was not established).
- UnBBayes cannot represent a node without a table: the test checks that the load fails with a
  message naming the construct.
- Used by `src/test/java/unbbayes/io/DneConstructsTest.java`, also with CRLF line breaks.
- License: written for this repository, under its license (LGPL).

## netica-title-node.dne

- Hand-written for UnBBayes (not created by Netica): two chance nodes and a Netica *title node*
  (`kind = CONSTANT; discrete = FALSE;`, no `states`), written as Netica writes the title and
  copyright boxes of `examples/bn/dne/coma.dne` and `Pathfinder.dne`.
- Repro of issue #621 (a network with a title node opened, but could not be saved in any format).
  Used by `src/test/java/unbbayes/io/DneTitleNodeTest.java`.
