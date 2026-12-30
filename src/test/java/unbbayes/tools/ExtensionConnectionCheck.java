package unbbayes.tools;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.ParameterMultiplicity;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginRegistry;

import unbbayes.util.extension.loader.PluginLoaders;

/**
 * Checks that the plug-in loader connects every extension that a {@code plugin.xml} of this repository declares (issue #1249).
 *
 * <p>The loader (UnBBayes' own, or JPF with {@code -Dunbbayes.plugin.loader=jpf}) validates each extension against the
 * {@code parameter-def}s of its extension point and <em>leaves out</em> one that uses an undeclared parameter or breaks a multiplicity: no error, the panel, menu
 * entry or algorithm is just not offered. Pull request #645 lost three Noisy-MAX tabs this way with every test
 * green. This class does what UnBBayes does when it starts: it registers the core's shipped descriptor
 * ({@code plugins/unbbayes.core}) together with the descriptors of one {@code plugins} folder at a time (the
 * core's own, and each module's, including the nested ones such as {@code unbbayes.pomc/pomcPlugin}), and
 * reports every extension that is not in {@link ExtensionPoint#getConnectedExtensions()} of its point, with the
 * reason: the undeclared parameter, or the multiplicity it breaks. A module's own copy of the core descriptor is
 * a pinned stand-in (see {@link PluginDescriptorCheck}, #475) and is replaced by the core's shipped one, which is
 * what the plug-in meets in a download.</p>
 *
 * <p>Problems are keyed {@code extension <path of plugin.xml> <extension id> <plugin id>:<point id>},
 * {@code point <path> <extension id> <plugin id>:<point id>} (the point does not exist in the registered
 * plug-ins) or {@code register <path>} (the descriptor does not even load), and {@link #main} compares them
 * with {@code tools/plugin-check/extension-baseline.txt}: a new problem fails, and so does a listed one that is
 * gone, so the list only shrinks (the pattern of {@code descriptor-baseline.txt}, #332).</p>
 */
public class ExtensionConnectionCheck {

	/** Path of the core's shipped descriptor, from the repository root. */
	static final String CORE_DESCRIPTOR = "plugins/unbbayes.core/plugin.xml";

	/**
	 * @param root the repository root
	 * @return problem key to the reason, sorted; empty if every extension is connected
	 */
	public static Map<String, String> check(File root) throws Exception {
		Map<String, String> problems = new TreeMap<String, String>();
		File core = new File(root, CORE_DESCRIPTOR);
		for (File folder : pluginsFolders(root)) {
			PluginRegistry registry = PluginLoaders.newRegistry();
			Map<String, String> pathOfPluginId = new HashMap<String, String>();
			List<File> descriptors = new ArrayList<File>();
			descriptors.add(core);
			File[] dirs = folder.listFiles();
			if (dirs != null) {
				java.util.Arrays.sort(dirs);
				for (File dir : dirs) {
					File xml = new File(dir, "plugin.xml");
					if (xml.isFile() && !xml.equals(core) && !dir.getName().equals("unbbayes.core")) {
						descriptors.add(xml);
					}
				}
			}
			for (File xml : descriptors) {
				try {
					Map<String, org.java.plugin.registry.Identity> ids = registry.register(new URL[] { xml.toURI().toURL() });
					if (ids.isEmpty() && !idAlreadyRegistered(registry, xml)) {
						// A file that is not taken as a plug-in manifest registers nothing.
						// (A second file with an id that is already registered is a duplicate: descriptor-baseline.txt, #332.)
						problems.put("register " + relative(root, xml), "the loader registered no plug-in from this file");
					}
					for (org.java.plugin.registry.Identity id : ids.values()) {
						pathOfPluginId.put(id.getId(), relative(root, xml));
					}
				} catch (Throwable t) {
					problems.put("register " + relative(root, xml), String.valueOf(t.getMessage()));
				}
			}
			for (PluginDescriptor plugin : registry.getPluginDescriptors()) {
				String path = pathOfPluginId.get(plugin.getId());
				if (path == null) {
					continue;
				}
				for (Extension extension : plugin.getExtensions()) {
					String where = extension.getExtendedPluginId() + ":" + extension.getExtendedPointId();
					String key = path + " " + extension.getId() + " " + where;
					ExtensionPoint point;
					try {
						point = registry.getExtensionPoint(extension.getExtendedPluginId(), extension.getExtendedPointId());
					} catch (IllegalArgumentException e) {
						problems.put("point " + key, "no such extension point among the registered plug-ins");
						continue;
					}
					if (!point.getConnectedExtensions().contains(extension)) {
						problems.put("extension " + key, reason(extension, point));
					}
				}
			}
		}
		return problems;
	}

