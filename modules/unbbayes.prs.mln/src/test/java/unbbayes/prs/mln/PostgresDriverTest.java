package unbbayes.prs.mln;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Issue #653: the plug-in carries a current PostgreSQL driver (42.x, which logs in with scram-sha-256 passwords),
 * not the old 8.4 one. No server needed.
 */
public class PostgresDriverTest {

	/** The driver the plug-in is built and tested with is 42 or later. */
	@Test
	public void driverOnTheClassPathIs42OrLater() throws Exception {
		java.sql.Driver driver = (java.sql.Driver) Class.forName("org.postgresql.Driver").newInstance();
		assertTrue("driver " + driver.getMajorVersion() + "." + driver.getMinorVersion(),
				driver.getMajorVersion() >= 42);
	}

	/** plugin.xml, which lists the jars the plug-in loads, names a 42.x driver jar, and no 8.4 one. */
	@Test
	public void pluginLoadsThe42Driver() throws IOException {
		// the tests run in the module's folder
		String manifest = read("plugins/unbbayes.prs.mln/plugin.xml");
		Matcher m = Pattern.compile("path=\"lib/postgresql-(\\d+)\\.[^\"]*\\.jar\"").matcher(manifest);
		assertTrue("plugin.xml names a postgresql jar", m.find());
		assertTrue("plugin.xml: " + m.group(), Integer.parseInt(m.group(1)) >= 42);
		assertFalse(manifest.contains("postgresql-8."));
	}

	/** The old driver jar is gone from the jars the ZIP copies into lib/, and the assembly adds the 42.x one. */
	@Test
	public void zipCarriesNoOldDriver() throws IOException {
		File[] shipped = new File("plugins/unbbayes.prs.mln/tuffy_lib").listFiles();
		for (File jar : shipped) {
			assertFalse(jar.getName(), jar.getName().startsWith("postgresql-"));
		}
		assertTrue("dist.xml adds the driver from the pom", read("dist.xml").contains("org.postgresql:postgresql"));
	}

	private static String read(String path) throws IOException {
		return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
	}
}
