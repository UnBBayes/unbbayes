# Documentation screenshots

Screenshots in the docs are made from the code, not by hand, so they can be redone whenever the GUI
changes (issue #411). A *scenario* is a small Java program that starts UnBBayes, does a tutorial's steps
through the same GUI paths a reader uses (buttons, the evidence tree), and paints the main window into a
PNG after each step. The window paints itself, so no screen capture is involved: nothing else on the
desktop shows up, and it works while you use the computer.

```sh
tools/docs-screenshots/capture.sh FirstNetworkTutorial examples/bn/net/asia.net docs/assets/tutorials/first-network
tools/docs-screenshots/capture.sh FirstNetworkTutorial examples/bn/net/asia.net docs/assets/tutorials/first-network-pt pt
```

Each run writes `light/` and `dark/` folders. Pages show the one that matches the reader's theme:

```markdown
![Alt text](../assets/tutorials/first-network/light/01-open.png#only-light)
![Alt text](../assets/tutorials/first-network/dark/01-open.png#only-dark)
```

- `Shots.java`: start UnBBayes at a fixed window size, open a network, paint the window at 2x.
- `FirstNetworkTutorial.java`: the scenario for "Your first Bayesian network".
- `capture.sh`: builds the core, runs a scenario in both themes (English or Portuguese interface), and
  compresses the PNGs with `pngquant` if it is installed (`brew install pngquant`).

On Linux without a display, run it under `xvfb-run -a`. To add a tutorial, copy `FirstNetworkTutorial.java`,
change the steps, and check each image against the page before committing.
