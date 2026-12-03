<!-- Imported from the UnBBayes SourceForge wiki by tools/wiki-import/import_wiki.py (issue #145).
     Re-running the importer overwrites this file: record lasting corrections in
     tools/wiki-import/fixes.json. -->
> **Source:** [Running UnBBayes in debug mode](https://sourceforge.net/p/unbbayes/wiki/Running%20UnBBayes%20in%20debug%20mode/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2021-05-24  
> **Copied:** 2026-12-03  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

# Running UnBBayes in debug mode

Sometimes, it is useful to start UnBBayes in the console (command line), preferably in **debug mode**, so that error messages can be printed to the console and analyzed later for debugging.

The following procedure can be used to start UnBBayes in debug mode and to redirect all the console outputs to a text file (so that it can be opened later). 
This procedure assumes that you are using UnBBayes version 4.22.18.

1. Open your console/shell.
2. Go to your UnBBayes' installation folder.
3. Start UnBBayes with the following command: "`java -jar unbbayes-4.22.18.jar -d > "log.txt" 2>&1`" (**-d** enables debug mode, and the other arguments will force the console output to be written to "*log.txt*").
4. Perform any operation in UnBBayes until you find some error.
5. Close UnBBayes and check the content of the "*log.txt*". You can also send this file to our [discussion forum](https://sourceforge.net/p/unbbayes/discussion/) for help.
