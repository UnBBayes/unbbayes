# The Mac download: a disk image

**Status:** In review · **Issue:** [#3903](https://github.com/UnBBayes/unbbayes/issues/3903) · **Updated:** 2026-12-24

## Problem

The Mac app is a zip today. It unpacks in the Downloads folder, and nothing tells people to move the app to Applications. So it stays in Downloads.

**The user and the job:** somebody who has downloaded UnBBayes for the first time and wants to start it like any other app.

## Goals and non-goals

- **Goals:** a double click opens one window that shows what to do without words. The logo is on the app, on the disk image and in the window. It works in light and dark, in English and Portuguese.
- **Non-goals:** signing and notarizing, the Windows installer ([#3904](https://github.com/UnBBayes/unbbayes/issues/3904)), updates from inside the app.

## Design

### The window

![The window on a light and on a dark Mac](../assets/design/mac-disk-image/window.png)

*A drawing, not a screenshot. The Applications folder is Apple's own icon in the real window. Left: a light Mac. Right: a dark one.*

![The real window on macOS 26, light and dark](../assets/design/mac-disk-image/real-window.png)

*The real window, built and photographed on GitHub's Mac with macOS 26, light and dark. Not a Retina display.*

- On the left is the app, on the right the Applications folder, and an arrow between them. At the bottom is the curve of the UnBBayes logo.
- **There are no words in the picture,** so one picture serves every language. Finder writes the two names below the icons.
- **Nothing else is in the window.** With a third file, `jpackage` makes the icons smaller and the window taller. The licence is already inside the app, with the examples and plug-ins. The Mac download has no `README.txt` any more: its words are on the download page and in the guide, where people read them before they need them.
- The window's title and the disk's name are *UnBBayes*.

### Light and dark

**One light picture serves both.** `jpackage` takes a single background for a disk image; only its `.pkg` installer has a second one for dark ([Oracle](https://docs.oracle.com/en/java/javase/21/jpackage/override-jpackage-resources.html)). Finder can't switch the picture either: it shows a window with a picture as if the Mac were light, with black names ([the author of DropDMG, 2020](https://forum.c-command.com/t/dark-light-mode-support/13260)). That is a forum answer and not Apple's documentation, so it is checked on a dark Mac before the release.

### The icons

![The icon of the app and of the disk image, on light and dark](../assets/design/mac-disk-image/icons.png)

| Icon | What it is | Where it shows |
|---|---|---|
| **The app** | The logo on a white rounded square | In the window, in Applications, in the Dock |
| **The disk image** | The logo on a drive | On the desktop and in Finder's side bar, while the disk image is open |

**Why the app's icon changes.** Today it is the round logo alone. Since macOS 26, an app icon that isn't a rounded square is put on a grey one by the system ([9to5Mac](https://9to5mac.com/2025/08/08/macos-tahoe-fix-gray-box-icons/)). With a square of our own, it looks as we drew it. Windows, Linux, the web and the site keep the round logo.

![UnBBayes in Applications and in the Dock on macOS 26](../assets/design/mac-disk-image/real-applications.png)

*The real icon on macOS 26, in Applications and in the Dock: no grey square around it.*

**While UnBBayes runs,** the program itself puts the round logo in the Dock (`UnBBayesFrame.setTaskbarIcon`). In the packaged Mac app it must leave the Dock alone, or the icon changes shape at the start. That is a change in the core, [#3917](https://github.com/UnBBayes/unbbayes/issues/3917), for Core 4.53.0. The desktop app is planned on a published 4.52 core, so **until the app is built on 4.53.0, the icon may change shape at the start.** That doesn't hold the disk image.

## What exists and what is planned

| Today or planned | Here |
|---|---|
| Zip for the Mac, two builds (arm64, x64) | Becomes two disk images: `unbbayes-<version>-macos-aarch64.dmg` and `unbbayes-<version>-macos-x64.dmg`. The zips go only after the disk images were tried from a real download on both kinds of Mac |
| `LICENSE.txt` beside the app | Already in the app's folder, from the core's zip |
| `README.txt` beside the app | Not in the Mac download. In the Windows and Linux zips it stays, without its lines about macOS |
| UnBBayes' icon on the app ([#2904](https://github.com/UnBBayes/unbbayes/issues/2904)) | New shape on the Mac only; Windows and Linux stay |
| The icon that the running program puts in the Dock ([#1271](https://github.com/UnBBayes/unbbayes/issues/1271)) | Not in the packaged Mac app: [#3917](https://github.com/UnBBayes/unbbayes/issues/3917), Core 4.53.0 |
| First-open steps for an unsigned app ([#2911](https://github.com/UnBBayes/unbbayes/issues/2911), [#1786](https://github.com/UnBBayes/unbbayes/issues/1786)) | On the download page and in the guide, right beside the download. Not in the window: it can't hold a link, and the steps change with each macOS |
| The guide of the desktop app (PR [#2516](https://github.com/UnBBayes/unbbayes/pull/2516), open) | Says to unzip. It needs the steps under *Words*, in English and Portuguese |
| Smoke test ([#1784](https://github.com/UnBBayes/unbbayes/issues/1784)) | Runs on the app in the open disk image and on a copy outside it |
| Size check ([#1785](https://github.com/UnBBayes/unbbayes/issues/1785)) | Reads only zips today. It has to take a disk image too, with the same limit |
| Release workflow ([#1118](https://github.com/UnBBayes/unbbayes/issues/1118)) and `SHA256SUMS.txt` | Collect only zips today. They have to take the disk images too |
| Plug-ins in `~/.unbbayes/plugins`, settings in the user's folder | Untouched by a new version |
| Plug-in manager ([#1788](https://github.com/UnBBayes/unbbayes/issues/1788)) | Nothing here stands in its way |
| Editions ([#1787](https://github.com/UnBBayes/unbbayes/issues/1787)) | The same window. `jpackage` finds the pictures by the app's name, so each edition needs files with its own name |
| Signing ([#1168](https://github.com/UnBBayes/unbbayes/issues/1168)) | The same window; the first-open steps then go. That plan ends with a zip and has to change to the disk image |
| Windows and Linux | Unchanged here; the Windows installer is [#3904](https://github.com/UnBBayes/unbbayes/issues/3904) |

## Words for the guide and the download page

| English | Português |
|---|---|
| Open the file you downloaded. A window opens. | Abra o arquivo que você baixou. Uma janela se abre. |
| Drag UnBBayes onto the Applications folder. | Arraste o UnBBayes para a pasta Applications (Aplicativos). |
| If macOS asks about an older version, choose **Replace**. Your plug-ins and settings stay. Quit UnBBayes first if it is open. | Se o macOS perguntar sobre uma versão mais antiga, escolha **Substituir**. Seus plug-ins e configurações são mantidos. Se o UnBBayes estiver aberto, encerre-o antes. |
| Close the window and eject the UnBBayes disk. You can delete the downloaded file. | Feche a janela e ejete o disco UnBBayes. Você pode apagar o arquivo baixado. |
| Start UnBBayes from Applications. | Abra o UnBBayes pela pasta Aplicativos. |

The first-open steps for an unsigned app follow after the last one. After them comes one more sentence:

| English | Português |
|---|---|
| After an update, macOS may stop UnBBayes once more. Then do these steps again. | Depois de uma atualização, o macOS pode bloquear o UnBBayes mais uma vez. Nesse caso, repita estes passos. |

### When somebody starts the app in the window

A double click on the app in the disk image starts it from there. That is a common slip, and nothing is lost: networks, plug-ins and settings are saved
in the user's own folders, never in the app. UnBBayes shows no message about it. Two things follow, and the guide's steps avoid both, because they
start the app from Applications:

- The disk can't be ejected while UnBBayes runs. macOS says so.
- macOS may ask for the first-open steps again for the copy in Applications, because it is a new copy of an unsigned app. This has not been tried yet.

## Accessibility

- The arrow is dark blue on almost white, far above the 3:1 that a picture needs. The names are black on the same ground.
- The arrow only repeats what the two names say. With VoiceOver, people hear *UnBBayes* and *Applications*, and can copy and paste the app instead of dragging it.
- Nothing depends on colour alone.

## For whoever builds it

The sources are in [`docs/assets/design/mac-disk-image`](https://github.com/UnBBayes/unbbayes/tree/main/docs/assets/design/mac-disk-image): `background.svg`, `app-icon.svg`, `disk-icon.svg`. The files below go into the folder for `--resource-dir`; `jpackage` finds them by name.

| File | From |
|---|---|
| `UnBBayes-background.tiff` | `background.svg` at 520 × 340 and at 1040 × 680, joined as 72 and 144 dpi by `mac_pictures.py` (`tiffutil -cathidpicheck` marked both as 72 on macOS 27). With the small one alone, the picture is blurred on a Retina display |
| `UnBBayes-volume.icns` | `disk-icon.svg`, in the sizes of today's `UnBBayes.icns`: 32, 64, 128, 256, 512 and 1024 pixels. A plain 16 isn't needed |
| `UnBBayes.icns` (`--icon`, as today) | `app-icon.svg`, the same sizes |

- **The Mac gets pictures of its own.** `icons.py` uses the standard library only and can't read an SVG. So the PNG pictures of both icons are made once from the SVGs and
  committed beside it, in `tools/release/desktop/icons/mac-app` and `icons/mac-disk`. `icons.py make` builds the two `.icns` files from them, and `test_icons.py` compares with
  them. The round pictures in `icons/brand` stay as they are: Windows, Linux and the program's own windows use them.
- **Nothing is added to the app after `jpackage` has made it.** `jpackage` signs the app (ad hoc), and a later file breaks that signature.
- **What expects a zip today:** `package.sh`, `check-size.sh`, and in `desktop-packages.yml` the unzip step, the upload and `SHA256SUMS.txt`.
- **The positions are `jpackage`'s own:** the icons are 128 wide, at (120, 130) and (390, 130), in a window of 520 × 340. The picture is drawn for them, so no set-up script of ours is needed.
- **Building a disk image opens a Finder window** for some seconds, on the machine that builds it. Build it on the runners, not on the Mac Rommel is working on.
- **If that Finder step fails, the link to Applications is missing too,** not only the picture: the same script makes both. `jpackage` writes the failure only to its verbose log, and the
  build stays green. So the build opens the finished disk image and fails unless it has all four: the app, the link to Applications, `.background/background.tiff` and `.DS_Store`.
- To know the packaged app, `jpackage`'s launcher sets the system property `jpackage.app-path`.

## Key decisions

- **D1. One light picture for light and dark.** The tools have no second one.
- **D2. No words in the picture.** No translation, and nothing to update.
- **D3. Two icons in the window, nothing more.** A read-me file there would make everything smaller.
- **D4. The app gets a white rounded square on the Mac.** Otherwise the system adds a grey one.
- **D5. `jpackage`'s own window size and positions.** Less to maintain.

## Risks and open questions

- **The names in dark.** If a current macOS writes them in white, they can't be read on this picture. Then the picture gets a mid-grey field below each icon, on which black and white can both be read.
- **The first-open steps.** Whether macOS asks again for the copy in Applications, and after an update, has not been tried. The words say *may* until it has.
- **The rounded square.** Whether macOS takes ours as it is has not been tried yet. If it still adds a grey one, tell the product designer before the release.
- **A scroll bar.** The picture is as tall as the whole window, with its title bar. If Finder shows a scroll bar, cut the picture at the bottom; only blue is lost.

## Done when

- [ ] Pictures of the real window on a light and on a dark Mac, on macOS 26 or later: names readable, no scroll bar, arrow between the icons, sharp on a Retina display.
- [ ] Pictures of the app's icon in Applications, and in the Dock before UnBBayes runs: our white square, no grey one around it.
- [ ] Only once the app is built on Core 4.53.0 ([#3917](https://github.com/UnBBayes/unbbayes/issues/3917)): the Dock keeps that icon while UnBBayes runs.
- [ ] The open disk image shows the drive with the logo on the desktop.
- [ ] The window has the app and Applications, nothing else. The build fails when the link to Applications, the picture or the positions are missing.
- [ ] Started from the disk image without dragging, UnBBayes works, and a network, a plug-in and a setting saved there are found by the copy in Applications.
- [ ] On a real Mac, with a real download: whether the first-open steps come again for the copy in Applications and after an update. The guide says what was seen.
- [ ] The guide and the download page have the new steps in both languages, and nothing there says to unzip on a Mac.
