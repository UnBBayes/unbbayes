<!-- Imported from the UnBBayes SourceForge wiki by tools/wiki-import/import_wiki.py (issue #145).
     Re-running the importer overwrites this file: record lasting corrections in
     tools/wiki-import/fixes.json. -->
> **Source:** [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials](https://sourceforge.net/p/unbbayes/wiki/Installation%20Instruction%20of%20UnBBayes-MEBN%20plug-in%20and%20links%20to%20tutorials/) on the UnBBayes SourceForge wiki  
> **Last edited on SourceForge:** 2025-05-27  
> **Copied:** 2026-12-03  
> **Licence:** see [the wiki index](README.md#licence).
<!-- end of import header -->

**Contents**

- [Installation Instruction of UnBBayes-MEBN plug-in](#installation-instruction-of-unbbayes-mebn-plug-in)
  - [1. Download and install UnBBayes core](#1-download-and-install-unbbayes-core)
  - [2. Download UnBBayes-MEBN plug-in](#2-download-unbbayes-mebn-plug-in)
  - [3. Install UnBBayes-MEBN plug-in](#3-install-unbbayes-mebn-plug-in)
    - [[Optional] Also install the UnBBayes-PR-OWL2 plug-in to support PR-OWL version 2](#optional-also-install-the-unbbayes-pr-owl2-plug-in-to-support-pr-owl-version-2)
  - [4. Running UnBBayes (with UnBBayes-MEBN plug-in)](#4-running-unbbayes-with-unbbayes-mebn-plug-in)
    - [Tutorial of UnBBayes-MEBN plug-in](#tutorial-of-unbbayes-mebn-plug-in)
      - [[Optional] Tutorial of UnBBayes-PR-OWL2 plug-in](#optional-tutorial-of-unbbayes-pr-owl2-plug-in)

# Installation Instruction of UnBBayes-MEBN plug-in

This document will help you in downloading and installing UnBBayes (core) and UnBBayes-MEBN plug-in (a plug-in for Multi-Entity Bayesian Network).

## 1. Download and install UnBBayes core

1.1. Simply go to the UnBBayes' project page (<http://sourceforge.net/projects/unbbayes/>) and press the
“Download" button to download the UnBBayes core. 

1.2. Extract (unzip) the downloaded file (unbbayes-\<VERSION\>-dist.zip) to some directory in your 
computer. We suggest you to have full (read/write) permissions in the directory. Make sure there is a directory called
“plugins” in your UnBBayes installation folder, because plug-ins will be installed there.


## 2. Download UnBBayes-MEBN plug-in

2.1. Go to UnBBayes' project page (<http://sourceforge.net/projects/unbbayes/>), press “Files”, and then 
choose “UnBBayes Plugin Framework”, then “Plugins”, then "Probabilistic Networks" and then "MEBN." 

A direct link to this page is: <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/>.

2.2. Choose a folder with the newest version (largest version number). For instance, this wiki assumes you are going to install version 1.18.14 of UnBBayes-MEBN plug-in, therefore, click the "1.18.X" folder.

A direct link to the folder is: <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.18.X/>

2.3. Choose the zip file with the newest version (largest version number). For instance, this wiki assumes you are going to install "unbbayes.prs.mebn-1.18.14-dist.zip." Your download should start in few seconds.

A direct link to the file is: <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.18.X/unbbayes.prs.mebn-1.18.14-dist.zip/download>.

## 3. Install UnBBayes-MEBN plug-in

3.1. Extract the zip file (unbbayes.prs.mebn-1.18.14-dist.zip) to the "plugins" folder in your UnBBayes installation folder. Two folders will be created after extracting the zip file: "unbbayes.io.mebn.UbfIO" and "unbbayes.prs.mebn-1.18.14."

At this point, your "plugins" folder should contain the following folders:

* unbbayes.core
* unbbayes.io.DneIO
* unbbayes.io.mebn.UbfIO
* unbbayes.io.NetIO
* unbbayes.io.XMLBIFIO
* unbbayes.prs.mebn-1.18.14

### \[Optional\] Also install the UnBBayes-PR-OWL2 plug-in to support PR-OWL version 2

**Optionally**, you may also want to install the *PR-OWL 2 plug-in*, which adds support for the version 2 of [Probabilistic Web Ontology Language](http://pr-owl.org/). This plug-in depends on the UnBBayes-MEBN plug-in, so you'll need to install both UnBBayes-MEBN and PR-OWL 2 plug-in to use them.
The PR-OWL 2 plug-in is available in the following link, and the same steps you followed for downloading and installing the MEBN plug-in can be also used for downloading and installing the PR-OWL 2 plug-in.
<https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/1.2.X/unofficial_versions/>

If you install the PR-OWL 2 plug-in, then your "plugins" folder should contain the following sub-folders:

* unbbayes.core
* unbbayes.io.DneIO
* unbbayes.io.mebn.UbfIO
* unbbayes.io.NetIO
* unbbayes.io.XMLBIFIO
* unbbayes.prs.mebn-1.18.14
* unbbayes.gui.mebn.ontology.protege-1.2.7
* unbbayes.io.mebn.UbfIO2


## 4. Running UnBBayes (with UnBBayes-MEBN plug-in)

We suggest you to run UnBBayes by executing (double-clicking) the "unbbayes.bat" file (in Windows), or by executing the "unbbayes.sh" file in UNIX-like systems (e.g. Linux, Mac from Terminal). These files are placed in your UnBBayes' installation folder, near the main jar file.  On a Mac, you can open from Terminal by using ctrl-click, choosing “Open with…" and browsing to find “Terminal” (usually in the Applications > Utilities folder).

Most systems allow you to execute a Java application simply by double-clicking a jar file, so you may simply double-click the "unbbayes-\<VERSION\>.jar" file (situated in your UnBBayes installation folder). However, if you execute UnBBayes in this way, your Java virtual machine -- by default -- may not reserve enough memory to run some advanced features of UnBBayes-MEBN, so we suggest you to execute the bat or sh file instead.

Once the UnBBayes window shows up, you can go to the menu bar and choose "File > New > MEBN" to start a new MEBN project.

### Tutorial of UnBBayes-MEBN plug-in

A tutorial on how to use the UnBBayes-MEBN plug-in can be found at <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.14.X/Tutorial_MEBN_SimpleVehicleID.pdf/download>.

A tutorial on how to use UnBBayes-MEBN for models with time recursion (those similar to Dynamic Bayesian Networks) can be found at [Dynamic recursive models in UnBBayes-MEBN](dynamic-recursive-models-in-unbbayes-mebn.md)

#### \[Optional\] Tutorial of UnBBayes-PR-OWL2 plug-in 

Similarly, tutorials on how to use the PR-OWL 2 plug-in can also be found in the following links:

* <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/PR-OWL_2_Tutorial_Patient_Diagnosis.pdf/download>
* <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/VehicleIDPO%20Tutorial_120304_v7.pdf/download>
