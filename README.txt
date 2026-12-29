See README.md for an overview, build and run instructions, and CONTRIBUTING.md
for how to contribute.

BUILDING
--------

UnBBayes is a Maven project. You need a JDK (8 or later; the build is tested
with Java 21) and Maven 3. From the project's root folder:

mvn -DskipTests -Dgit.commit="$(git rev-parse --short HEAD)" package assembly:single

This creates the distribution zip in target/. The jar in target/ does not start
on its own, because it needs the lib/ folder that only the zip contains.
Any IDE with Maven support can import the project from pom.xml.

See README.md and the documentation site (docs/, built with MkDocs) for more.



RUNNING FROM AN IDE (TRACKPAD PINCH ZOOM)
------------------------------------------

Trackpad pinch zoom on macOS needs a package that Java does not export by
default. "java -jar unbbayes-<version>.jar" and the shipped unbbayes.sh and
unbbayes.bat get it from the jar manifest (Add-Exports). When you run
unbbayes.Main directly (an IDE run configuration, mvn exec, a plug-in
launcher or "java -cp ..."), add this to the VM arguments:

--add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED

Without it, UnBBayes prints one line on standard error saying so, pinch does
nothing, and Cmd + scroll still zooms. Other platforms can ignore this.



CREATING A RELEASE
-------------------

-> NEW RELEASE - ZIP FILE
1. Change the pom file so that it defines the right version (majorVersion.NumberOfFeatures.NumberOfFixedBugs).
   The versions of the core and of every plug-in are listed in tools/release/versions.txt; run
   python3 tools/release/set_versions.py tools/release/versions.txt (add --core-suffix=-rc1 for a
   release candidate) to write them everywhere. See "Names and versions" in CONTRIBUTING.md.
