package unbbayes.build;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

/**
 * Keeps {@code mvn_lib/} of the Protégé plug-in down to the jars its build uses (issue #216, SourceForge bug 99).
 * <p>
 * The only reader of {@code mvn_lib/} is the sub-project {@code protege-libs}: its {@code pom.xml} installs some
 * of the jars there into the local Maven repository under the {@code guess:*} coordinates the plug-in's pom uses.
 * Every other file in the folder was a leftover of the old manual {@code mvn install:install-file} set-up
 * (Protégé 3.2, PowerLoom, JPF, an UnBBayes 4.1 jar, HermiT and OWL API source copies): the build takes those
 * from {@code unbbayes.prs.mebn}'s in-project repository, from Maven Central or from
 * {@code src/test/resources/protege} instead, so the copies only made the checkout bigger.
 * <p>
 * The test reads every {@code ${jars.dir}/mvn_lib/...} path from {@code protege-libs/pom.xml} and checks that the
 * folder holds exactly those files: a leftover fails it, and so does a path the pom names but the folder lacks.
 */
public class MvnLibHasOnlyInstalledJarsTest {

	/** The folder this test guards, relative to the module (Surefire runs tests in the module's folder). */
	static final Path MVN_LIB = Paths.get("mvn_lib");

	/** The pom that installs jars from {@link #MVN_LIB}. */
	static final Path PROTEGE_LIBS_POM = Paths.get("protege-libs", "pom.xml");

	/** A {@code <file>} entry of the install plug-in that points into {@code mvn_lib/}; group 1 is the path inside it. */
	private static final Pattern MVN_LIB_FILE = Pattern.compile("<file>\\$\\{jars\\.dir\\}/mvn_lib/([^<]+)</file>");

	/**
	 * Every file under {@code mvn_lib/} is installed by {@code protege-libs}, and every file it installs from there
	 * exists.
	 *
	 * @throws IOException if the pom or the folder cannot be read
	 */
	@Test
	public void mvnLibHoldsExactlyTheJarsProtegeLibsInstalls() throws IOException {
		assertTrue("run from the module folder: " + PROTEGE_LIBS_POM.toAbsolutePath(), Files.isRegularFile(PROTEGE_LIBS_POM));
		Set<String> installed = installedFromMvnLib(new String(Files.readAllBytes(PROTEGE_LIBS_POM), StandardCharsets.UTF_8));
		assertFalse("protege-libs/pom.xml installs no jar from mvn_lib", installed.isEmpty());
		assertEquals("mvn_lib/ should hold only the jars protege-libs/pom.xml installs (#216): "
				+ "remove leftovers, or add a new jar to that pom", installed, filesIn(MVN_LIB));
	}

	/**
	 * The parser finds the paths of {@code <file>} entries under {@code mvn_lib/} and ignores the others.
	 */
	@Test
	public void readsOnlyMvnLibPathsFromThePom() {
		String pom = "<file>${jars.dir}/mvn_lib/a/b.jar</file>\n"
				+ "<file>${jars.dir}/src/test/resources/protege/c.jar</file>\n"
				+ "<file>${jars.dir}/mvn_lib/d.jar</file>";
		Set<String> expected = new TreeSet<>();
		expected.add("a/b.jar");
		expected.add("d.jar");
		assertEquals(expected, installedFromMvnLib(pom));
	}

	/**
	 * @param pom the text of {@code protege-libs/pom.xml}
	 * @return the paths, relative to {@code mvn_lib/} and with {@code /} separators, of the files it installs from there
	 */
	static Set<String> installedFromMvnLib(String pom) {
		Set<String> paths = new TreeSet<>();
		Matcher matcher = MVN_LIB_FILE.matcher(pom);
		while (matcher.find()) {
			paths.add(matcher.group(1).trim());
		}
		return paths;
	}

	/**
	 * @param folder a folder
	 * @return the regular files under it, relative to it and with {@code /} separators; ".DS_Store" files of macOS
	 *         Finder are skipped, as git ignores them too
	 * @throws IOException if the folder cannot be walked
	 */
	static Set<String> filesIn(Path folder) throws IOException {
		try (Stream<Path> walk = Files.walk(folder)) {
			return walk.filter(Files::isRegularFile)
					.filter(p -> !".DS_Store".equals(p.getFileName().toString()))
					.map(p -> folder.relativize(p).toString().replace(File.separatorChar, '/'))
					.collect(Collectors.toCollection(TreeSet::new));
		}
	}
}
