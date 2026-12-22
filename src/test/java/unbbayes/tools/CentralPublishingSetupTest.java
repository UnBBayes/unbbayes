package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Guards the Maven Central publication setup of issue #1476 (docs/design/maven-central.md): the {@code release}
 * profile of the root pom has every piece Central needs and the released-dependencies check of
 * docs/design/versioning.md section 8, and the two workflows keep the secret and no-upload promises.
 * Building and signing a real bundle is the job of the dry-run workflow; these tests catch an edit that
 * removes a piece, or that gives the dry run a secret, before CI gets there.
 */
public class CentralPublishingSetupTest {

	private static File root() throws Exception {
		return new File(System.getProperty("basedir", ".")).getCanonicalFile();
	}

	private static String read(String path) throws Exception {
		return new String(Files.readAllBytes(new File(root(), path).toPath()), StandardCharsets.UTF_8);
	}

	/** The {@code release} profile of pom.xml, parsed. */
	private static Element releaseProfile() throws Exception {
		Document pom = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(root(), "pom.xml"));
		NodeList profiles = pom.getElementsByTagName("profile");
		for (int i = 0; i < profiles.getLength(); i++) {
			Element profile = (Element) profiles.item(i);
			if ("release".equals(text(profile, "id"))) {
				return profile;
			}
		}
		return null;
	}

	/** Text of the first descendant with the given name, or null. */
	private static String text(Element parent, String name) {
		NodeList found = parent.getElementsByTagName(name);
		return found.getLength() == 0 ? null : found.item(0).getTextContent().trim();
	}

	/** The plug-in artifact ids the profile declares. */
	private static Set<String> pluginIds(Element profile) {
		Set<String> ids = new HashSet<String>();
		NodeList plugins = profile.getElementsByTagName("plugin");
		for (int i = 0; i < plugins.getLength(); i++) {
			ids.add(text((Element) plugins.item(i), "artifactId"));
		}
		return ids;
	}

	/** The profile has the check, sources, javadoc, signing and the Central plug-in, all with fixed versions. */
	@Test
	public void releaseProfileHasEveryPieceCentralNeeds() throws Exception {
		Element profile = releaseProfile();
		assertNotNull("pom.xml has no profile with id release", profile);
		Set<String> ids = pluginIds(profile);
		for (String needed : new String[] { "maven-enforcer-plugin", "maven-source-plugin", "maven-javadoc-plugin",
				"maven-gpg-plugin", "central-publishing-maven-plugin" }) {
			assertTrue("release profile lacks " + needed, ids.contains(needed));
		}
		NodeList plugins = profile.getElementsByTagName("plugin");
		for (int i = 0; i < plugins.getLength(); i++) {
			String version = text((Element) plugins.item(i), "version");
			if (version == null && "maven-jar-plugin".equals(text((Element) plugins.item(i), "artifactId"))) {
				continue; // only switches off an execution; the version is the one pinned in the main build
			}
			assertNotNull("plug-in without a version: " + text((Element) plugins.item(i), "artifactId"), version);
			assertFalse("a release build must not float on " + version, version.matches("(?i).*(SNAPSHOT|LATEST|RELEASE).*"));
		}
	}

	/** Section 8: a final release refuses SNAPSHOT versions and dependencies, also for the project's own version. */
	@Test
	public void releaseProfileEnforcesReleasedDependenciesOnly() throws Exception {
		Element profile = releaseProfile();
		assertNotNull(profile.getElementsByTagName("requireReleaseVersion").item(0));
		Element deps = (Element) profile.getElementsByTagName("requireReleaseDeps").item(0);
		assertNotNull("requireReleaseDeps missing", deps);
		assertEquals("the check must not wait for the release phase", "false", text(deps, "onlyWhenRelease"));
		// a release candidate declares its snapshots with a property, off by default
		assertEquals("false", text((Element) profile.getElementsByTagName("properties").item(0), "release.allowSnapshots"));
		assertEquals("${release.allowSnapshots}", text(profile, "skip"));
	}

	/**
	 * A dry run installs (deploy runs install first), so it must not write to the ~/.m2 that every session on a
	 * machine shares: it uses a throwaway local repository unless one is passed in (CI passes its cache), and it
	 * puts pom.xml back when it ends.
	 */
	@Test
	public void dryRunUsesAThrowawayLocalRepositoryAndRestoresThePom() throws Exception {
		String dry = read("tools/release/central/dry-run.sh");
		assertTrue(dry.contains("repo=\"${1:-$work/m2}\""));
		assertTrue(dry.contains("-Dmaven.repo.local=$repo"));
		assertTrue("pom.xml is put back", dry.contains("cp pom.xml \"$work/pom.xml.orig\"") && dry.contains("cp \"$work/pom.xml.orig\" \"$root/pom.xml\""));
		assertTrue("CI keeps its cache by naming it", read(".github/workflows/maven-central-dry-run.yml")
				.contains("tools/release/central/dry-run.sh \"$HOME/.m2/repository\""));
	}

	/** The tutorial helpers jar goes in the Central bundle (#1642): the release profile no longer turns its execution off. */
	@Test
	public void releaseProfileKeepsTheTutorialHelpersJarForCentral() throws Exception {
		// modules pinned to a released core get TutorialPage from Central, so the release build attaches it
		Element profile = releaseProfile();
		assertFalse("the release profile must not switch tutorial-test-helpers off", profile.getTextContent().contains("tutorial-test-helpers"));
		String main = read("pom.xml");
		assertTrue("the build still creates it, with only TutorialPage", main.contains("tutorial-test-helpers")
				&& main.contains("unbbayes/docs/TutorialPage.class"));
		String dry = read("tools/release/central/dry-run.sh");
		assertFalse("the dry run no longer refuses the tests jar", dry.contains("which is not for Central"));
		assertTrue("the dry run requires it, signed and checksummed", dry.contains("tests_jar=\"unbbayes-$version-tests.jar\"")
				&& dry.contains("gpg --batch --verify \"$dir/$tests_jar.asc\""));
		assertTrue("and that it holds only TutorialPage", dry.contains("TutorialPage"));
	}

	/** The upload waits in the Portal for a human to publish, and signing needs no keyring. */
	@Test
	public void uploadIsNotPublishedAutomaticallyAndSigningNeedsNoKeyring() throws Exception {
		Element profile = releaseProfile();
		assertEquals("false", text(profile, "autoPublish"));
		assertEquals("bc", text(profile, "signer"));
		assertEquals("central", text(profile, "publishingServerId"));
	}

	/** The publish workflow reads only the four environment secrets and runs in the guarded environment. */
	@Test
	public void publishWorkflowUsesOnlyTheFourSecretsInTheGuardedEnvironment() throws Exception {
		String yml = read(".github/workflows/maven-central.yml");
		Set<String> secrets = new HashSet<String>();
		Matcher m = Pattern.compile("secrets\\.([A-Z_]+)").matcher(yml);
		while (m.find()) {
			secrets.add(m.group(1));
		}
		Set<String> allowed = new HashSet<String>();
		allowed.add("CENTRAL_TOKEN_USER");
		allowed.add("CENTRAL_TOKEN_PASSWORD");
		allowed.add("MAVEN_GPG_PRIVATE_KEY");
		allowed.add("MAVEN_GPG_PASSPHRASE");
		assertEquals(allowed, secrets);
		assertTrue("the publish job must run in the maven-central environment", yml.contains("environment: maven-central"));
		assertFalse("secrets: inherit would hand over every secret", yml.contains("secrets: inherit"));
	}

	/**
	 * Core goes to Central by a manual run on the tag (#1510): no release or tag-push trigger, and the
	 * tag and ancestry checks run before anything is built.
	 */
	@Test
	public void publishWorkflowIsAManualRunOnTheTag() throws Exception {
		String yml = read(".github/workflows/maven-central.yml");
		String on = yml.substring(yml.indexOf("\non:"), yml.indexOf("\npermissions:"));
		assertTrue("must be dispatched by hand", on.contains("workflow_dispatch:"));
		assertFalse("no release trigger", on.contains("release:"));
		assertFalse("no tag-push trigger", on.contains("push:") || on.contains("tags:"));
		assertTrue("must check the tag and its ancestry", yml.contains("tools/release/central/check-tag.sh"));
		assertTrue("the check must come before the upload",
				yml.indexOf("check-tag.sh") < yml.indexOf("mvn -B -P release -DskipTests deploy"));
		assertTrue(read(".github/workflows/maven-central-dry-run.yml").contains("tools/release/central/test-check-tag.sh"));
	}

	/**
	 * #1639: run 49090159420 hung 8 minutes in the Version step, where `mvn help:evaluate` had to download the
	 * help plugin on an empty cache. The version is now read from pom.xml without Maven, in the publish workflow
	 * and in the dry run, and the build step fails a stuck download in a minute and retries a failed one.
	 */
	@Test
	public void versionIsReadWithoutTheHelpPluginAndDownloadsFailFast() throws Exception {
		for (String file : new String[] { ".github/workflows/maven-central.yml", "tools/release/central/dry-run.sh" }) {
			assertFalse(file + " must not use help:evaluate", read(file).contains("help:evaluate"));
			assertTrue(file + " reads the version with pom-version.sh", read(file).contains("pom-version.sh"));
		}
		String yml = read(".github/workflows/maven-central.yml");
		assertTrue("the Version step has its own timeout", yml.substring(yml.indexOf("- name: Version")).startsWith("- name: Version\n        timeout-minutes:"));
		assertTrue("resolver connect and request timeouts", yml.contains("-Daether.connector.connectTimeout=") && yml.contains("-Daether.connector.requestTimeout="));
		// the upload happens at most once per run: the shim retries only the resolve-and-package step; the deploy
		// step runs with MVN_SHIM_RETRIES=0, without resolver timeouts, and is not in a loop
		int verify = yml.indexOf("mvn -B -P release -DskipTests verify");
		int upload = yml.indexOf("MVN_SHIM_RETRIES=0 mvn -B -P release -DskipTests deploy");
		assertTrue("the resolve step packages without deploying", verify > 0 && upload > verify);
		assertEquals("the deploy runs only once, with no retry", yml.indexOf("deploy\n"), yml.lastIndexOf("deploy\n"));
		assertFalse("deploy never runs without MVN_SHIM_RETRIES=0", yml.replace("MVN_SHIM_RETRIES=0 mvn -B -P release -DskipTests deploy", "").contains("-DskipTests deploy"));
		String resolveStep = yml.substring(yml.indexOf("- name: Resolve and package"), yml.indexOf("- name: Upload the bundle"));
		String uploadStep = yml.substring(yml.indexOf("- name: Upload the bundle"));
		assertTrue("resolver timeouts apply to resolution", resolveStep.contains("aether.connector.requestTimeout"));
		assertFalse("not to the upload: a slow answer must not become a timeout and a second upload", uploadStep.contains("aether.") || uploadStep.contains("MAVEN_OPTS"));
		assertFalse("and must not loop", uploadStep.contains("for ") || uploadStep.contains("while ") || uploadStep.contains("until "));
		assertFalse("the resolve step needs no Central token", resolveStep.contains("CENTRAL_TOKEN"));
		assertTrue("a failed upload step is checked in the Portal before a re-dispatch",
				read("docs/design/maven-central.md").contains("before any re-dispatch"));
		assertFalse("no mirror for the signed bundle: Central itself (CiMirrorTest guards the rest)", yml.contains("tools/ci/settings.xml"));
		assertTrue("the timeouts are system properties (MAVEN_OPTS), not MAVEN_ARGS, which CiMirrorTest reserves for the mirror", yml.contains("MAVEN_OPTS"));
		assertTrue(read(".github/workflows/maven-central-dry-run.yml").contains("tools/release/central/test-pom-version.sh"));
	}

	/**
	 * #1639: no workflow reads a version with Maven's help plugin, which has to download itself first and hung
	 * for 8 minutes on a cold runner. The three that did besides the publish workflow (mcp-packages, mcp-tests,
	 * web-release) read their poms with pom-version.sh. None of them gained a retry: the version read starts
	 * no Maven and uploads nothing.
	 */
	@Test
	public void noWorkflowReadsAVersionWithTheHelpPlugin() throws Exception {
		File dir = new File(root(), ".github/workflows");
		int checked = 0;
		for (File f : dir.listFiles()) {
			if (f.getName().endsWith(".yml")) {
				assertFalse(f.getName() + " must not use help:evaluate", read(".github/workflows/" + f.getName()).contains("help:evaluate"));
				checked++;
			}
		}
		assertTrue(checked > 5);
		for (String name : new String[] { "mcp-packages", "mcp-tests", "web-release" }) {
			assertTrue(name, read(".github/workflows/" + name + ".yml").contains("tools/release/central/pom-version.sh"));
		}
		assertTrue(read(".github/workflows/mcp-packages.yml").contains("pom-version.sh mcp/pom.xml unbbayes.version"));
	}

	/**
	 * The tag check must refuse a snapshot or mismatched pom and any commit but the tip of release/&lt;version&gt;
	 * (#1634: the first v4.49.0 pointed at main). The behaviour is exercised by test-check-tag.sh in the dry run;
	 * this guards the rules so a later edit cannot drop them silently.
	 */
	@Test
	public void tagCheckRequiresAFinalPomAndTheReleaseTip() throws Exception {
		String check = read("tools/release/central/check-tag.sh");
		assertTrue("must refuse a snapshot pom", check.contains("-SNAPSHOT"));
		assertTrue("must compare the pom with the tag", check.contains("$pomfile at $sha is $pom"));
		assertTrue("must require the tip of the release branch", check.contains("refs/remotes/origin/$branch"));
		String tests = read("tools/release/central/test-check-tag.sh");
		assertTrue("the v4.49.0 miss must stay a test case", tests.contains("the v4.49.0 miss"));
	}

	/**
	 * The JPF publish workflow (#1657) follows the core one: by hand only, in the guarded environment, with the same
	 * four secrets, and its upload is a single attempt (no retry flag) so a slow answer cannot become two deployments.
	 */
	@Test
	public void jpfWorkflowIsManualGuardedAndUploadsOnce() throws Exception {
		String yml = read(".github/workflows/maven-central-jpf.yml");
		String on = yml.substring(yml.indexOf("\non:"), yml.indexOf("\npermissions:"));
		assertTrue("must be dispatched by hand", on.contains("workflow_dispatch:"));
		assertFalse("no tag-push trigger", on.contains("push:") || on.contains("tags:"));
		assertTrue("must run in the guarded environment", yml.contains("environment: maven-central"));
		Set<String> secrets = new HashSet<String>();
		Matcher m = Pattern.compile("secrets\\.([A-Z_]+)").matcher(yml);
		while (m.find()) {
			secrets.add(m.group(1));
		}
		Set<String> allowed = new HashSet<String>();
		allowed.add("CENTRAL_TOKEN_USER");
		allowed.add("CENTRAL_TOKEN_PASSWORD");
		allowed.add("MAVEN_GPG_PRIVATE_KEY");
		allowed.add("MAVEN_GPG_PASSPHRASE");
		assertEquals(allowed, secrets);
		String upload = yml.substring(yml.indexOf("curl --fail-with-body"));
		assertFalse("the upload must not be retried", upload.contains("--retry"));
		assertTrue("the Portal must wait for the maintainer to publish", upload.contains("publishingType=USER_MANAGED"));
		assertTrue("the bundle comes from the checked-in script", yml.contains("tools/release/central/jpf-bundle.sh"));
		int token = yml.indexOf("token=$(printf");
		assertTrue("the derived Authorization token must be masked in the log", token > 0);
		int mask = yml.indexOf("::add-mask::$token");
		assertTrue("::add-mask:: must follow the token", mask > token);
		assertTrue("and come before the token is used", mask < yml.indexOf("Authorization: Bearer $token"));
	}

	/**
	 * The core publish checks, before it uploads, that every dependency resolves from Central (#1657: core 4.49.0 named
	 * a JPF that only lib/repository had), and the dry run keeps the check's own tests and the JPF bundle test.
	 */
	@Test
	public void corePublishChecksDependenciesBeforeUploading() throws Exception {
		String yml = read(".github/workflows/maven-central.yml");
		int check = yml.indexOf("check-deps-on-central.sh");
		assertTrue("the publish must check that its dependencies are on Central", check > 0);
		assertTrue("the check must come before the upload", check < yml.indexOf("mvn -B -P release -DskipTests deploy"));
		String dry = read(".github/workflows/maven-central-dry-run.yml");
		assertTrue(dry.contains("tools/release/central/test-check-deps-on-central.sh"));
		assertTrue(dry.contains("tools/release/central/test-jpf-bundle.sh"));
		String script = read("tools/release/central/check-deps-on-central.sh");
		assertTrue("Central must be the only repository", script.contains("<mirrorOf>*</mirrorOf>"));
		assertTrue("an empty local repository", script.contains("-Dmaven.repo.local"));
	}

	/** The dry run has no secret, no environment, and never uploads. */
	@Test
	public void dryRunHasNoSecretsNoEnvironmentAndNeverUploads() throws Exception {
		String yml = read(".github/workflows/maven-central-dry-run.yml");
		assertFalse("the dry run must not read a secret", yml.contains("secrets."));
		assertFalse("the dry run must not enter the maven-central environment", yml.contains("environment:"));
		String script = read("tools/release/central/dry-run.sh");
		assertTrue("the dry run must skip the upload", script.contains("-DskipUpload=true"));
		assertTrue("the dry run must clear any Central credential", script.contains("unset CENTRAL_TOKEN_USER CENTRAL_TOKEN_PASSWORD"));
	}

	/** The dry run must also pass on a release branch, where the project version is already a release (#1032). */
	@Test
	public void dryRunHandlesAReleaseVersionAndASnapshot() throws Exception {
		String script = read("tools/release/central/dry-run.sh");
		assertTrue(script.contains("*-SNAPSHOT)"));
		assertTrue("a release version must still pass the release check", script.contains("passes on the release version"));
		assertTrue("main's SNAPSHOT refusal is kept", script.contains("cannot be a snapshot"));
	}

	/**
	 * The MCP publish (#1673) is its own manual workflow for mcp-v* tags: same guarded environment and four
	 * secrets, no automatic trigger, the tag check and the dependency check before one upload, and it builds the
	 * MCP module's pom. The core workflow refuses nothing silently: its check-tag run only accepts v* tags.
	 */
	@Test
	public void mcpPublishWorkflowIsAManualRunOnAnMcpTag() throws Exception {
		String yml = read(".github/workflows/maven-central-mcp.yml");
		String on = yml.substring(yml.indexOf("\non:"), yml.indexOf("\npermissions:"));
		assertTrue("dispatched by hand", on.contains("workflow_dispatch:"));
		assertFalse("no release or tag-push trigger", on.contains("release:") || on.contains("push:") || on.contains("tags:"));
		assertTrue(yml.contains("environment: maven-central"));
		assertFalse(yml.contains("secrets: inherit"));
		Set<String> secrets = new HashSet<String>();
		Matcher m = Pattern.compile("secrets\\.([A-Z_]+)").matcher(yml);
		while (m.find()) {
			secrets.add(m.group(1));
		}
		assertEquals(new HashSet<String>(java.util.Arrays.asList("CENTRAL_TOKEN_USER", "CENTRAL_TOKEN_PASSWORD",
				"MAVEN_GPG_PRIVATE_KEY", "MAVEN_GPG_PASSPHRASE")), secrets);
		assertTrue("the MCP workflow passes its own kind", yml.contains("check-tag.sh mcp \"$REF_NAME\""));
		assertFalse("and never the core kind", yml.contains("check-tag.sh core"));
		String core = read(".github/workflows/maven-central.yml");
		assertTrue("the core workflow passes its own kind", core.contains("check-tag.sh core \"$REF_NAME\""));
		assertFalse("and never the MCP kind", core.contains("check-tag.sh mcp"));
		String script = read("tools/release/central/check-tag.sh");
		assertTrue("the kind is a required first argument", script.contains("kind=${1:?"));
		assertTrue("core accepts only v tags and mcp only mcp-v tags",
				script.contains("\"$kind\" = core ] && [[ \"$tag\" =~ ^v") && script.contains("\"$kind\" = mcp ] && [[ \"$tag\" =~ ^mcp-v"));
		int tag = yml.indexOf("check-tag.sh");
		int deps = yml.indexOf("check-deps-on-central.sh mcp/pom.xml");
		int upload = yml.indexOf("MVN_SHIM_RETRIES=0 mvn -B -f mcp/pom.xml -P release -DskipTests deploy");
		assertTrue("tag check, then dependency check, then the one upload", 0 < tag && tag < deps && deps < upload);
		assertEquals("one deploy only", yml.indexOf("-DskipTests deploy"), yml.lastIndexOf("-DskipTests deploy"));
		assertFalse("the version is read from the MCP pom", yml.contains("pom-version.sh pom.xml"));
		assertTrue("the MCP tag check has its own tests in the dry run",
				read("tools/release/central/test-check-tag.sh").contains("release/mcp-1.1.0"));
	}

	/**
	 * The Learning publish (#1482) follows the MCP one: a manual workflow for learning-v* tags in the guarded
	 * environment with the four secrets only; the tag check (its own kind), the version check and the dependency
	 * check come before the uploads; the published POMs are checked; and each module is uploaded once.
	 */
	@Test
	public void learningPublishWorkflowIsAManualRunOnALearningTag() throws Exception {
		String yml = read(".github/workflows/maven-central-learning.yml");
		String on = yml.substring(yml.indexOf("\non:"), yml.indexOf("\npermissions:"));
		assertTrue("dispatched by hand", on.contains("workflow_dispatch:"));
		assertFalse("no release or tag-push trigger", on.contains("release:") || on.contains("push:") || on.contains("tags:"));
		assertTrue(yml.contains("environment: maven-central"));
		assertFalse(yml.contains("secrets: inherit"));
		Set<String> secrets = new HashSet<String>();
		Matcher m = Pattern.compile("secrets\\.([A-Z_]+)").matcher(yml);
		while (m.find()) {
			secrets.add(m.group(1));
		}
		assertEquals(new HashSet<String>(java.util.Arrays.asList("CENTRAL_TOKEN_USER", "CENTRAL_TOKEN_PASSWORD",
				"MAVEN_GPG_PRIVATE_KEY", "MAVEN_GPG_PASSPHRASE")), secrets);
		assertTrue("the Learning workflow passes its own kind", yml.contains("check-tag.sh learning \"$REF_NAME\""));
		assertFalse("and never another kind", yml.contains("check-tag.sh core") || yml.contains("check-tag.sh mcp"));
		for (String other : new String[] { ".github/workflows/maven-central.yml", ".github/workflows/maven-central-mcp.yml" }) {
			assertFalse(other + " never passes the Learning kind", read(other).contains("check-tag.sh learning"));
		}
		assertTrue("learning accepts only learning-v tags",
				read("tools/release/central/check-tag.sh").contains("\"$kind\" = learning ] && [[ \"$tag\" =~ ^learning-v"));
		int tag = yml.indexOf("check-tag.sh learning");
		int deps = yml.indexOf("check-deps-on-central.sh \"$LEARNING_POM\"");
		int poms = yml.indexOf("check-published-pom.sh");
		String upload = "MVN_SHIM_RETRIES=0 mvn -B -f \"$LEARNING_POM\" -P release -DskipTests deploy";
		String uploadIncremental = "MVN_SHIM_RETRIES=0 mvn -B -f \"$INCREMENTAL_POM\" -P release -DskipTests deploy";
		assertTrue("tag check, dependency check, POM check, then the uploads",
				0 < tag && tag < deps && deps < poms && poms < yml.indexOf(upload) && yml.indexOf(upload) < yml.indexOf(uploadIncremental));
		assertEquals("one Learning upload", yml.indexOf(upload), yml.lastIndexOf(upload));
		assertEquals("one incrementalLearning upload", yml.indexOf(uploadIncremental), yml.lastIndexOf(uploadIncremental));
		assertEquals("two deploys in all", 2, yml.split("-DskipTests deploy", -1).length - 1);
		assertFalse("the version is read from the Learning pom, not the core's", yml.contains("pom-version.sh pom.xml"));
		assertTrue("the Learning tag check has its own tests in the dry run",
				read("tools/release/central/test-check-tag.sh").contains("release/learning-1.15.0"));
	}
}