2. Define the features implemented and bugs fixed in the RELEASE.txt file and in src/changes/changes.xml 
and the candidates features and bugs for the next version in README.txt. 
2a. Pull requests leave their entries as files in release-notes/ (#2797; on main since Core 4.52.0's cut). In the
release prep pull request on main, put those of the components you release into the three files, before the
branch is cut:
python3 tools/release/fragments.py assemble <component> ... (first with --dry-run to read them)
Then cut the release branch from the merge commit of that pull request: a change merged later would be in the code without
an entry. If main moved on and you want the newer code, assemble again.
A fix picked to a release branch brings its fragment along. In the same pull request into that branch, run
"assemble <component> --branch release/<version>": the build there fails while a fragment is left. Then, on main and
before the tag, run "fragments.py sync --from release/<version> <component>", so that main has the same notes and doesn't
list the fix again. Running either of them twice changes nothing.
2b. Check that no fix is missing (#1101): python3 tools/release/notes_check.py --since <last tag> --to <release commit>
(for a plug-in, add --notes <module>/RELEASE.txt). It lists the closed "bug" issues that the commits since the
last tag name and that have no line in the RELEASE.txt. Add a BUG LIST line for each, or re-run with
--ignore N:reason for a fix that only touched tests, the build or the docs, and paste the output on the
release issue. 4.48.85 shipped with 12 fixes missing from its notes (#1000) for want of this step.
No check finds a missing feature: before the release commit, compare the issues listed for the release with the notes.
2c. A released section never changes: a fix merged after a release goes under the next version's section,
not under the header of a version already tagged. CI checks it against the newest v* tag (#1556):
python3 tools/release/set_versions.py tools/release/versions.txt --check-frozen
On a release branch or tag, add --target <branch or tag>: a section may then be the copy the branch got at its cut
from main, when a Core release was tagged after the cut (#3170).
That check reads each plug-in's released number from its pom at the tag, so the poms must say what versions.txt
says, -SNAPSHOT or -rc1 aside. CI checks this on every change (#2874):
python3 tools/release/set_versions.py tools/release/versions.txt --check-poms
On a release of the core, set <unbbayes.core.version> by hand to that core in each module that has it: set_versions.py
doesn't write it, and Maven doesn't notice a wrong one, because the release profile replaces it. CI checks it (#4169):
python3 tools/release/set_versions.py tools/release/versions.txt --check-core-version --target release/<version>
2d. Every module version this release ships, and every version an earlier release shipped, has a RELEASE.txt
section, even one that only says it was released with this core version (#2319, docs/design/versioning.md
section 4). The Build workflow checks it on release/** branches and tags; to run it by hand:
python3 tools/release/set_versions.py tools/release/versions.txt --check-shipped-notes
On a release branch or tag, and in a pull request into a release branch, CI runs the checks of 2c and 2d with the
scripts of main's newest commit, not the branch's own (#3279). To run them by hand, the same way, with
the release branch checked out:
python3 tools/release/release_checks.py tree --target release/<version>
If a mistake on main turns the release red, fix main and run the failed job again. On a branch, never on a tag,
tools/release/checks-commit.txt can hold the checks at an older commit of main (docs/design/versioning.md section 4).
2e. Before the tag, main must have the release branch's final RELEASE.txt sections: once the tag exists, --check-frozen
fails on every change into main until they are equal (#3112). Compare the two, as they are on GitHub, and put any
difference on main in a pull request (CI lets one through that makes the section exactly the branch's):
python3 tools/release/set_versions.py tools/release/versions.txt --compare-notes release/<version>
If that release is tagged already, first see which side has the text of the module's own tag: main may be the right one
(MEBN 1.23.1 on main and on release/plugins-4.50.0-p3). Never change a released section to match a branch.
3. Change the unbbayes.properties file to the correct version
3b. A final release depends only on released versions: no -SNAPSHOT in the poms, the plug-in versions or
the jars it bundles (docs/design/versioning.md section 8). Build it with the release profile, which runs
maven-enforcer's requireReleaseDeps and fails on any snapshot: mvn -Prelease ... A release candidate
may use snapshots if its notes say which.
4. Create dist file. Go to the projects root folder command line and run*:

mvn -DskipTests -Dgit.commit="$(git rev-parse --short HEAD)" package assembly:single

5. Make a few changes in the generated dist file. 
a) Unzip the distribution file somewhere. Remove unnecessary example files (until examples folder is cleaned up).
b) Rename the jar file to unbbayes.jar. The launchers unbbayes.sh and unbbayes.bat find the jar under
either name and can be started from any folder (the plug-ins and config.cfg are looked up next to the jar).
A config.cfg next to the jar is only read, as defaults: each user's settings are saved to ~/.unbbayes/config.cfg
(or the folder given with -Dunbbayes.config.dir), so the installation folder can be read-only.
c) Zip the remain files again (without the '-dist' part).

-> WEBSITE
6. Publishing the release on GitHub updates https://unbbayes.org/unbbayes/ through the "Docs site" workflow. Follow the
checklist in docs/developer/docs-on-release.md; nothing is deployed with Maven. (Steps 7 to 10 were about the old
SourceForge site.)

-> AFTER THE RELEASE (bring the release's pages to main and open the next version)
11. The release is tagged on a release branch (release/<version>), and that branch is not merged back into main. After
the tag nothing more goes into it: the upload to Maven Central (step 13 on) needs the tag to be the tip of the branch.
Main gets what it lacks in pull requests: each fix by itself, the final release notes before the tag (steps 2a and 2e),
and right after publishing the release's pages. These are what's new and its pictures (docs/project/whats-new,
docs/pt/novidades, docs/assets/whats-new), their lines in mkdocs.yml, and tools/release/announce. Without them, the
next docs release cut from main takes the pages offline. Take the files from the tag only if main didn't change them since the cut.
12. Open the next version on main: in tools/release/versions.txt set the core to the next version (4.49.0 for the
first release with a feature, the next patch, 4.48.86, for fixes only) and every plug-in to its released number with the PATCH
raised by one (1.14.10 becomes 1.14.11; Maven sorts 1.14.10-SNAPSHOT below the release 1.14.10), then run
python3 tools/release/set_versions.py tools/release/versions.txt --suffix=-SNAPSHOT (it exits 1 if a plug-in's own
descriptor still names an older jar of its module). The first feature of a plug-in
raises its minor instead. Keep the core descriptor (plugins/unbbayes.core/plugin.xml) and the pinned copies of other
plug-ins' descriptors as they are: revert what the tool changes there. The copies of the core descriptor in
modules/*/plugins/unbbayes.core are for the IDE launchers (UnBBayesMainDelegator); CoreDescriptorCopiesTest keeps
them equal to the core's descriptor apart from their pinned version (#2310). Regenerate tools/plugin-check/descriptor-baseline.txt
with "java -cp target/test-classes:target/classes unbbayes.tools.PluginDescriptorCheck . --all" and run
PluginDescriptorCheckTest. See docs/design/versioning.md section 4 and issue #1448.
12b. In the same PR, open the next version's section: add a <release version="<next>" date="unreleased"> at the top of
src/changes/changes.xml (and a section at the top of RELEASE.txt), and set the date of the release you just cut (the day
its GitHub release was published). Otherwise every PR merged after the tag adds its entry to the released section
(#2666, #2658). The released section stays as it is in the tag; check with
"git diff v<released> main -- src/changes/changes.xml" that only the new section gained lines.
12c. In the same PR, compare the plug-in API with the release you just published: in tools/checks/plugin_api.toml set
"baseline" to it and "sha256" to the line of its unbbayes-<version>.zip in SHA256SUMS.txt. After a new major release, also set
"next" to the major after it and empty "accepted" (#1048).

-> MAVEN CENTRAL (issue #1476; design in docs/design/maven-central.md)
13. Before tagging a FINAL release, on the release branch run "mvn -B -P release -DskipTests validate". The release
profile refuses a SNAPSHOT in the project's own version or in a dependency (build plug-ins are not checked; docs/design/versioning.md
section 8). A release candidate that depends on a snapshot passes only with -Drelease.allowSnapshots=true, and its
release notes must say which snapshot. The Maven Central dry-run workflow (tools/release/central/dry-run.sh) builds and
signs the whole bundle with a throwaway key on every change to pom.xml, and never uploads.
13b. Before tagging, confirm in GitHub (Settings > Environments) that the environment maven-central exists and that Rommel
is its required reviewer: GitHub creates a missing environment on first use, with no protection rules, and the publish job
would then run without his approval.
14. Step 1 of the cut (docs/design/versioning.md section 8): push the tag, then run the workflow "Maven Central" ON THE TAG:
git push origin v<version>
gh workflow run maven-central.yml --ref v<version>
The tag must be final (v<major>.<minor>.<patch>) and its commit on main or on a release/* branch. The run waits in the GitHub
environment maven-central (tags v* and mcp-v* only). Rommel approves that run (he is the required reviewer), the workflow
uploads one bundle to the Central Portal, and Rommel checks the deployment there and presses Publish (autoPublish is off).
It does not run when the GitHub release is published: by step 3 the version is on Central already. A release on Central
cannot be deleted or replaced. Agents never hold the GPG key or the Portal token: they are secrets of that environment only
(CENTRAL_TOKEN_USER, CENTRAL_TOKEN_PASSWORD, MAVEN_GPG_PRIVATE_KEY, MAVEN_GPG_PASSPHRASE). The first run also needs Rommel's
account steps 1 to 5 from the design.

* For now we are skipping the tests because we have to fix some tests before doing that.

LOGS AND CONSOLE OUTPUTS
---------------------------
UnBBayes uses two types of logs:

1. unbbayes.util.Debug:
This can be enabled by running UnBBayes with the command line argument "-d" 
or by invoking unbbayes.utl.Debug#setDebug(true). 
You can disable it by not using the command line argument "-d"
or by invoking unbbayes.utl.Debug#setDebug(false).

2. Logging through SLF4J, with Log4j 2 behind it (log4j 1.2 was removed, GitHub issue #1735):
UnBBayes and its plug-ins log through the SLF4J API. The zip carries Log4j 2 as the backend, and
log4j2.xml next to the launcher (unbbayes.sh, unbbayes.bat) sets what is logged: by default,
warnings and errors on the console. Edit its <Root level="warn"> to trace, debug, info or off,
or give another file with JAVA_OPTS="-Dlog4j2.configurationFile=/path/to/log4j2.xml".
See <https://logging.apache.org/log4j/2.x/manual/configuration.html> for the format.
Plug-ins that still call org.apache.log4j directly keep working: log4j-1.2-api sends their
messages to the same configuration. (A log4j.properties or log4j.xml file is no longer read.)
If you embed the core jar, it needs only slf4j-api; add the backend you prefer.

SWING-FREE CORE GUARD RAILS
---------------------------
The model and I/O code (unbbayes.prs, unbbayes.io, unbbayes.util) is being made usable
without Swing (see GitHub issue #54). Two tests in src/test/java/unbbayes/architecture
keep it from getting worse:

1. CoreGuiDependencyAllowListTest compares the references from the core to
javax.swing, java.awt, unbbayes.gui, unbbayes.draw and unbbayes.controller with the
allow-list src/test/resources/unbbayes/architecture/core-gui-dependencies.txt.
A new reference fails the build, and so does a listed reference that no longer exists.
After removing a GUI dependency (or, with a good reason, adding one), regenerate the
list and commit the diff:

	mvn test -Dtest=CoreGuiDependencyAllowListTest -Dunbbayes.updateGuiAllowList=true

2. HeadlessSwingClassCountTest loads, compiles, propagates and saves asia.net in a
headless JVM and counts the javax.swing and UnBBayes GUI classes it loaded. The counts
may only go down: when the test prints that they went down, lower MAX_SWING_CLASSES and
MAX_UNBBAYES_GUI_CLASSES in that test to the printed values.

CANDIDATES FOR NEXT RELEASE
---------------------------

Since 4.37.52 the candidates are the open GitHub issues: https://github.com/UnBBayes/unbbayes/issues
The list below is the SourceForge tracker of 2010; it is kept for history (#187).

--add--
 2955219	plugin dependency resolution	 Open	 2010-02-19	 nobody	 nobody	 5
 2927988	Create Conditional Probability Script	 Open	 2010-01-08	rommelnc	rommelnc	 7
 2925261	Implement japanese localization	 Open	 2010-01-03	cardialfly	cardialfly	 1
 2925260	Convert current modules and functionalities to plugins	 Open	 2010-01-03	cardialfly	cardialfly	 4
 2907019	Create an MSBN in SSBN construction	 Open	 2009-12-01	rommelnc	rommelnc	 7
 2906481	Load and Save XMLBIF 0.3 format	 Open	 2009-12-01	rommelnc	rommelnc	 5
 2810972	Marginalization	 Open	 2009-06-23	rommelnc	rommelnc	 8
 2718989	Improve performance	 Open	 2009-03-28	rommelnc	rommelnc	 9
 2717798	Implement test case for exact Evaluation	 Open	 2009-03-27	rommelnc	rommelnc	 5
 2027179	Do not allow duplicate finding	 Open	 2008-07-24	laecio_lima	rommelnc	 5
 1999629	Pseudocode to reference Context Nodes	 Open	 2008-06-21	 nobody	cardialfly	 4
 1968929	"Metafor" interfaces	 Open	 2008-05-21	cardialfly	cardialfly	 5
 1968926	Make it easier to edit networks at lower display resolutions	 Open	 2008-05-21	laecio_lima	cardialfly	 1
 1962669	Likelyhood finding	 Open	 2008-05-12	 nobody	cardialfly	 5
 1962667	FOL finding	 Open	 2008-05-12	 nobody	cardialfly	 2
 1962651	Save current	 Open	 2008-05-12	 nobody	cardialfly	 3
 1949085	Saving findings on PR-OWL files	 Open	 2008-04-22	 nobody	cardialfly	 5
 1908032	MEBN element's description and PR-OWL comments	 Open	 2008-03-05	laecio_lima	cardialfly	 1
 1908029	Dynamic help	 Open	 2008-03-05	laecio_lima	cardialfly	 1
 1907930	Saving "recursive" (entity ordering) information in PR-OWL	 Open	 2008-03-05	 nobody	cardialfly	 5
 1907925	Recursive variable definition in PR-OWL	 Open	 2008-03-05	adelfi23	cardialfly	 8
--fix--
 2963103	Blank error when editing context node formula	 Open	 2010-03-04	rommelnc	rommelnc	 None	 5
 2941126	OOBN nodes disappearing	 Open	 2010-01-27	rommelnc	rommelnc	 None	 7
 2941125	Duplicated nodes inside OOBN instance node	 Open	 2010-01-27	rommelnc	rommelnc	 None	 7
 2941119	Node popup menu item not working	 Open	 2010-01-27	rommelnc	rommelnc	 None	 6
 2941116	Nodes going to negative positions	 Open	 2010-01-27	rommelnc	rommelnc	 None	 5
 2941115	Problem moving OOBN instance node	 Open	 2010-01-27	rommelnc	rommelnc	 None	 5
 2941110	Moving private node outside instance node - OOBN	 Open	 2010-01-27	rommelnc	rommelnc	 None	 6
 2927933	Error while removing state	 Open	 2010-01-08	 nobody	rommelnc	 None	 8
 2925262	New GUI's popup menu localization/internationalization	 Open	 2010-01-03	 nobody	cardialfly	 None	 3
 2913292	Error messages while compiling a BN with several node types	 Open	 2009-12-12	 nobody	cardialfly	 None	 4
 2913272	Error compiling a MSBN with 1 section	 Open	 2009-12-12	 nobody	cardialfly	 None	 5
 2908370	Error while saving ubf file	 Open	 2009-12-03	laecio_lima	rommelnc	 None	 9
 1975377	Can not edit MTheory name	 Open	 2008-05-27	laecio_lima	rommelnc	 None	 1
 1955808	Problem with the names of the classes of Pr-OWL	 Open	 2008-05-01	 nobody	laecio_lima	 None	 5
 1949115	Cannot instantiate categorical entities	 Open	 2008-04-22	 nobody	cardialfly	 None	 3
 1910479	Some variable/entity names causes KB to crush	 Open	 2008-03-09	 nobody	cardialfly	 Later	 6
 1907281	Zombie-nodes at query panel	 Open	 2008-03-04	laecio_lima	cardialfly	 None	 1
 
 

