package unbbayes.gui.umpst;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * The UMP-ST plug-in installed from its ZIP finds JavaHelp and its help set (#510).
 * <p>
 * The core dropped JavaHelp in #449. This plug-in still opens its own JavaHelp help set, and its main panel
 * refers to {@code javax.help} classes, so without the jar the UMP-ST window opens empty. The ZIP must
 * carry the JavaHelp jar and declare it in {@code plugin.xml}, and the plug-in jar must hold the help set.
 */
public class UmpstPackagingTest {

	/** The help set the Help menu and the right-click help open. */
	@Test
	public void theHelpSetIsInThePluginJar() {
		assertNotNull("/help/UMPHelp/ump.hs must be a resource of the plug-in jar",
				UmpstPackagingTest.class.getResource("/help/UMPHelp/ump.hs"));
		assertNotNull("/help/UMPHelp/ump.jhm must be a resource of the plug-in jar",
				UmpstPackagingTest.class.getResource("/help/UMPHelp/ump.jhm"));
	}

	/** {@code dist.xml} puts the JavaHelp jar in the ZIP's {@code lib/} folder. */
	@Test
	public void theZipCarriesJavaHelp() throws Exception {
		String dist = read("dist.xml");
		assertTrue("dist.xml must include javax.help:javahelp in a dependencySet",
				dist.contains("<include>javax.help:javahelp</include>"));
	}

	/** {@code plugin.xml} declares that jar, so the plug-in's class loader can load {@code javax.help}. */
	@Test
	public void thePluginDeclaresJavaHelp() throws Exception {
		String plugin = read("plugins/unbbayes.umpst/plugin.xml");
		assertTrue("plugin.xml must declare lib/javahelp-2.0.02.jar as a code library",
				plugin.matches("(?s).*<library[^>]*path=\"lib/javahelp-2\\.0\\.02\\.jar\"[^>]*type=\"code\".*"));
	}

	/** Reads a file of this module (Maven runs the tests in the module's folder). */
	private static String read(String path) throws Exception {
		File file = new File(path);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}
}
