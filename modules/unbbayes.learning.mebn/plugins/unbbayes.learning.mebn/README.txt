MEBN Learning plug-in for UnBBayes - PREVIEW (release mebn-learning 0.3.0)

This is a preview. It adds Tools > "MEBN Learning...", a window with two ways to learn:

- From your own data: choose a folder of tables. The window shows how they
  link, learns an MTheory from them, and says how well it predicts. You can
  change it, ask it about a row and open it in the MEBN editor.
- Check the learner: choose an MTheory you know (.ubf). The program samples
  data from it, learns an MTheory back from that data alone, and the window
  shows what came back and how close the answers are.

If the mebn-learning program is missing, the window's Install button gets it
and its Java part from the UnBBayes release on GitHub and checks both. That
needs uv.

Needs:
- UnBBayes 4.50.0 or later, with the MEBN plug-in 1.22.0 or later
  (1.23.1 is recommended).
- The mebn-learning program. Install it with uv or pipx:
    uv tool install "git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.3.0#subdirectory=python/mebn-learning"
    pipx install "git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.3.0#subdirectory=python/mebn-learning"
  The plug-in first uses the one that its Install button got, then looks on
  the PATH.

Install: unzip this file into the "plugins" folder of UnBBayes, then choose
Plugins > Reload Plugins (or restart UnBBayes).

Known limit: in the MEBN window, and in "mebn-learning compare" with questions
of your own, many strong findings that contradict each other can give a wrong
answer with no error (issue 2926). In the window, very many findings that
agree can also show NaN or zeros instead of an answer. "mebn-learning query" is not affected.

Tutorial: https://unbbayes.org/unbbayes/tutorials/mebn-learning-headless/
Releases: https://github.com/UnBBayes/unbbayes/releases
License: GNU LGPL 3.0 or later.
