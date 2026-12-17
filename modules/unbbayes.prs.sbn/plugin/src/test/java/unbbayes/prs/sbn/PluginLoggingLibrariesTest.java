package unbbayes.prs.sbn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * The SBN plug-in ZIP brings its own SLF4J and Log4j 2 (#2334).
 * <p>
 * The plug-in's classes log through SLF4J (for example {@link OpinionTableBuilder}). Main's core has had SLF4J and
 * Log4j 2 in its lib folder since #1735, but the released core 4.49.0, which plugins-p2 runs on, has neither: there the
 * plug-in failed with {@code NoClassDefFoundError: org/slf4j/LoggerFactory}. The ZIP's {@code lib/} folder (dist.xml)
 * must therefore hold slf4j-api, log4j-api, log4j-core and the log4j-slf4j2-impl binding, at the versions the root POM
 * pins, and {@code plugin.xml} must declare each of them, or JPF does not put them on the plug-in's class path. JPF asks
 * the core's class loader first, so on a core that has these jars its own copies are used.
 * <p>
 * The log4j-1.2-api bridge must stay out: {@code IterativeJunctionTreeSBNAlgorithm} overrides the core's
 * {@code setLogger(org.apache.log4j.Logger)}, so both must see the core's {@code org.apache.log4j} (#319).
 */
public class PluginLoggingLibrariesTest {

	/** The plug-in module, where Maven runs the tests. */
	private static final File MODULE = new File(".");

	/** The plug-in manifest that goes into the ZIP. */
	private static final File PLUGIN_XML = new File(MODULE, "plugins/unbbayes.prs.sbn/plugin.xml");

	/** The assembly descriptor of the ZIP. */
	private static final File DIST_XML = new File(MODULE, "dist.xml");

	/** The root POM, which pins slf4j.version and log4j2.version for every module. */
	private static final File ROOT_POM = new File(MODULE, "../../../pom.xml");

	/**
	 * Every SLF4J and Log4j 2 jar the plug-in needs is a library of {@code plugin.xml}, at the root POM's version.
	 */
	@Test
	public void pluginXmlDeclaresSlf4jAndItsLog4j2Binding() throws IOException {
		String slf4j = property(read(ROOT_POM), "slf4j.version");
		String log4j2 = property(read(ROOT_POM), "log4j2.version");
		List<String> libraries = libraryPaths(read(PLUGIN_XML));

		assertTrue(libraries.contains("lib/slf4j-api-" + slf4j + ".jar"), "slf4j-api " + slf4j + " in " + libraries);
		assertTrue(libraries.contains("lib/log4j-api-" + log4j2 + ".jar"), "log4j-api " + log4j2 + " in " + libraries);
		assertTrue(libraries.contains("lib/log4j-core-" + log4j2 + ".jar"), "log4j-core " + log4j2 + " in " + libraries);
		assertTrue(libraries.contains("lib/log4j-slf4j2-impl-" + log4j2 + ".jar"),
				"log4j-slf4j2-impl " + log4j2 + " in " + libraries);
	}

	/**
	 * One SLF4J binding, and no log4j 1.2 bridge or log4j 1.2 itself: those come from the core.
	 */
	@Test
	public void pluginXmlHasOneBindingAndNoLog4j12() throws IOException {
		List<String> libraries = libraryPaths(read(PLUGIN_XML));
		long bindings = libraries.stream()
				.filter(p -> p.contains("slf4j2-impl") || p.contains("slf4j-simple") || p.contains("slf4j-reload4j")
						|| p.contains("slf4j-log4j12") || p.contains("logback-classic"))
				.count();
		assertEquals(1, bindings, "SLF4J bindings in " + libraries);
		assertFalse(libraries.stream().anyMatch(p -> p.contains("log4j-1.2-api") || p.matches("lib/log4j-1\\..*")),
				"no log4j 1.2 or its bridge in " + libraries);
	}

	/**
	 * The assembly puts those jars into {@code lib/}: it no longer drops every org.slf4j and org.apache.logging.log4j
	 * artifact, and it still drops the log4j-1.2-api bridge.
	 */
	@Test
	public void distXmlShipsSlf4jAndLog4j2ButNotTheBridge() throws IOException {
		String dist = read(DIST_XML);
		assertFalse(dist.contains("<exclude>org.slf4j:*</exclude>"), "dist.xml must not drop SLF4J");
		assertFalse(dist.contains("<exclude>org.apache.logging.log4j:*</exclude>"), "dist.xml must not drop Log4j 2");
		assertTrue(dist.contains("<exclude>org.apache.logging.log4j:log4j-1.2-api</exclude>"),
				"dist.xml must drop the log4j-1.2-api bridge");
	}

	/**
	 * The plug-in jar carries no Log4j 2 configuration. With Log4j 2 in its own lib/, a log4j2.xml inside the jar is the
	 * configuration Log4j 2 finds on the released core 4.49.0, which has none: the old one, at debug level, printed SBN's
	 * debug and warning lines in UnBBayes. The tests' configuration is src/test/resources/log4j2-test.xml.
	 */
	@Test
	public void jarCarriesNoLog4j2Configuration() {
		File resources = new File(MODULE, "src/main/resources");
		String[] configs = resources.list((dir, name) -> name.startsWith("log4j2") || name.startsWith("log4j-test"));
		assertEquals(0, configs == null ? 0 : configs.length,
				"Log4j 2 configuration in src/main/resources: " + java.util.Arrays.toString(configs));
	}

	/** The whole file as UTF-8 text. */
	private static String read(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	/** The value of {@code <name>value</name>} in a POM's properties. */
	private static String property(String pom, String name) {
		Matcher m = Pattern.compile("<" + Pattern.quote(name) + ">([^<]+)</" + Pattern.quote(name) + ">").matcher(pom);
		assertTrue(m.find(), name + " in the root POM");
		return m.group(1).trim();
	}

	/** The path of every {@code <library>} of a plug-in manifest, outside comments, in order. */
	private static List<String> libraryPaths(String pluginXml) {
		String code = pluginXml.replaceAll("(?s)<!--.*?-->", "");
		Matcher m = Pattern.compile("<library\\b[^>]*\\bpath=\"([^\"]+)\"").matcher(code);
		List<String> paths = new ArrayList<>();
		while (m.find()) {
			paths.add(m.group(1));
		}
		return paths;
	}
}
