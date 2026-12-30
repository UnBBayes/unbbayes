package unbbayes.gui.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The exports and opens that UnBBayes needs from Java reach it however it is started (#3359). */
public class RestarterTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** <code>java -cp</code> would not read the manifest, so a program started from its jar starts again from it. */
	@Test
	public void startedFromItsJarItStartsFromItAgain() throws IOException {
		File jar = jar("unbbayes-5.jar", "unbbayes.Main");

		List<String> command = command(jar.getPath());

		assertEquals(Arrays.asList("-jar", jar.getPath()), command.subList(command.size() - 2, command.size()));
	}

	/** Any other class path, as in an IDE, is kept as it is. */
	@Test
	public void anotherClassPathIsKept() throws IOException {
		File other = jar("harness.jar", "org.example.Main");

		for (String classes : Arrays.asList(other.getPath(), "classes", "a.jar" + File.pathSeparator + "b.jar")) {
			List<String> command = command(classes);

			assertEquals(Arrays.asList("-cp", classes, "unbbayes.Main"), command.subList(command.size() - 3, command.size()));
		}
	}

	/** The desktop packages don't use the manifest, so their script has to give every export and open that it names. */
	@Test
	public void theDesktopPackagesGiveWhatTheManifestNames() throws IOException {
		String pom = read("pom.xml");
		String script = read("tools/release/desktop/package.sh");

		int found = 0;
		for (String kind : Arrays.asList("Add-Exports", "Add-Opens")) {
			Matcher entry = Pattern.compile("<" + kind + ">(.*?)</" + kind + ">").matcher(pom);
			assertTrue(kind, entry.find());
			for (String each : entry.group(1).trim().split("\\s+")) {
				String option = "--" + kind.toLowerCase(java.util.Locale.ROOT) + "=" + each + "=ALL-UNNAMED";
				assertTrue("package.sh doesn't give " + option, script.contains(option));
				found++;
			}
		}
		assertTrue("FlatLaf's native library", pom.contains("<Enable-Native-Access>ALL-UNNAMED</Enable-Native-Access>"));
		assertTrue(script.contains("--enable-native-access=ALL-UNNAMED"));
		assertTrue("Protégé's window layout", pom.contains("java.xml/com.sun.org.apache.xml.internal.serialize</Add-Exports>"));
		assertEquals(4, found);
	}

	private static List<String> command(String classes) {
		Properties system = new Properties();
		system.setProperty("java.home", System.getProperty("java.home"));
		system.setProperty("java.class.path", classes);
		return Restarter.getCommand(system, Collections.<String> emptyList());
	}

	private File jar(String name, String mainClass) throws IOException {
		Manifest manifest = new Manifest();
		manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, mainClass);
		File file = folder.newFile(name);
		new JarOutputStream(new FileOutputStream(file), manifest).close();
		return file;
	}

	private static String read(String file) throws IOException {
		return new String(Files.readAllBytes(new File(file).toPath()), StandardCharsets.UTF_8);
	}
}
