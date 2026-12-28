# Open a model from the gallery

!!! note "Coming in 4.50.0"
    This page describes **File > Open from Gallery...** and **File > Get All Gallery Models...**, new in the next core release (issue #1801).

The gallery lists classic Bayesian networks (Asia, ALARM, CHILD, Hailfinder and more) and, from the first core release after 4.55.0, 16 models from the [BNMA repository](https://bnma.co/bnrepo/). UnBBayes **downloads the model that you choose, on your computer**, checks that the file is the one it expects, and opens it.

- **A classic network** comes from its own source, the bnlearn repository.
- **A model from the BNMA repository** comes as a copy that we converted and checked, from UnBBayes's repository on GitHub. The panel names its authors, their page, the licence and what we changed.

## Open one model

Choose **File > Open from Gallery...**.

![The Open from Gallery dialog, with Brown trout selected](../assets/gallery-desktop/open-from-gallery-en.png#only-light)
![The Open from Gallery dialog, with Brown trout selected](../assets/gallery-desktop/open-from-gallery-en-dark.png#only-dark)

1. Type in the search box to narrow the list, then pick a model. The search looks at the name, the authors, the line on what a model is about and the word *decisions*; accents and capitals make no difference. The panel on the right shows who made it, how to cite it, **where it comes from and its licence**, before anything is downloaded. The mark next to a name is `LGPL` (UnBBayes's own file), `CC BY` (its authors chose this licence), a tick (the source permits redistribution) or a dash (the licence is not stated); the full text is always in the panel.
2. Press **Open**. The dialog shows the download and then opens the network in a new window.

**What is checked.** Every model in the list has a pinned SHA-256: the fingerprint of the file as it was when the gallery was reviewed. If the file at the source is different, UnBBayes **opens nothing** and says so (the source may have changed it, and the gallery has to be re-checked first). Other messages: no network connection, the source did not answer (with **Try again**), a file over the size limit, and a file that cannot be read as a network. Cancel, Esc or the close button stops a download.

## Open a file from any address

Choose **A URL**, type an https address and press **Open**. This file has no pin to check against, so it **opens without a check**; the dialog says so. Use it only for sources you trust.

## Get all gallery models

Choose **File > Get All Gallery Models...** to download every model in one go, for example to work offline.

![The Get All Gallery Models dialog](../assets/gallery-desktop/get-all-en.png#only-light)
![The Get All Gallery Models dialog](../assets/gallery-desktop/get-all-en-dark.png#only-dark)

- Each model is saved in its own folder under `~/.unbbayes/examples/gallery/` (press **Change...** to use another), as `<id>/<id>.net` with a `CREDITS.txt` that records the credit, the source, the licence and the SHA-256.
- Each row shows its state: waiting, downloading, saved, already up to date (the same fingerprint, nothing is downloaded again) or skipped with the reason. A model whose source is down is skipped and the others carry on.
- **Cancel** stops after the current model and keeps what is done. When the run ends, **Open folder** shows the files and **Copy report** copies what was skipped, for a bug report.
