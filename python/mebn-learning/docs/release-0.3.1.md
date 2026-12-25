# mebn-learning 0.3.1: the release page

**0.3.1 corrects one piece of advice of 0.3.0.** Nothing else in the program or the window changed.

A link's columns only connect two tables, so they aren't learned. If one of them matters, you add a copy of it under another name.
The window and `import-report.md` of 0.3.0 said to add it to the table that has the link, such as Flight. It belongs in the table
that the link points at, such as Weather. In Flight, the learner can take the hour of the other flights with the same weather for
the flight's own.

**If you added a copy to the table that has the link,** take it out there, add one to the table that the link points at, and learn
again. If you didn't add a copy, your results stay as they are.

[own-data.md](own-data.md#keys-and-links) has the whole advice, with where to put the copy in its table.

## What ships

The same files as in 0.3.0, with the new version: the package `mebn-learning` 0.3.1 as a wheel, the Java bridge jar
`mebn-learning-bridge-0.3.1.jar`, and the preview plug-in `unbbayes.learning.mebn-0.3.1-dist.zip`. Each has its `.sha256`. They need
what 0.3.0 needs: UnBBayes 4.50.0 or later, the MEBN plug-in 1.24.0 or later, uv 0.13 or later, and Java 21 for the command line.

## Install, or update from 0.3.0 or 0.2.0

**If a run was stopped in 0.3.0, finish it there before you update.** 0.3.1 can't go on with it, so it would have to start again.
Finished runs stay as they are.

- **In UnBBayes:** delete the folder `unbbayes.learning.mebn-0.3.0` (or `-0.2.0`) from `plugins`, unzip the new one there and start
  UnBBayes. Choose Tools > "MEBN Learning...". The window installs the program, or offers to update yours.
- **For the command line:** add `--force` to the first line if you have an older version.

```bash
uv tool install https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.3.1/mebn_learning-0.3.1-py3-none-any.whl
mebn-learning --version
mebn-learning setup-java
```

Everything else is on [0.3.0's release page](release-0.3.0.md): what is in it, where to start, its known limits and how it was tried.
What was tried again with the packages of 0.3.1 is on [#4008](https://github.com/UnBBayes/unbbayes/issues/4008).
