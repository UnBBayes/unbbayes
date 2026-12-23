# Try the metaphor plug-ins

!!! warning "Experimental"
    The metaphor plug-ins are experimental: they work, but their windows are old, partly untranslated and
    not polished ([#422](https://github.com/UnBBayes/unbbayes/issues/422)). See [Known issues](#known-issues).

A *metaphor* hides the Bayesian network behind a form. You tick what you observed in a tree of findings, click
one button, and read a list of likely and unlikely answers with an explanation. UnBBayes has two:

- **Medical Metaphor** (`unbbayes.metaphor`), made for diagnosing congenital heart disease: its findings and
  diagnoses come from the network, and each diagnosis has a written description and report;
- **AFIN Metaphor** (`unbbayes.metaphor.afin`), a variant made for a human identification project, which
  works on any network.

In this page a child's findings point to a heart defect, step by step, then the AFIN metaphor reads the
*Asia* network. It takes about five minutes.

*Em português: [Experimentar os plug-ins de metáfora](../pt/metafora.md).
Without the window, from Java code: [The metaphor plug-ins with the API](metaphor-api.md).*

Before you start, [install and run UnBBayes](../get-started/install.md). The AFIN part uses the *Asia* network of
[Your first Bayesian network](../get-started/first-network.md).

<!-- tutorial-test: unbbayes.docs.MetaphorPageTest -->
<!-- MetaphorPageTest (modules/unbbayes.metaphor) checks the diagnoses table and AfinMetaphorPageTest
     (modules/unbbayes.metaphor.afin) the AFIN table, on this page and on docs/pt/metafora.md (#505, #443). -->

!!! success "Checked by a test"
    Every probability on this page is recomputed on each build: the medical metaphor's by
    [`MetaphorPageTest`](../../modules/unbbayes.metaphor/src/test/java/unbbayes/docs/MetaphorPageTest.java), the
    AFIN metaphor's by
    [`AfinMetaphorPageTest`](../../modules/unbbayes.metaphor.afin/src/test/java/unbbayes/docs/AfinMetaphorPageTest.java),
    with the plug-ins' own tree classes. See [Tutorials](index.md) for the others.

## Install the plug-ins

From the [GitHub release](https://github.com/UnBBayes/unbbayes/releases), download
`unbbayes.metaphor-<version>-dist.zip` and `unbbayes.metaphor.afin-<version>-dist.zip` and unzip them into the
`plugins/` folder of your UnBBayes folder. Start UnBBayes again (`unbbayes.sh`, or `unbbayes.bat` on Windows):
the **Tools** menu now has **Medical Metaphor** and **AFIN Metaphor**. Each plug-in works on its own.

For Java projects, Medical Metaphor is also on Maven Central, as `org.unbbayes:unbbayes.metaphor` (from 1.3.0;
see the module's `README.txt` for the dependency).

### Find the plug-ins

Open the **Tools** menu: **Medical Metaphor** and **AFIN Metaphor** each have their own icon. Since Medical Metaphor and AFIN Metaphor 1.3.0, the icons are SVG drawings: they stay sharp at any display scale and follow the light or dark theme.

![The Tools menu with Medical Metaphor and AFIN Metaphor and their icons](../assets/tutorials/metaphor/light/00-menu.png#only-light)
![The Tools menu with Medical Metaphor and AFIN Metaphor and their icons](../assets/tutorials/metaphor/dark/00-menu.png#only-dark)

## The network

The medical metaphor's example is `examples/bn/net/Cardio7Final4.net`, in your UnBBayes folder. It is in
Portuguese, as the medical metaphor's window is. It has 31 *findings*, things a doctor observes, each with the
states *Sim* (yes) and *Não* (no), grouped in a tree: complementary exams (X-ray, ECG), clinical history and
physical exam. And it has 8 *diagnoses*, congenital heart defects, each with a description and, for each
finding that supports or rules it out, a sentence of the report.

The findings are the network's nodes of type *description*, the diagnoses its nodes of type *explanation*
(see the node's **Explanation** properties in the editor). Any network with such nodes works in the medical
metaphor.

## 1. Open the network

1. Choose **Tools > Medical Metaphor**. The **Metaphor** window opens.
2. Click its first toolbar button (an open folder) and open `examples/bn/net/Cardio7Final4.net`.

The tab **Entrada de evidencias** (finding entry) shows the tree of findings, all open. Each finding has a
check box per state.

![The Metaphor window: the tree of findings of Cardio7Final4.net, with Síndrome de Down and its states Sim and Não](../assets/tutorials/metaphor/light/01-findings.png#only-light)
![The Metaphor window: the tree of findings of Cardio7Final4.net, with Síndrome de Down and its states Sim and Não](../assets/tutorials/metaphor/dark/01-findings.png#only-dark)

## 2. Enter a finding

The child has Down syndrome. Under **História Clinica > Outras Doenças Associadas > Síndrome de Down**, click
**Sim**. It gets a green check, and the other state, **Não**, a red cross: the finding is *yes*.

![Síndrome de Down: Sim checked green, Não crossed red](../assets/tutorials/metaphor/light/02-down.png#only-light)
![Síndrome de Down: Sim checked green, Não crossed red](../assets/tutorials/metaphor/dark/02-down.png#only-dark)

A left click marks a state *yes* (and the others *no*); a right click marks it *no* only; a second click
clears it. Findings you don't click stay unknown.

## 3. Read the diagnoses

Click the third toolbar button. The tab **Laudo** (report) opens with two lists: on top **Prováveis
Diagnósticos**, the states of each diagnosis with a probability of 50 % or more, and below **Diagnósticos Não
Prováveis**, the others.

![The Laudo tab: Defeito do Septo Atrioventricular Sim 30.01% among the unlikely diagnoses](../assets/tutorials/metaphor/light/03-report-down.png#only-light)
![The Laudo tab: Defeito do Septo Atrioventricular Sim 30.01% among the unlikely diagnoses](../assets/tutorials/metaphor/dark/03-report-down.png#only-dark)

Down syndrome alone raises *Defeito do Septo Atrioventricular* (atrioventricular septal defect) from 0.01 % to
30.01 %, still unlikely. The table below has every diagnosis; clicking the button with nothing checked gives
the first column.

## 4. Add a second finding

Click the tab **Entrada de evidencias** again. Under **Exames Complementares > ECG > ECG com padrão de
hemibloqueio anterior esquerdo** (ECG with a left anterior hemiblock), click **Sim**.

![The ECG finding checked Sim, next to the other ECG findings](../assets/tutorials/metaphor/light/04-ecg.png#only-light)
![The ECG finding checked Sim, next to the other ECG findings](../assets/tutorials/metaphor/dark/04-ecg.png#only-dark)

Click the third toolbar button again. *Defeito do Septo Atrioventricular* is now likely: **Sim 95.00%**.

| Diagnosis | In English | No findings | Down syndrome | Down syndrome and ECG |
|---|---|---|---|---|
| Defeito do Septo Atrioventricular | Atrioventricular septal defect | 0.01 % | 30.01 % | **95.00 %** |
| Comunicação Interatrial | Atrial septal defect | 0.01 % | 0.01 % | 0.01 % |
| Comunicação Interventricular | Ventricular septal defect | 0.01 % | 0.01 % | 0.01 % |
| Persistência do Canal Arterial | Patent ductus arteriosus | 0.01 % | 0.01 % | 0.01 % |
| Tetralogia de Fallot | Tetralogy of Fallot | 0.02 % | 0.02 % | 0.02 % |
| Estenose Aórtica | Aortic stenosis | 0.01 % | 0.01 % | 0.01 % |
| Coarctação da Aorta | Coarctation of the aorta | 0.03 % | 0.03 % | 0.03 % |
| Estenose Pulmonar | Pulmonary stenosis | 30.00 % | 30.00 % | 30.00 % |

The numbers are the probability of the diagnosis's first state, its *yes* (named *Sim*, or *Estado 0* for three
of them, [#541](https://github.com/UnBBayes/unbbayes/issues/541)). The network was written as an expert
system: the diagnoses are children of the findings, and their tables say how much each combination of findings
supports them, so a diagnosis without its findings stays near zero.

## 5. Read the report

In **Prováveis Diagnósticos**, click **Sim 95.00%** under *Defeito do Septo Atrioventricular*. The right side
shows its report, **Laudo**: the sentences written for the findings that trigger, are essential to, or
complement this diagnosis, among them the two you entered. The tab **Descrição do Diagnóstico** has the
description of the defect.

![The report of Defeito do Septo Atrioventricular: Frase Trigger, Frase Essencial with the ECG finding, Frase Complementar with Síndrome de Down](../assets/tutorials/metaphor/light/05-report-ecg.png#only-light)
![The report of Defeito do Septo Atrioventricular: Frase Trigger, Frase Essencial with the ECG finding, Frase Complementar with Síndrome de Down](../assets/tutorials/metaphor/dark/05-report-ecg.png#only-dark)

In an unlikely diagnosis, the report is titled **Por que não?** (why not?) and lists the findings that rule it
out. The second toolbar button, meant to save, does nothing yet.

## 6. The AFIN metaphor

The AFIN metaphor shows *every* variable of a network in the tree, and lists every variable with its most
probable state. Its window follows the UnBBayes language.

1. Choose **Tools > AFIN Metaphor** and open `examples/bn/net/asia.net` with its first toolbar button (the
   folder).
2. In **Finding entry**, click **yes** under **Positive X-ray?** and **yes** under **Dyspnoea?**.
3. Click the second toolbar button, **Obtains the result**.

![The AFIN Report tab: Highest probability values, Has lung cancer yes 62.13%](../assets/tutorials/metaphor/light/06-afin.png#only-light)
![The AFIN Report tab: Highest probability values, Has lung cancer yes 62.13%](../assets/tutorials/metaphor/dark/06-afin.png#only-dark)

**Highest probability values** lists, for each variable, the states with 50 % or more:

| Variable | Most probable state | Probability |
|---|---|---|
| Positive X-ray? | yes | 100.00 % |
| Has bronchitis | yes | 68.19 % |
| Dyspnoea? | yes | 100.00 % |
| Visit to Asia? | no | 98.60 % |
| Smoker? | yes | 78.56 % |
| Has lung cancer | yes | **62.13 %** |
| Has tuberculosis | no | 88.61 % |
| Tuberculosis or cancer | yes | 72.87 % |

These are the probabilities the editor gives for the same two findings. A positive X-ray with shortness of
breath makes lung cancer likely; bronchitis, the other cause of dyspnoea, also goes up.

The AFIN metaphor was made for `HumanIdentification_eng.net` (in the source code's `examples/bn/net/`), which
guesses an individual's sex and age from features of the skull. That network doesn't work in it yet
([#541](https://github.com/UnBBayes/unbbayes/issues/541)).

## Known issues

- [#539](https://github.com/UnBBayes/unbbayes/issues/539): the Medical Metaphor window is in Portuguese in every
  language, its status line is in English in every language, and its toolbar buttons have no tooltips.
- [#541](https://github.com/UnBBayes/unbbayes/issues/541): in `Cardio7Final4.net` three diagnoses call their
  *yes* state *Estado 0*; `HumanIdentification_eng.net` shows no check boxes in the AFIN metaphor.

## Next steps

- [The metaphor plug-ins with the API](metaphor-api.md): the same findings and diagnoses from Java code.
- [Your first Bayesian network](../get-started/first-network.md): the *Asia* network in the editor.
