package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Set;
import java.util.TreeSet;

import org.java.plugin.ObjectFactory;
import org.java.plugin.PluginManager;
import org.java.plugin.PluginManager.PluginLocation;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.standard.StandardPluginLocation;
import org.junit.Test;

/**
 * The descriptor of this plug-in must be accepted by the core's descriptor (issue #554).
 *
 * <p>JPF validates every extension against the {@code parameter-def}s of its extension point, and leaves
 * out an extension that uses a parameter the point does not declare. The panels would then silently be
 * missing, with no error, in every language. So this test registers the descriptor that ships with the core
 * ({@code plugins/unbbayes.core}) and this plug-in's own, and checks that each of the three panels the plug-in
 * declares (the plain NoisyMax one is commented out in its descriptor) is connected to the {@code ProbabilityFunctionPanel} extension point. It fails if the plug-in uses a parameter
 * (such as {@code resourceBundle}) that the core's descriptor does not declare.</p>
 */
public class NoisyMaxDescriptorTest {

	private static final String CORE = "unbbayes.util.extension.core";

	@Test(timeout = 60000)
	public void everyNoisyPanelIsConnectedToTheCoreExtensionPoint() throws Exception {
		File module = new File(System.getProperty("basedir", ".")).getCanonicalFile();
		File coreDescriptor = new File(module, "../../plugins/unbbayes.core").getCanonicalFile();
		File pluginDescriptor = new File(module, "plugins/unbbayes.prs.bn.inference.extension.NoisyMax");
		assertTrue("missing " + coreDescriptor, new File(coreDescriptor, "plugin.xml").isFile());
		assertTrue("missing " + pluginDescriptor, new File(pluginDescriptor, "plugin.xml").isFile());

		PluginManager manager = ObjectFactory.newInstance().createManager();
		manager.publishPlugins(new PluginLocation[] { StandardPluginLocation.create(coreDescriptor),
				StandardPluginLocation.create(pluginDescriptor) });

		ExtensionPoint point = manager.getRegistry().getExtensionPoint(CORE, "ProbabilityFunctionPanel");
		Set<String> connected = new TreeSet<String>();
		for (Extension extension : point.getConnectedExtensions()) {
			connected.add(extension.getId());
		}
		for (String panel : new String[] { "NoisyMinMaxXORAdd", "NoisyAverage", "Noisy OR+/OR-" }) {
			assertTrue("the panel " + panel + " is not connected (JPF rejects an undeclared parameter); connected: "
					+ connected, connected.contains(panel));
		}
	}

	/**
	 * The plug-in must require a core that has the {@code resourceBundle} parameter-def (#1250). With an older
	 * import, a user whose core lacks the parameter gets JPF's tabs that silently vanish instead of its "missing
	 * dependency" error. So the imported core version is at least 4.48.85, the first core with the parameter, and
	 * not newer than the descriptor of the core in this repository (JPF would refuse the plug-in in dev runs).
	 */
	@Test
	public void requiresACoreThatHasTheResourceBundleParameter() throws Exception {
		File module = new File(System.getProperty("basedir", ".")).getCanonicalFile();
		String imported = attribute(new File(module, "plugins/unbbayes.prs.bn.inference.extension.NoisyMax/plugin.xml"),
				"<import plugin-id=\"" + CORE + "\" plugin-version=\"");
		String core = attribute(new File(module, "../../plugins/unbbayes.core/plugin.xml"),
				"<plugin id=\"" + CORE + "\" version=\"");
		assertTrue("imports core " + imported + ", older than 4.48.85 (no resourceBundle parameter-def)",
				compare(imported, "4.48.85") >= 0);
		assertTrue("imports core " + imported + ", newer than the core descriptor " + core, compare(imported, core) <= 0);
	}

	/** The text after {@code prefix} up to the next quote, in the file. */
	private static String attribute(File file, String prefix) throws java.io.IOException {
		String text = new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
		int start = text.indexOf(prefix);
		assertTrue(file + " has " + prefix, start >= 0);
		start += prefix.length();
		return text.substring(start, text.indexOf('"', start));
	}

	/** Compares two dotted numeric versions ({@code major.features.bugs}) part by part. */
	private static int compare(String a, String b) {
		String[] x = a.split("\\."), y = b.split("\\.");
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int u = i < x.length ? Integer.parseInt(x[i]) : 0, v = i < y.length ? Integer.parseInt(y[i]) : 0;
			if (u != v) {
				return Integer.compare(u, v);
			}
		}
		return 0;
	}
}
