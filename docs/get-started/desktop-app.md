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

Each zip is up to 150 MiB (the build refuses a larger one). The exact size and the SHA-256 of each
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

Unzip the archive anywhere you can write to. The app is **not signed yet**, so macOS and Windows stop it
the first time and you have to allow it once. This is expected; it does not mean the file is damaged.

=== "macOS"

    On macOS 15 and later (the pictures are from macOS 27):

    1. Double-click `UnBBayes.app`. macOS says **"UnBBayes" Not Opened**. Choose **Done**, not **Move to Trash**.

        ![The macOS message "UnBBayes" Not Opened, with the buttons Move to Trash and Done](../assets/desktop-first-open/macos-1-not-opened.png)

    2. Choose the Apple menu, **System Settings**, **Privacy & Security**, and scroll down to **Security**. Next to
       *"UnBBayes" was blocked to protect your Mac*, choose **Open Anyway**. The button is there for about an hour
       after step 1; if it is gone, repeat step 1.

        ![The Security section of Privacy & Security, with the Open Anyway button next to the UnBBayes line](../assets/desktop-first-open/macos-2-privacy-security.png)

    3. macOS asks **Open "UnBBayes"?** Choose **Open Anyway**. Take care: the highlighted button is
       **Move to Trash**, which deletes the app instead of opening it.

        ![The macOS question Open "UnBBayes"?, with Move to Trash highlighted above Open Anyway and Done](../assets/desktop-first-open/macos-3-open-anyway.png)

    4. Confirm with Touch ID, or choose **Use Password...** and type an administrator's name and password.

        ![The macOS request for Touch ID or an administrator's password, with the buttons Use Password and Cancel](../assets/desktop-first-open/macos-4-touch-id.png)

    From then on, double-click it as usual.

    On macOS 14 and earlier there is a shorter way: right-click `UnBBayes.app`, choose **Open**, then **Open** again
    in the dialog. Apple
    [removed it in macOS 15](https://developer.apple.com/news/?id=saqachfa).

    The program files, the plug-ins and the examples are inside the app: right-click `UnBBayes.app`, choose
    **Show Package Contents**, then **Contents**, then **app**.

=== "Windows"

    1. Double-click `UnBBayes\UnBBayes.exe`.
    2. If a blue "Windows protected your PC" window appears, choose **More info**, then **Run anyway**.
    3. From then on, it opens without asking.

=== "Linux"

    1. Run `UnBBayes/bin/UnBBayes` from a terminal or your file manager.
    2. If it says permission denied, run `chmod +x UnBBayes/bin/UnBBayes` once.

The window that opens is the one described in [Install and run](install.md#3-start-unbbayes).

## Open an example

The app comes with its examples. While nothing is open, click one in the middle of the window; **All examples...**
there, or **File > Open Example...** at any time, shows them all, those of the plug-ins included. An example opens as a
copy, and **Save** asks where to keep it.

![The main window with no network open: start a new network, open one, or try Chest clinic, Oil wildcatter or Car buyer](../assets/open-example/1-start-en-light.png#only-light)
![The main window with no network open: start a new network, open one, or try Chest clinic, Oil wildcatter or Car buyer](../assets/open-example/1-start-en-dark.png#only-dark)

Choose *Chest clinic* and continue with [Your first Bayesian network](first-network.md).

## Where plug-ins go

The plug-ins that come with the app, the supported ones named in the release notes, are in the
app's own `plugins` folder. That folder is read-only on purpose. To add a plug-in of your own, unzip it into
**`~/.unbbayes/plugins`** (your home folder; UnBBayes creates the folder the first time it starts), so that
`~/.unbbayes/plugins/<plug-in>/plugin.xml` exists, then restart UnBBayes or choose **Plugins > Reload Plugins**.
A plug-in there with the same id as one that comes with the app is not loaded: UnBBayes says so and keeps the
bundled one. [Plug-ins: overview](../developer/plugins.md#how-unbbayes-finds-them) has the details.

## Updating

There is no automatic update. A new version is a new download: get its zip, open it, and delete the old
folder. Your plug-ins in `~/.unbbayes/plugins` stay where they are.
