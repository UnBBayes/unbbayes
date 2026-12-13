# Security note: XMLBIF files and external entities (#752)

*Em português: [Aviso de segurança: arquivos XMLBIF e entidades externas](../pt/seguranca-xmlbif.md).*

**Summary.** UnBBayes 4.38.64 and every earlier release that can read XMLBIF (`.xml`) files resolves
*external XML entities* (XXE) in them. A crafted XMLBIF file can make the program read a local file or a URL
and keep the text in the network, for example in its name. The fix is on `main` since
[#752](https://github.com/UnBBayes/unbbayes/issues/752) (pull request #753) and ships in the **4.48.85 stable
release**. **Upgrade to it, and until then open XMLBIF files only if you trust where they came from.**

## Who is affected

| | |
|---|---|
| Affected | UnBBayes **4.38.64 and older**: the desktop application, the MCP server and the web import, because every path that opens an XMLBIF file uses the same readers (`unbbayes.io.xmlbif.version4`, `version5` and `version6`). |
| Fixed in | The **4.48.85 stable release** (core 4.48.85; the number is set by [#1000](https://github.com/UnBBayes/unbbayes/issues/1000), and this page is updated if it changes before the release is published). Any build of `main` after pull request #753 also has the fix. |
| Not affected | Files in other formats (`.net`, `.dne`, `.uai` and so on), and XMLBIF files you wrote yourself or got from a source you trust. |

## What can happen

An XMLBIF file is XML. XML lets a file declare an *entity* that points to another file or URL, and the parser
pastes that file's content into the document. UnBBayes' XMLBIF readers did not turn this off, so a crafted
file could:

- read a file on the computer that opens it (for example a text file the user can read) and put its content
  into text that the loader keeps, such as the network name, where the user or an exported file can show it;
- make the computer contact a URL chosen by the file's author.

The loader does not run code, and UnBBayes writes no DOCTYPE in the XMLBIF files it saves, so your own files
are not a risk. The risk is a file that someone else made.

## What to do

1. **Upgrade** to the 4.48.85 stable release from the
   [releases page](https://github.com/UnBBayes/unbbayes/releases) and follow
   [Install and run](../get-started/install.md).
2. **Until you upgrade**, do not open XMLBIF files from people or sites you do not trust, in the desktop
   application, in the MCP server or in the web import. Open the same network in another format if the author
   can send one.
3. If you run the MCP server or a web service on top of UnBBayes, **upgrade it first**: it accepts files from
   other people.

## What changed in the fix

The XMLBIF readers now refuse any `DOCTYPE` declaration and have external entities, external DTDs and XInclude
turned off. A file that declares an external entity is rejected with an error, and the target is never read.
Files written by UnBBayes have no DOCTYPE, so they still open. An old XMLBIF file written by another tool
that carries a DOCTYPE no longer opens: remove the DOCTYPE line, or open the file in the tool that wrote it
and save it again.

The test is `XMLBIFExternalEntityTest` in the core: it loads files of versions 0.4, 0.5 and 0.6 that declare
an external entity, and checks for the error and that the target is never read.

## Known limits

- The plug-in module `unbbayes.io.xmlbif.version7` has the same pattern and is **not** fixed yet: the module
  does not build today (a dependency is not in any repository), so a fix cannot be compiled or tested. Do not
  open untrusted version 7 files.
- Other XML readers in the core were checked: the version detector already ignored DTDs and entities, and no
  other parser is created in the core's sources. The `.ump` readers of the UMP-ST modules were fixed earlier
  ([#368](https://github.com/UnBBayes/unbbayes/issues/368)).

To report a security problem, open a private
[security advisory](https://github.com/UnBBayes/unbbayes/security/advisories/new) on GitHub instead of a
public issue.
