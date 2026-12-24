# Where UnBBayes keeps your settings

<!-- tutorial-test: unbbayes.docs.ConfigurationPageTest -->

UnBBayes keeps settings for each user, outside its own folder. So you can replace UnBBayes with a newer version, or
install it where you can't write, and keep your settings. This page says where they are, how to move them and how to
start again without them.

*Em português: [Onde o UnBBayes guarda suas configurações](../pt/configuracao.md).*

!!! success "Checked by a test"
    [`ConfigurationPageTest`](../../src/test/java/unbbayes/docs/ConfigurationPageTest.java) checks the options and
    the `config.cfg` folder on this page against the program on each build.

## Files in your home folder

They are in the folder `.unbbayes` in your home folder: `~/.unbbayes` on macOS and Linux,
`%USERPROFILE%\.unbbayes` on Windows.

| File or folder | What it holds | Written |
|---|---|---|
| `config.cfg` | the list in **File > Recent Files**, up to 10 files | when you quit |
| `plugins/` | plug-ins you add for yourself (from version 4.51.0) | made on the first start; you fill it |
| `examples/gallery/` | the models you download with **File > Get All Gallery Models...**, unless you choose another folder | when you download them |
| `lessons/` | the networks of the [assistant's lessons](../user-guide/assistant.md#learn-with-a-lesson), with your changes if you saved them | when you start a lesson: a new copy replaces the one there |
| `assistant.properties` | the assistant's provider, model and **API key** | when you save the assistant's setup |
| `mln.properties` | the database of the [Markov logic](../tutorials/mln.md) plug-in, with its password | you write it |

Other plug-ins may keep files of their own in the same folder, such as the MEBN Learning plug-in's list of runs,
`mebn-learning-runs.jsonl`.

To keep a lesson's network that you changed, save it in another folder with **File > Save as...**. Starting that lesson
again, or another one that uses the same network, replaces the copy in `lessons/`.

!!! warning "Two of these files can hold secrets"
    `assistant.properties` can hold an API key and `mln.properties` a database password. Leave them out when you
    share the folder.

`config.cfg` is not a text file, so you can't edit it. If you don't have one yet, UnBBayes reads a `config.cfg` next
to its jar, if there is one, and never writes to that copy.

## Choices kept by Java

These, among others, are kept in Java's own preferences, not in `.unbbayes`:

- the theme (**View > Look and Feel**);
- the grid (**View > Show Grid**);
- the order of the evidence tree (**View > Evidence Tree Order**).

Java keeps them in `~/Library/Preferences/com.apple.java.util.prefs.plist` on macOS, in `~/.java/.userPrefs/` on
Linux and in the registry on Windows. On macOS the file is shared with other Java programs, so don't delete it.

What you choose in **Global Option** is not kept when you quit.

## Options for one start

Give these to Java before `-jar`. They are not saved.

| Option | Effect |
|---|---|
| `-Dunbbayes.config.dir=FOLDER` | read and write `config.cfg` in this folder; the other files stay where they are |
| `-Dunbbayes.user.plugins=FOLDER` | use this folder instead of `~/.unbbayes/plugins` |
| `-Dunbbayes.theme=light` | the theme: `light`, `dark` or `system` |
| `-Duser.language=pt` | the language: `pt` or `en` |

For example, to keep the list of recent files on a USB drive, next to UnBBayes, and start with the dark theme:

```sh
java -Dunbbayes.config.dir=settings -Dunbbayes.theme=dark -jar unbbayes.jar
```

The options that go after the jar, such as `-gui` and `-n`, are in
[Install and run](../get-started/install.md#command-line-options).

## Start again without your settings

To clear the list of recent files, quit UnBBayes and delete `config.cfg`. The next time you quit, UnBBayes writes a
new one.

Don't delete the whole `.unbbayes` folder unless you want to lose everything in it: your plug-ins, the models you
downloaded, the lesson networks you changed, your API key, the database settings in `mln.properties` and the files of
other plug-ins.
