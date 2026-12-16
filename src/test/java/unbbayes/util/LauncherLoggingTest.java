package unbbayes.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.io.HeadlessLoadTest;

/**
 * What a user sees on the terminal when UnBBayes starts from the dist ZIP (issue #1851): nothing.
 * <p>
 * Core 4.49.0 printed three {@code log4j:WARN} lines at launch because log4j 1.2 had no configuration on the
 * class path (#1735 replaced it). A first-time user must see no warning they did not cause, so this test runs the
 * program the way the launchers do, with the {@code log4j2.xml} the ZIP ships passed as
 * {@code -Dlog4j2.configurationFile}, loads the plug-ins and a network (the logging that happens at start-up), and
 * requires that nothing reaches stderr. The default configuration sends warnings and errors to stderr, so any
 * line there is a warning or an error the user would see.
 */
public class LauncherLoggingTest {

	/** The configuration the dist ZIP ships next to the launchers (src/assembly/dist.xml). */
	private static final File DIST_CONFIG = new File("src/assembly/log4j2.xml");

	/** Lines a launch may print on stderr although they are not UnBBayes's: the JVM's notice of JAVA_TOOL_OPTIONS. */
	private static final Pattern NOT_OURS = Pattern.compile("^Picked up (JAVA_TOOL_OPTIONS|_JAVA_OPTIONS|JDK_JAVA_OPTIONS):.*");

	/** What stderr of a child JVM held, line by line, without the notices the JVM adds itself. */
	private static List<String> stderrOfLaunch(String configurationFile) throws Exception {
		String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
		File err = File.createTempFile("launch", ".err");
		try {
			ProcessBuilder builder = new ProcessBuilder(java, "-Djava.awt.headless=true",
					"-Dlog4j2.configurationFile=" + configurationFile, "-cp", System.getProperty("java.class.path"),
					HeadlessLoadTest.class.getName(), new File("examples/bn/net/asia.net").getAbsolutePath());
			builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
			builder.redirectError(err);
			builder.environment().remove("DISPLAY");
			Process process = builder.start();
			assertTrue("child JVM did not finish", process.waitFor(90, TimeUnit.SECONDS));
			assertEquals("child JVM failed", 0, process.exitValue());
			List<String> lines = new ArrayList<String>();
			for (String line : Files.readAllLines(err.toPath(), StandardCharsets.UTF_8)) {
				if (!line.trim().isEmpty() && !NOT_OURS.matcher(line).matches()) {
					lines.add(line);
				}
			}
			return lines;
		} finally {
			err.delete();
		}
	}

	/** A launch with the ZIP's own configuration prints nothing: no log4j warning, no WARN or ERROR line. */
	@Test(timeout = 120000)
	public void aLaunchWithTheShippedConfigurationPrintsNothing() throws Exception {
		assertTrue("the ZIP's log4j2.xml must exist", DIST_CONFIG.isFile());
		List<String> lines = stderrOfLaunch(DIST_CONFIG.getAbsolutePath());
		assertEquals("a first launch must print no warning or error, but printed: " + lines, 0, lines.size());
	}

	/**
	 * Control for the test above: a launch whose configuration file does not exist does print on stderr, so the
	 * check can fail (an empty stderr is not just a broken capture).
	 */
	@Test(timeout = 120000)
	public void aMissingConfigurationIsSeenOnStderr() throws Exception {
		File missing = new File(DIST_CONFIG.getParentFile(), "does-not-exist-log4j2.xml");
		List<String> lines = stderrOfLaunch(missing.getAbsolutePath());
		assertFalse("log4j 2 reports a configuration it cannot read; the capture must show it", lines.isEmpty());
	}

	/** The launchers hand the shipped configuration to the JVM, so a user never runs without it. */
	@Test
	public void bothLaunchersPassTheShippedConfiguration() throws IOException {
		for (String launcher : new String[] { "src/assembly/unbbayes.sh", "src/assembly/unbbayes.bat" }) {
			String text = new String(Files.readAllBytes(new File(launcher).toPath()), StandardCharsets.UTF_8);
			assertTrue(launcher + " must pass -Dlog4j2.configurationFile", text.contains("-Dlog4j2.configurationFile="));
		}
		String dist = new String(Files.readAllBytes(new File("src/assembly/dist.xml").toPath()), StandardCharsets.UTF_8);
		assertTrue("dist.xml must put log4j2.xml in the ZIP", dist.contains("<include>log4j2.xml</include>"));
	}

	/** The shipped configuration is quiet: the root logger takes warnings and errors only, never debug or info. */
	@Test
	public void theShippedConfigurationLogsWarningsAndErrorsOnly() throws IOException {
		String xml = new String(Files.readAllBytes(DIST_CONFIG.toPath()), StandardCharsets.UTF_8);
		assertTrue(xml, xml.contains("<Root level=\"warn\">"));
	}
}
