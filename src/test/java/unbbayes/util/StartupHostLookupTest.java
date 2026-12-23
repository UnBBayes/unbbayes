package unbbayes.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Permission;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.Main;

/**
 * Starting UnBBayes must not look up this computer's name (#2903): on a Mac the name ends in {@code .local}, and the
 * look-up can make macOS ask for access to the local network.
 * <p>
 * Each test starts {@link Main} in its own JVM, with the {@code log4j2.xml} the download ships and {@link Recorder} as its
 * security manager, which Java asks on every {@code InetAddress.getLocalHost()}. So it sees who calls it, in UnBBayes or
 * in any library.
 * <p>
 * Limit: the JVM is headless, so the program ends where the main window would open. What comes after that is not covered:
 * the window itself, loading the plug-ins, the Assistant.
 */
public class StartupHostLookupTest {

	/** Starts a line that names the caller of a look-up. */
	private static final String LOOKUP = "HOST LOOK-UP by ";

	/** How the child JVM ends, long after logging has started: without a display, the main window cannot open. */
	private static final String END = "java.awt.HeadlessException";

	/**
	 * Java's own font code on Linux names a cache file after the host. No program can turn that off, and Linux has no such
	 * prompt; macOS does not have this class.
	 */
	private static final String LINUX_FONTS = "sun.font.FcFontConfiguration";

	/** Allows everything, and prints the caller of each {@code InetAddress.getLocalHost()}, cached answers included. */
	@SuppressWarnings({ "removal", "deprecation" })
	public static class Recorder extends SecurityManager {

		@Override
		public void checkPermission(Permission permission) {
		}

		@Override
		public void checkPermission(Permission permission, Object context) {
		}

		@Override
		public void checkConnect(String host, int port) {
			StackTraceElement[] stack = new Throwable().getStackTrace();
			for (int i = 0; i + 1 < stack.length; i++) {
				if (stack[i].getClassName().equals("java.net.InetAddress") && stack[i].getMethodName().equals("getLocalHost")) {
					System.out.println(LOOKUP + stack[i + 1]);
					return;
				}
			}
		}
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** Starts {@link Main} without a display, with more JVM options if given, and returns who looked up the host name. */
	private List<String> lookUpsOfLaunch(String... options) throws Exception {
		String version = System.getProperty("java.specification.version");
		assumeTrue("Java 24 and later have no security manager",
				version.startsWith("1.") || Integer.parseInt(version) < 24);
		File out = folder.newFile();
		List<String> command = new ArrayList<String>(Arrays.asList(
				System.getProperty("java.home") + File.separator + "bin" + File.separator + "java",
				"-Djava.awt.headless=true", "-Djava.security.manager=" + Recorder.class.getName(),
				"-Duser.home=" + folder.getRoot().getAbsolutePath(), // not the settings of whoever runs the test
				"-Dlog4j2.configurationFile=" + new File("src/assembly/log4j2.xml").getAbsolutePath()));
		command.addAll(Arrays.asList(options));
		command.addAll(Arrays.asList("-cp", System.getProperty("java.class.path"), Main.class.getName()));
		Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(out).start();
		try {
			assertTrue("the launch did not end", process.waitFor(90, TimeUnit.SECONDS));
		} finally {
			process.destroyForcibly();
		}
		String output = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
		assertTrue("the launch did not get as far as the main window: " + output, output.contains(END));
		assertFalse("Log4j could not read its configuration: " + output, output.contains("Error parsing"));
		List<String> lookUps = new ArrayList<String>();
		for (String line : output.split("\\R")) {
			int at = line.indexOf(LOOKUP);
			if (at >= 0 && !line.contains(LINUX_FONTS)) {
				lookUps.add(line.substring(at + LOOKUP.length()));
			}
		}
		return lookUps;
	}

	/** Start-up never asks for the local host's name. */
	@Test(timeout = 120000)
	public void startingDoesNotLookUpTheLocalHostName() throws Exception {
		assertEquals("callers of InetAddress.getLocalHost() at start-up", new ArrayList<String>(), lookUpsOfLaunch());
	}

	/**
	 * Control: with Log4j's own factory the look-up is there and is seen, so the test above can fail. It also shows that
	 * a factory chosen on the command line stays.
	 */
	@Test(timeout = 120000)
	public void theLookUpIsSeenWithLog4jsOwnFactory() throws Exception {
		List<String> lookUps = lookUpsOfLaunch("-D" + LocalHostNameConfigurationFactory.FACTORY_PROPERTY
				+ "=org.apache.logging.log4j.core.config.xml.XmlConfigurationFactory");
		assertTrue("Log4j's own factory no longer looks up the host name, or the check no longer sees it: " + lookUps,
				lookUps.toString().contains("org.apache.logging.log4j"));
	}

	/** A configuration that is not XML still goes to Log4j's own factory, which reads it (and looks up the name). */
	@Test(timeout = 120000)
	public void aPropertiesFileIsLeftToLog4j() throws Exception {
		File file = folder.newFile("log4j2.properties");
		Files.write(file.toPath(), Arrays.asList("appender.console.type = Console", "appender.console.name = console",
				"rootLogger.level = warn", "rootLogger.appenderRef.console.ref = console"), StandardCharsets.UTF_8);
		List<String> lookUps = lookUpsOfLaunch("-Dlog4j2.configurationFile=" + file.getAbsolutePath()); // the last one counts
		assertTrue("not read by Log4j's own factory: " + lookUps, lookUps.toString().contains("org.apache.logging.log4j"));
	}
}
