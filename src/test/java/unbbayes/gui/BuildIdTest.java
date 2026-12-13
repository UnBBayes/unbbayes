package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Properties;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * The Build ID of Help &gt; About is stamped at build time (#1402), not hard-coded: the packaged
 * {@code application.properties} (the filtered copy Maven puts on the class path) holds a current id of the form
 * {@code yyyyMMdd-HHmm-<short commit or "unknown">}, never the old {@code 20211106-01}; the source file keeps the
 * {@code ${build.id}} placeholder; and the About dialog shows a readable text when the placeholder is unfiltered.
 */
public class BuildIdTest {

	/** UTC build time, then the short git commit (7 to 40 hex digits) or "unknown". */
	private static final Pattern ID = Pattern.compile("\\d{8}-\\d{4}-(?:[0-9a-f]{7,40}|unknown)");

	/** The packaged (filtered) application.properties, read from the class path as the application does. */
	private static Properties packaged() throws IOException {
		Properties properties = new Properties();
		InputStream in = BuildIdTest.class.getResourceAsStream("/application.properties");
		try {
			properties.load(in);
		} finally {
			in.close();
		}
		return properties;
	}

	/** The packaged id is stamped: not the old constant, and of the expected shape. */
	@Test
	public void packagedBuildIdIsStamped() throws IOException {
		String id = packaged().getProperty("buildId");
		assertFalse("the 2021 constant is gone", id.contains("20211106-01"));
		assertTrue("build id '" + id + "' matches yyyyMMdd-HHmm-<commit|unknown>", ID.matcher(id).matches());
	}

	/** Filtering touched only the id: the version line is still there and nothing else was rewritten. */
	@Test
	public void packagedFileKeepsItsOtherProperties() throws IOException {
		Properties properties = packaged();
		assertFalse(properties.getProperty("version", "").isEmpty());
		assertEquals("unbbayes.util.extension.core",
				properties.getProperty("unbbayes.util.extension.manager.UnBBayesPluginContextHolder.pluginCoreID"));
	}

	/** The source file holds the placeholder, so no later edit can bring a fixed id back. */
	@Test
	public void sourceFileHoldsThePlaceholder() throws IOException {
		String source = new String(Files.readAllBytes(new File("src/main/resources/application.properties").toPath()),
				StandardCharsets.UTF_8);
		assertTrue(source.contains("buildId=${build.id}"));
		assertFalse(source.contains("20211106-01"));
	}

	/** An unfiltered placeholder (run from an IDE) or an empty value shows as "development"; a real id is kept. */
	@Test
	public void aboutDialogShowsReadableText() {
		assertEquals("development", AboutPane.displayBuildId("${build.id}"));
		assertEquals("development", AboutPane.displayBuildId(""));
		assertEquals("development", AboutPane.displayBuildId(null));
		assertEquals("20261212-0907-abc1234", AboutPane.displayBuildId(" 20261212-0907-abc1234 "));
	}

	/** The build-from-source instructions pass the commit, so a hand-built zip does not say "unknown" (#1402 review). */
	@Test
	public void buildInstructionsPassTheGitCommit() throws IOException {
		for (String file : new String[] { "README.txt", "README.md", "docs/get-started/install.md", "docs/pt/instalar.md" }) {
			String text = new String(Files.readAllBytes(new File(file).toPath()), StandardCharsets.UTF_8);
			assertTrue(file + " builds the zip with -Dgit.commit",
					text.contains("-Dgit.commit=\"$(git rev-parse --short HEAD)\" package assembly:single"));
		}
	}
}