	/** True if the {@code id} the descriptor declares is already in the registry, so the first file with it was taken. */
	private static boolean idAlreadyRegistered(PluginRegistry registry, File xml) throws IOException {
		String text = new String(Files.readAllBytes(xml.toPath()), StandardCharsets.UTF_8);
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("<plugin\\s[^>]*?\\bid=\"([^\"]+)\"").matcher(text);
		return m.find() && registry.isPluginDescriptorAvailable(m.group(1));
	}

	/** Why the loader leaves {@code extension} out of {@code point}: the parameter it uses without declaration, or the multiplicity it breaks. */
	static String reason(Extension extension, ExtensionPoint point) {
		List<String> reasons = new ArrayList<String>();
		Map<String, Integer> used = new TreeMap<String, Integer>();
		for (Extension.Parameter parameter : extension.getParameters()) {
			Integer n = used.get(parameter.getId());
			used.put(parameter.getId(), n == null ? 1 : n + 1);
		}
		Set<String> declared = new TreeSet<String>();
		Collection<ExtensionPoint.ParameterDefinition> definitions = point.getParameterDefinitions();
		for (ExtensionPoint.ParameterDefinition definition : definitions) {
			declared.add(definition.getId());
			int n = used.containsKey(definition.getId()) ? used.get(definition.getId()) : 0;
			ParameterMultiplicity m = definition.getMultiplicity();
			if (m == ParameterMultiplicity.ONE && n != 1 || m == ParameterMultiplicity.NONE_OR_ONE && n > 1
					|| m == ParameterMultiplicity.ONE_OR_MORE && n < 1) {
				reasons.add("parameter " + definition.getId() + " is declared " + m + " but the extension has " + n);
			}
		}
		for (String id : used.keySet()) {
			if (!declared.contains(id)) {
				reasons.add("parameter " + id + " is not declared by the extension point");
			}
		}
		return reasons.isEmpty() ? "not connected (reason not identified)" : String.join("; ", reasons);
	}

	/** The {@code plugins} folders: the core's, and each module's (nested ones too), never under {@code target} or sources. */
	static List<File> pluginsFolders(File root) {
		List<File> folders = new ArrayList<File>();
		folders.add(new File(root, "plugins"));
		collect(new File(root, "modules"), folders);
		return folders;
	}

	private static void collect(File dir, List<File> folders) {
		File[] children = dir.listFiles();
		if (children == null) {
			return;
		}
		java.util.Arrays.sort(children);
		for (File child : children) {
			String name = child.getName();
			if (!child.isDirectory() || name.equals("target") || name.equals("src") || name.equals("node_modules")
					|| name.startsWith(".")) {
				continue;
			}
			if (name.equals("plugins")) {
				folders.add(child);
			} else {
				collect(child, folders);
			}
		}
	}

	private static String relative(File root, File file) {
		return root.toURI().relativize(file.toURI()).getPath();
	}

	/** Prints the problems that are not in the baseline; exits 1 if there are any, or if a listed one is gone. */
	public static void main(String[] args) throws Exception {
		File root = new File(args.length > 0 ? args[0] : ".").getCanonicalFile();
		Map<String, String> problems = check(root);
		File baseline = new File(root, "tools/plugin-check/extension-baseline.txt");
		List<String> known = readBaseline(baseline);
		int fresh = 0, fixed = 0;
		for (Map.Entry<String, String> problem : problems.entrySet()) {
			if (!known.contains(problem.getKey())) {
				System.out.println("NEW    " + problem.getKey() + "  : " + problem.getValue());
				fresh++;
			}
		}
		for (String k : known) {
			if (!problems.containsKey(k)) {
				System.out.println("FIXED  " + k + "  (remove it from " + baseline.getName() + ")");
				fixed++;
			}
		}
		System.out.println(problems.size() + " problems, " + fresh + " new, " + fixed + " fixed");
		if (fresh > 0 || fixed > 0) {
			System.exit(1);
		}
	}

	/** Lines of a baseline file (comments and blank lines dropped). */
	public static List<String> readBaseline(File file) throws IOException {
		return PluginDescriptorCheck.readBaseline(file);
	}
}
