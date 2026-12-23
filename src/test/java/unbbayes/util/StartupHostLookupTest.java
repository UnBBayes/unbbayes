package unbbayes.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
 * Each test starts {@link Main} in its own JVM, with the {@code log4j2.xml} the download ships, and reads which classes
 * the JVM loaded. {@code InetAddress} loads {@value #LOOKUP_CLASS} only to keep the answer of
 * {@code InetAddress.getLocalHost()}, so its absence means that nobody asked, neither UnBBayes nor a library. The JVM
 * is headless: logging starts, then the main window cannot open and the program ends. No window shows.
 */
public class StartupHostLookupTest {

	/** Loaded by the first call of {@code InetAddress.getLocalHost()}, since Java 9. */
	private static final String LOOKUP_CLASS = "java.net.InetAddress$CachedLocalHost";

	/** Loaded once Log4j has a configuration: shows that the launch got as far as the look-up. */
	private static final String LOGGING_CLASS = "org.apache.logging.log4j.core.config.xml.XmlConfiguration";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** Starts {@link Main} without a display, with more JVM options if given, and returns the classes it loaded. */
	private String classesLoadedByLaunch(String... options) throws Exception {
		assumeFalse("Java 8 has no class that shows the look-up", System.getProperty("java.version").startsWith("1."));
		File out = folder.newFile();
		List<String> command = new ArrayList<String>(Arrays.asList(
				System.getProperty("java.home") + File.separator + "bin" + File.separator + "java",
				"-Djava.awt.headless=true", "-verbose:class",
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
		String classes = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
		assertTrue("the launch did not get as far as reading log4j2.xml", classes.contains(LOGGING_CLASS));
		return classes;
	}

	/** Start-up never asks for the local host's name. */
	@Test(timeout = 120000)
	public void startingDoesNotLookUpTheLocalHostName() throws Exception {
		assertFalse("something called InetAddress.getLocalHost() at start-up",
				classesLoadedByLaunch().contains(LOOKUP_CLASS));
	}

	/**
	 * Control: with Log4j's own factory the look-up is there and is seen, so the test above can fail. It also shows that
	 * a factory chosen on the command line stays.
	 */
	@Test(timeout = 120000)
	public void theLookUpIsSeenWithLog4jsOwnFactory() throws Exception {
		assertTrue("Log4j's own factory no longer looks up the host name, or the check no longer sees it",
				classesLoadedByLaunch("-D" + LocalHostNameConfigurationFactory.FACTORY_PROPERTY
						+ "=org.apache.logging.log4j.core.config.xml.XmlConfigurationFactory").contains(LOOKUP_CLASS));
	}
}
