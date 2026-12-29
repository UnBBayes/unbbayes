UnBBayes
========

This folder is UnBBayes with its own Java: there is nothing to install.

Open it
-------
macOS:   open UnBBayes.app (first time: see "First open" below).
Linux:   run UnBBayes/bin/UnBBayes.
Windows: run UnBBayes\UnBBayes.exe.

First open
----------
The app is not signed yet, so macOS and Windows stop it the first time and you allow it once.

macOS 15 and later:
1. Double-click UnBBayes.app. macOS says "UnBBayes" Not Opened. Choose Done, not Move to Trash.
2. Choose the Apple menu, System Settings, Privacy & Security, and scroll down to Security. Next to
   the line about UnBBayes, choose Open Anyway. The button is there for about an hour after step 1;
   if it is gone, repeat step 1.
3. macOS asks Open "UnBBayes"? Choose Open Anyway. Take care: the highlighted button is
   Move to Trash, which deletes the app.
4. Confirm with Touch ID or an administrator's password.

macOS 14 and earlier: right-click UnBBayes.app, choose Open, then Open again.

Windows: if "Windows protected your PC" appears, choose More info, then Run anyway.

Examples
--------
Choose File > Open Example..., or click one in the middle of the window while nothing is open. An example opens as a
copy, and Save asks where to keep it. The files are in the examples folder, inside the app on macOS (see below).

Plug-ins
--------
The plug-ins that come with the app are in its plugins folder. On macOS the plugins and examples folders are
inside the app: in Finder, right-click UnBBayes.app, choose Show Package Contents, then Contents, then app. The app's own folder is read-only by design: put plug-ins of your own
in ~/.unbbayes/plugins (created the first time UnBBayes starts). A plug-in there with the same id as a bundled one is not loaded.

The license is LICENSE.txt. Help and downloads:
https://unbbayes.org
