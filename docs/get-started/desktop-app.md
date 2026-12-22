# The desktop app with its own Java

This is UnBBayes as one zip per system, with Java inside: unzip it, open it, nothing else to install.
If you would rather use your own Java, [Install and run](install.md) has the classic zip.

*Em português: [O aplicativo de desktop, com Java incluído](../pt/aplicativo-desktop.md).*

## Which archive to take

Each release of the desktop app has four archives. Take the one for your system:

| System | Archive | Open this |
|---|---|---|
| macOS, Apple silicon (M1 and later) | `unbbayes-<version>-macos-aarch64.zip` | `UnBBayes.app` |
| macOS, Intel | `unbbayes-<version>-macos-x64.zip` | `UnBBayes.app` |
| Linux, 64-bit | `unbbayes-<version>-linux-x64.zip` | `UnBBayes/bin/UnBBayes` |
| Windows, 64-bit | `unbbayes-<version>-windows-x64.zip` | `UnBBayes\UnBBayes.exe` |

Each zip is between 130 and 150 MiB (the build refuses a zip over 150 MiB). The exact size and the SHA-256 of each
archive are on the release page, in its `SHA256SUMS.txt`, next to the archives: the numbers are made when
the release is built, so they are not copied here. [Downloads](downloads.md) says how to find the current
release and how to check a file.

Not sure which Mac you have? Choose the Apple menu, then **About This Mac**: a chip named M1, M2 or later
is Apple silicon; a line that says Intel is Intel.

## Check the download

Compare the SHA-256 of the zip with its line in `SHA256SUMS.txt`:

=== "macOS and Linux"

    ```sh
    shasum -a 256 -c SHA256SUMS.txt --ignore-missing
    ```

=== "Windows"

    ```bat
    certutil -hashfile unbbayes-<version>-windows-x64.zip SHA256
    ```

## Open it the first time

Unzip the archive anywhere you can write to. The app is **not signed yet**, so macOS and Windows ask once
before they open it. This is expected; it does not mean the file is damaged.

=== "macOS"

    1. In Finder, right-click `UnBBayes.app` and choose **Open**, then **Open** again in the dialog.
    2. If the dialog has no **Open** button (macOS 15 and later), try to open the app once, then choose the
       Apple menu, **System Settings**, **Privacy & Security**, scroll to **Security** and choose
       **Open Anyway** next to UnBBayes. Confirm with your password.
    3. From then on, double-click it as usual.

    The program files and the plug-ins are inside the app: right-click `UnBBayes.app`, choose
    **Show Package Contents**, then **Contents**, then **app**.

=== "Windows"

    1. Double-click `UnBBayes\UnBBayes.exe`.
    2. If a blue "Windows protected your PC" window appears, choose **More info**, then **Run anyway**.
    3. From then on, it opens without asking.

=== "Linux"

    1. Run `UnBBayes/bin/UnBBayes` from a terminal or your file manager.
    2. If it says permission denied, run `chmod +x UnBBayes/bin/UnBBayes` once.

The window that opens is the one described in [Install and run](install.md#3-start-unbbayes); continue with
[Your first Bayesian network](first-network.md).

## Where plug-ins go

The plug-ins that come with the app, the same sixteen supported ones as in the release notes, are in the
app's own `plugins` folder. That folder is read-only on purpose. To add a plug-in of your own, unzip it into
**`~/.unbbayes/plugins`** (your home folder; UnBBayes creates the folder the first time it starts), so that
`~/.unbbayes/plugins/<plug-in>/plugin.xml` exists, then restart UnBBayes or choose **Plugins > Reload Plugins**.
A plug-in there with the same id as one that comes with the app is not loaded: UnBBayes says so and keeps the
bundled one. [Plug-ins: overview](../developer/plugins.md#how-unbbayes-finds-them) has the details.

## Updating

There is no automatic update. A new version is a new download: get its zip, open it, and delete the old
folder. Your plug-ins in `~/.unbbayes/plugins` stay where they are.
