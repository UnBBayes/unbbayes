MEBN Learning plug-in for UnBBayes - PREVIEW (release mebn-learning 0.3.0)

This is a preview. It adds Tools > "Learn MTheory from data... (preview)":
choose an MTheory (.ubf), how many individuals to sample and a seed. The
plug-in runs the mebn-learning program, which samples data from the MTheory,
learns an MTheory back from that data and compares the two. When it is done,
the original and the learned MTheory open side by side in the MEBN editor,
where you can query them as usual, and the comparison report opens below.

It also adds Tools > "MEBN Learning...", a window that lists your recent runs.
Its pages for learning from your own data are not built yet.
If the mebn-learning program is missing, the window's Install button gets it
and its Java part from the UnBBayes release on GitHub and checks both. That
needs uv.

Needs:
- UnBBayes 4.50.0 or later, with the MEBN plug-in 1.22.0 or later
  (1.23.1 is recommended).
- The mebn-learning program. Install it with uv or pipx:
    uv tool install "git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.3.0#subdirectory=python/mebn-learning"
    pipx install "git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.3.0#subdirectory=python/mebn-learning"
  The plug-in looks for it in the dialog's setting first, then on the PATH.

Install: unzip this file into the "plugins" folder of UnBBayes, then choose
Plugins > Reload Plugins (or restart UnBBayes).

Known limit: in the MEBN window, and in "mebn-learning compare" with questions
of your own, many strong findings that contradict each other can give a wrong
answer with no error (issue 2926). In the window, very many findings that
agree can also show NaN or zeros instead of an answer. "mebn-learning query" is not affected.

Tutorial: https://unbbayes.org/unbbayes/tutorials/mebn-learning-headless/
Releases: https://github.com/UnBBayes/unbbayes/releases
License: GNU LGPL 3.0 or later.
