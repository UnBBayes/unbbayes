# Downloads

UnBBayes releases are on **[GitHub Releases](https://github.com/UnBBayes/unbbayes/releases)**.
The older files from the [SourceForge files area](https://sourceforge.net/projects/unbbayes/files/),
from the 2002 API to the 2023 snapshots, are mirrored there too, with the same names and contents, as
*legacy* releases. SourceForge stays online as a read-only archive.

## The current release

Each product (the desktop app, the plug-ins, the web editor, the MCP server) has its own releases. The
[download page](https://unbbayes.org/download/#products) links the current release of each. Don't use GitHub's "latest release": it is whichever
product shipped last, which may not be the one you want (#1107). The current core release has the core zip,
the plug-in zips and a `SHA256SUMS.txt`. The desktop app with its own Java has four archives, one per system: see [The desktop app with its own Java](desktop-app.md). [Install and run](install.md) explains what is in the classic zip and how to
start it. The last release published on SourceForge was core 4.22.18 (March 2020); it is in the legacy list below.

Plug-ins are separate zips. Each plug-in page says which one to use, for example
[Installing the MEBN plug-in](../wiki/installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md).

## Check a download

Each release has a `SHA256SUMS.txt` with the SHA-256 of every file. Check a file against it, or compute one and compare:

=== "Linux"

    ```sh
    sha256sum unbbayes-<version>.zip
    ```

=== "macOS"

    ```sh
    shasum -a 256 unbbayes-<version>.zip
    ```

=== "Windows"

    ```bat
    certutil -hashfile unbbayes-<version>.zip SHA256
    ```

The legacy files were checked against the MD5, SHA-1 and SHA-256 that SourceForge publishes before they were uploaded to GitHub; each legacy release's notes also list SourceForge's MD5 and SHA-1.

## Older releases (from SourceForge)

The legacy releases are tagged `legacy/<product>-<version>`: `legacy/core-<version>`, `legacy/plugin-<name>-<version>`,
`legacy/framework-<version>`, `legacy/api-<version>`, so they never mix with the `vX.Y.Z` tags of current releases.
Each is a pre-release whose title starts with "(legacy)", so none of them is ever shown as the latest release.
A few small plug-ins that were uploaded on the same day share one `legacy/plugins-<date>` release.
README and release-note files from each SourceForge folder are attached to the newest release of that folder.

### Core (UnBBayes Plugin Framework)

| Release | Files | Date | SourceForge folder |
|---|---|---|---|
| [core-4.22.18](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.22.18) | `unbbayes-4.22.18-dist.zip`, `README.txt` | 2020-03-21 | [Core/4.22.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.22.X/) |
| [core-4.21.18](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.21.18) | `unbbayes-4.21.18-dist.zip` | 2016-02-19 | [Core/4.21.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.21.X/) |
| [core-4.21.15](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.21.15) | `unbbayes-4.21.15-dist.zip` | 2015-08-22 | [Core/4.21.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.21.X/) |
| [core-4.18.10](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.18.10) | `unbbayes-4.18.10-dist.zip` | 2014-09-18 | [Core/4.18.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.18.X/) |
| [core-4.17.8](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.17.8) | `unbbayes-4.17.8-dist.zip` | 2014-02-07 | [Core/4.17.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.17.X/) |
| [core-4.10.5](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.10.5) | `unbbayes-4.10.5.zip` | 2013-05-29 | [Core/4.10.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.10.X/) |
| [core-4.11.4](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.11.4) | `unbbayes-4.11.4-dist.zip` | 2011-11-10 | [Core/4.11.4](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.11.4/) |
| [core-4.10.4](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.10.4) | `unbbayes-4.10.4.zip` | 2011-06-16 | [Core/4.10.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.10.X/) |
| [core-4.9.3](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.9.3) | `unbbayes-4.9.3.zip` | 2011-06-14 | [Core/4.9.3](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.9.3/) |
| [core-4.0.0](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.0.0) | `unbbayes-4.0.0.zip` | 2010-03-23 | [Core/4.0.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.0.0/) |

### Core snapshots (unofficial)

| Release | Files | Date | SourceForge folder |
|---|---|---|---|
| [core-4.22.19-snapshot-20230607](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.22.19-snapshot-20230607) | `unbbayes-4.22.19-SNAPSHOT-20230607-dist.zip` | 2023-06-07 | [Core/SNAPSHOTS](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/SNAPSHOTS/) |
| [core-4.22.19-snapshot-20230206](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/core-4.22.19-snapshot-20230206) | `unbbayes-4.22.19-SNAPSHOT-20230206-dist.zip` | 2023-02-06 | [Core/SNAPSHOTS](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/SNAPSHOTS/) |

### Plug-ins

| Release | Files | Date | SourceForge folder |
|---|---|---|---|
| [plugin-sbn-0.1.1-snapshot-20230828](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-sbn-0.1.1-snapshot-20230828) | `unbbayes.prs.sbn.plugin-0.1.1-SNAPSHOT-dist.zip`, `unbbayes.prs.sbn.cli-0.1.1-SNAPSHOT-jar-with-dependencies.jar` | 2023-08-28 | [Plugins/Probabilistic Networks/SBN/unofficial versions/0.1.1-SNAPSHOT-20230828/CLI](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/SBN/unofficial%20versions/0.1.1-SNAPSHOT-20230828/CLI/), [Plugins/Probabilistic Networks/SBN/unofficial versions/0.1.1-SNAPSHOT-20230828/plugin](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/SBN/unofficial%20versions/0.1.1-SNAPSHOT-20230828/plugin/) |
| [plugins-docs](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugins-docs) | `VehicleIDPO_Tutorial_120304_v7.pdf`, `PR-OWL_2_Tutorial_Patient_Diagnosis.pdf`, `UnBBayesMonteCarloSamplingTutorial.pdf`, `UnBBayesMonteCarloSamplingTutorial.odt` | 2019-05-21 | [Plugins/Probabilistic Networks/MEBN/PR-OWL2](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/), [Plugins/Simulation/Monte Carlo](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Simulation/Monte%20Carlo/) |
| [plugin-medg-0.0.1](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-medg-0.0.1) | `unbbayes.prs.medg-0.0.1-dist.zip` | 2018-11-29 | [Plugins/Probabilistic Networks/MEDG/0.X.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEDG/0.X.X/) |
| [plugin-prowl2-1.2.7](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-prowl2-1.2.7) | `unbbayes.gui.mebn.ontology.protege-1.2.7-dist.zip` | 2018-08-17 | [Plugins/Probabilistic Networks/MEBN/PR-OWL2/1.2.X/unofficial_versions](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/1.2.X/unofficial_versions/) |
| [plugins-2017-08-25](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugins-2017-08-25) | `unbbayes.prs.bn.inference.extension.NoisyMax-0.1.1-dist.zip`, `unbbayes.prs.bn.inference.extension.NoisyMax-0.0.1-dist.zip`, `unbbayes.prs.mebn.ssbn.noisymax-0.0.1-dist.zip` | 2017-08-25 | [Plugins/ICI/0.0.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/ICI/0.0.X/), [Plugins/ICI/0.1.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/ICI/0.1.X/), [Plugins/Inference/MEBN](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Inference/MEBN/) |
| [plugin-mebn-1.18.14](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-mebn-1.18.14) | `unbbayes.prs.mebn-1.18.14-dist.zip`, `simpleSoftEvidence.doc` | 2017-04-14 | [Plugins/Probabilistic Networks/MEBN/1.18.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.18.X/) |
| [plugin-umpst-1.1.1](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-umpst-1.1.1) | `unbbayes.model.umpst-1.1.1-dist.zip` | 2016-10-09 | [Plugins/Modelling/UMPST/1.1.1](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Modelling/UMPST/1.1.1/) |
| [plugin-prowl2-1.2.5](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-prowl2-1.2.5) | `unbbayes.gui.mebn.ontology.protege-1.2.5-dist.zip` | 2016-03-18 | [Plugins/Probabilistic Networks/MEBN/PR-OWL2/1.2.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/1.2.X/) |
| [plugin-mebn-1.14.13](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-mebn-1.14.13) | `unbbayes.prs.mebn-1.14.13-dist.zip`, `Tutorial_MEBN_SimpleVehicleID.pdf` | 2016-02-16 | [Plugins/Probabilistic Networks/MEBN/1.14.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.14.X/) |
| [plugin-learning-1.2.2](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-learning-1.2.2) | `unbbayes.learning-1.2.2-dist.zip` | 2016-01-07 | [Plugins/Learning/1.2.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Learning/1.2.X/) |
| [plugin-learning-1.2.1](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-learning-1.2.1) | `unbbayes.learning-1.2.1-dist.zip` | 2016-01-07 | [Plugins/Learning/1.2.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Learning/1.2.X/) |
| [plugin-prowl2-1.1.4-alpha](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-prowl2-1.1.4-alpha) | `unbbayes.gui.mebn.ontology.protege-1.1.4-ALPHA.zip` | 2015-06-28 | [Plugins/Probabilistic Networks/MEBN/PR-OWL2/1.1.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/1.1.X/) |
| [plugins-2014-09-18](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugins-2014-09-18) | `unbbayes.prs.oobn-1.3.2-dist.zip`, `unbbayes.prs.msbn-1.1.1-dist.zip` | 2014-09-18 | [Plugins/Probabilistic Networks/MSBN/1.1.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MSBN/1.1.X/), [Plugins/Probabilistic Networks/OOBN/1.3.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/OOBN/1.3.X/) |
| [plugin-umpst-1.0.1](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-umpst-1.0.1) | `unbbayes.model.umpst-1.0.1-dist.zip` | 2014-09-17 | [Plugins/Modelling/UMPST/1.0.1](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Modelling/UMPST/1.0.1/) |
| [plugin-prowl2-1.1.3-alpha](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-prowl2-1.1.3-alpha) | `unbbayes.gui.mebn.ontology.protege-1.1.3-ALPHA.zip` | 2014-03-01 | [Plugins/Probabilistic Networks/MEBN/PR-OWL2/1.1.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/1.1.X/) |
| [plugin-mebn-1.13.11](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-mebn-1.13.11) | `unbbayes.prs.mebn-1.13.11-dist.zip` | 2014-02-20 | [Plugins/Probabilistic Networks/MEBN/1.13.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.13.X/) |
| [plugin-umpst-1.0.0](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-umpst-1.0.0) | `unbbayes.model.umpst-1.0.0-dist.zip` | 2013-10-17 | [Plugins/Modelling/UMPST/1.0.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Modelling/UMPST/1.0.0/) |
| [plugin-mln-1.0.0](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-mln-1.0.0) | `unbbayes.prs.mln-1.0.0-dist.zip` | 2013-10-15 | [Plugins/Probabilistic Networks/MLN/1.0.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MLN/1.0.0/) |
| [plugin-prm-0.1.1-alpha](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-prm-0.1.1-alpha) | `unbbayes.prs.prm-0.1.1-ALPHA.zip` | 2012-01-03 | [Plugins/Probabilistic Networks/PRM/0.1.1-ALPHA](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/PRM/0.1.1-ALPHA/) |
| [plugin-prowl2-1.1.1-alpha](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-prowl2-1.1.1-alpha) | `unbbayes.gui.mebn.ontology.protege-1.1.1-ALPHA.zip` | 2011-11-10 | [Plugins/Probabilistic Networks/MEBN/PR-OWL2/1.1.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/PR-OWL2/1.1.X/) |
| [plugin-mebn-1.13.10](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-mebn-1.13.10) | `unbbayes.prs.mebn-1.13.10-dist.zip` | 2011-11-10 | [Plugins/Probabilistic Networks/MEBN/1.13.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.13.X/) |
| [plugin-mebn-1.11.9](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugin-mebn-1.11.9) | `unbbayes.prs.mebn-1.11.9.zip` | 2011-06-16 | [Plugins/Probabilistic Networks/MEBN/1.11.9](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.11.9/) |
| [plugins-2010-03-23](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/plugins-2010-03-23) | `unbbayes.prs.mebn-1.4.0.zip`, `unbbayes.prs.oobn-1.3.0.zip`, `unbbayes.oobn.resources.ja-1.1.0.zip`, `unbbayes.prs.msbn-1.1.0.zip`, `unbbayes.learning-1.1.1.zip`, `unbbayes.learning.incrementalLearning-1.2.0.zip`, `unbbayes.simulation.montecarlo.sampling-1.1.0.zip`, `unbbayes.simulation.likelihoodweighting.inference-1.1.0.zip`, `unbbayes.simulation.sampling.GibbsSampling-1.1.0.zip`, `unbbayes.metaphor-1.1.0.zip`, `unbbayes.metaphor.afin-1.2.0.zip`, `unbbayes.datamining-1.1.0.zip` | 2010-03-23 | [Plugins/Data Mining/1.1.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Data%20Mining/1.1.0/), [Plugins/Learning/1.1.1](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Learning/1.1.1/), [Plugins/Learning/Incremental/1.2.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Learning/Incremental/1.2.0/), [Plugins/Metaphor/Afin/1.2.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Metaphor/Afin/1.2.0/), [Plugins/Metaphor/Medical/1.1.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Metaphor/Medical/1.1.0/), [Plugins/Probabilistic Networks/MEBN/1.4.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MEBN/1.4.0/), [Plugins/Probabilistic Networks/MSBN/1.1.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/MSBN/1.1.X/), [Plugins/Probabilistic Networks/OOBN/1.3.X](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/OOBN/1.3.X/), [Plugins/Probabilistic Networks/OOBN/Resources/Japanese/1.1.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks/OOBN/Resources/Japanese/1.1.0/), [Plugins/Simulation/Gibbs/1.1.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Simulation/Gibbs/1.1.0/), [Plugins/Simulation/Likelihood Weighting/1.1.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Simulation/Likelihood%20Weighting/1.1.0/), [Plugins/Simulation/Monte Carlo/1.1.0](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Simulation/Monte%20Carlo/1.1.0/) |

### UnBBayes Framework 2.x and 3.x (before the plug-in framework)

| Release | Files | Date | SourceForge folder |
|---|---|---|---|
| [framework-3.52.7-beta](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/framework-3.52.7-beta) | `unbbayes-3.52.7-BETA.zip` | 2009-09-11 | [UnBBayes Framework/3.52.7-BETA](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Framework/3.52.7-BETA/) |
| [framework-3.27.9-beta](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/framework-3.27.9-beta) | `unbbayes-3.27.9-BETA.zip` | 2009-01-12 | [UnBBayes Framework/3.27.9-BETA](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Framework/3.27.9-BETA/) |
| [framework-3.8.3-beta](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/framework-3.8.3-beta) | `unbbayes-3.8.3-BETA.zip` | 2008-07-31 | [UnBBayes Framework/3.8.3-BETA](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Framework/3.8.3-BETA/) |
| [framework-3.3.29-beta](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/framework-3.3.29-beta) | `unbbayes-3.3.29-BETA.zip`, `UnBBayesEvaluationForm.rtf` | 2008-05-20 | [UnBBayes Framework/3.4.29-BETA](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Framework/3.4.29-BETA/) |
| [framework-3.0.1-alpha](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/framework-3.0.1-alpha) | `unbbayes-3.0.1-ALPHA-dist.zip`, `UnBBayesEvaluationForm.odt` | 2008-02-29 | [UnBBayes Framework/3.0.1-ALPHA](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Framework/3.0.1-ALPHA/) |
| [framework-2.1](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/framework-2.1) | `UnBBayes.zip` | 2005-04-25 | [UnBBayes Framework/2.1](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Framework/2.1/) |

### UnBBayes API

| Release | Files | Date | SourceForge folder |
|---|---|---|---|
| [api-2.2](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/api-2.2) | `unbbayes2.jar` | 2006-01-28 | [UnBBayes API/2.2](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20API/2.2/) |
| [api-2.1](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/api-2.1) | `unbbayes.jar` | 2005-04-25 | [UnBBayes API/2.1](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20API/2.1/) |
| [api-2002-03-29](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/api-2002-03-29) | `unbbayes.zip` | 2002-03-30 | [UnBBayes API/290302](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20API/290302/) |

### Other tools and files

| Release | Files | Date | SourceForge folder |
|---|---|---|---|
| [misc-jpf-1.5](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/misc-jpf-1.5) | `jpf-1.5.jar`, `jpf-1.5-older-20210409.jar` | 2021-04-16 | [misc](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/misc/), [misc/older](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/misc/older/) |
| [examples-prowl2](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/examples-prowl2) | `FraudInPublicProcurement.owl`, `FraudInPublicProcurement.ubf` | 2014-08-16 | [examples/PR-OWL2](https://sourceforge.net/projects/unbbayes/files/examples/PR-OWL2/) |
| [sourceforge-oldfiles](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/sourceforge-oldfiles) | `UnBBayes.jar` | 2005-04-25 | [OldFiles](https://sourceforge.net/projects/unbbayes/files/OldFiles/) |
| [metaphor-1.1](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/metaphor-1.1) | `Metaphor.zip` | 2004-08-04 | [Metaphor/1.1](https://sourceforge.net/projects/unbbayes/files/Metaphor/1.1/) |
| [unbminer-1.0](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/unbminer-1.0) | `UnBMiner.exe`, `UnBMiner.zip` | 2003-10-23 | [UnBMiner/1.0](https://sourceforge.net/projects/unbbayes/files/UnBMiner/1.0/) |
| [metaphor-1.0](https://github.com/UnBBayes/unbbayes/releases/tag/legacy/metaphor-1.0) | `Metafora.zip` | 2003-08-06 | [Metaphor/1.0](https://sourceforge.net/projects/unbbayes/files/Metaphor/1.0/) |

## How the releases were made

The SourceForge files were downloaded and checked on 2026-12-04 ([issue #190](https://github.com/UnBBayes/unbbayes/issues/190), part of [#187](https://github.com/UnBBayes/unbbayes/issues/187)):

- Each file was downloaded from SourceForge, checked against SourceForge's checksums and uploaded unchanged.
  Spaces in file names became `_`, and a few README files got a prefix so that names in one release do not clash.
- Each release's notes list its files with the SourceForge link, original date and SHA-256.
- Release tags point at the imported SVN tag when one matches the release
  (`legacy/framework-3.52.7-beta`, `legacy/framework-3.3.29-beta`, `legacy/plugin-mebn-1.18.14`; see [SVN branches and tags in Git](../project/svn-history.md)).
  The others are annotated tags on the `main` commit with the latest SVN revision at or before the file date.
  They approximate the source of the build; SVN did not record those releases.

## SourceForge mirror

The [SourceForge files area](https://sourceforge.net/projects/unbbayes/files/) has the same files in the original folder tree
(`UnBBayes Plugin Framework/Core`, `.../Plugins`, `UnBBayes Framework`, `UnBBayes API`, ...).
It is read-only. Use it if GitHub is not reachable, or to find a file by its old path.
New releases are planned on GitHub only ([#187](https://github.com/UnBBayes/unbbayes/issues/187)).
