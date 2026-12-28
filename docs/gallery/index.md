# Download a model from the gallery

Take a classic Bayesian network from the gallery and open it in your own UnBBayes. Each download is a UnBBayes `.net` file. Its header credits the model's authors and says where the file comes from. **Source** opens the page where the model is published, with the original publication's file. That file may differ from UnBBayes's own copy, and the entry says so where it does.

A model gets a download button only when we may share its file: UnBBayes's own copy, or a bnlearn copy shared with its author's permission. The evidence for each is on [Gallery models](list.md#which-models-you-can-download). The other models are linked to their sources.

<!-- gallery:downloads -->

## Open a download

- **In your browser, with nothing to install:** **Open in UnBBayes** opens the model in the [web editor](../user-guide/web-editor.md#open-a-gallery-model-or-a-file-on-the-web), after showing its licence and credit.
- **Desktop:** choose **File > Open** and pick the `.net` file. Coming in 4.50.0: **File > Open from Gallery...** will also fetch a model from its source ([Open a model from the gallery](../user-guide/open-from-gallery.md)).
- **Download all:** unzip the archive into your UnBBayes examples folder. Each model has its own folder, with its `.net` file and a `CREDITS.txt` that holds the citation, the source, the licence evidence and the date it was checked.

Every file on this page is built from the gallery catalogue (`tools/gallery/catalogue.py`) when the site is built, and each one is tested: it opens in UnBBayes and gives the same marginals as an independent reference computed with pgmpy.

In Portuguese: [Baixar um modelo da galeria](../pt/galeria-baixar.md).
