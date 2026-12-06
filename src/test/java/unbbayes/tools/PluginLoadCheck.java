package unbbayes.tools;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.java.plugin.PluginManager;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.IntegrityCheckReport;
import org.java.plugin.registry.Library;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginRegistry;

import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Checks that plug-ins load the way UnBBayes loads them, from an installed {@code plugins} folder
 * (issue #409, release bar #408).
 * <p>
 * Plug-ins are distributed as ZIPs that users extract into the {@code plugins} folder of an unpacked
 * UnBBayes download. Running from an IDE or from Maven hides packaging mistakes, because every class is on
 * the class path anyway: a {@code plugin.xml} that names a jar the build does not make, a missing library,
 * two plug-ins with one id. This check starts the plug-in framework (JPF) as UnBBayes does and, for each
 * expected plug-in id:
 * <ol>
 * <li>the plug-in is registered (not dropped as a duplicate or for a bad descriptor);</li>
 * <li>JPF's integrity check reports no error for it (imports resolve);</li>
 * <li>every jar library its {@code plugin.xml} declares exists in the installed folder. JPF's integrity
 * check does not report a missing {@code code} library, so a {@code plugin.xml} naming jars the ZIP
 * does not ship still loaded here and then failed with {@code NoClassDefFoundError} in use (#585);</li>
 * <li>every class named by a parameter of its extensions (e.g. {@code class}, {@code builder}) loads
 * through the plug-in's own class loader. Classes are loaded without being initialized, so the check
 * needs no display.</li>
 * </ol>
 * Run from a shell with {@code tools/plugin-check/check-plugins.sh}, which installs each module's ZIP
 * into a fresh download and calls {@link #main(String[])}. {@code PluginLoadCheckTest} runs it on the
 * core's own plug-ins.
 */
public final class PluginLoadCheck {

	/** A class name: dotted, its last part starting with an upper-case letter. */
	private static final Pattern CLASS_NAME = Pattern.compile("(?:[a-z_][\\w]*\\.)+[A-Z][\\w$]*");

	/** The id of a plug-in descriptor: {@code <plugin id="..."}. */
	private static final Pattern PLUGIN_ID = Pattern.compile("<plugin\\s[^>]*\\bid\\s*=\\s*\"([^\"]+)\"");

	private PluginLoadCheck() {
	}

	/**
	 * Publishes the plug-ins of the {@code plugins} folder UnBBayes resolves (see
	 * {@link UnBBayesPluginContextHolder#getPluginsDirectory()}) and checks the expected ones.
	 * <p>
	 * The plug-in context is a singleton, so call this once per JVM.
	 *
	 * @param expectedIds ids of the plug-ins to check (other plug-ins in the folder are loaded but not
	 *        reported, e.g. the core's)
	 * @return one line per problem, empty if every expected plug-in loads
	 * @throws IOException if the plug-ins cannot be read
	 */
	public static List<String> check(Collection<String> expectedIds) throws IOException {
		UnBBayesPluginContextHolder holder = UnBBayesPluginContextHolder.newInstance();
		holder.publishPlugins();
		PluginManager manager = holder.getPluginManager();
		PluginRegistry registry = manager.getRegistry();
		List<String> problems = new ArrayList<String>();

		// JPF's own check: missing libraries, unresolved imports, bad extension points
		IntegrityCheckReport report = registry.checkIntegrity(manager.getPathResolver(), true);
		for (IntegrityCheckReport.ReportItem item : report.getItems()) {
			if (item.getSeverity() == IntegrityCheckReport.Severity.ERROR) {
				String source = item.getSource() == null ? "" : item.getSource().getId();
				if (expectedIds.contains(source) || expectedIds.stream().anyMatch(id -> source.startsWith(id + "@"))) {
					problems.add(source + ": " + item.getMessage());
				}
			}
		}

		for (String id : expectedIds) {
			if (!registry.isPluginDescriptorAvailable(id)) {
				problems.add(id + ": not registered (bad plugin.xml, or another plug-in has the same id)");
				continue;
			}
			PluginDescriptor descriptor = registry.getPluginDescriptor(id);
			for (Library library : descriptor.getLibraries()) {
				String problem = missingLibrary(id, library.getPath(),
						manager.getPathResolver().resolvePath(library, library.getPath()));
				if (problem != null) {
					problems.add(problem);
				}
			}
			ClassLoader loader;
			try {
				manager.activatePlugin(id);
				loader = manager.getPluginClassLoader(descriptor);
			} catch (Throwable e) {
				problems.add(id + ": does not activate: " + e);
				continue;
			}
			for (Extension extension : descriptor.getExtensions()) {
				for (Extension.Parameter parameter : extension.getParameters()) {
					String value = parameter.rawValue();
					if (value == null || !CLASS_NAME.matcher(value.trim()).matches()) {
						continue;
					}
					try {
						Class.forName(value.trim(), false, loader);
					} catch (Throwable e) {
						problems.add(id + ": extension " + extension.getId() + ", parameter " + parameter.getId()
								+ ": class " + value.trim() + " does not load (" + e + ")");
					}
				}
			}
		}
		return problems;
	}

	/**
	 * Whether a library a {@code plugin.xml} declares is missing from the installed plug-in (#585).
	 *
	 * @param pluginId the plug-in declaring the library, for the message
	 * @param path the library path as written in {@code plugin.xml}, e.g. {@code lib/foo-1.0.jar}
	 * @param resolved where JPF resolved that path; only {@code file:} locations (an unpacked plug-in, as
	 *        users install them) can be checked, other locations are accepted
	 * @return a problem line if a jar (a path not ending in {@code /}) does not exist, else {@code null}
	 */
	static String missingLibrary(String pluginId, String path, URL resolved) {
		if (resolved == null) {
			return pluginId + ": library " + path + " cannot be resolved";
		}
		// A folder library (lib/, icons/, conf/) that is missing only adds nothing to the class path; many
		// plugin.xml files name such folders and work. A missing jar loses classes, so only files count.
		if (!"file".equals(resolved.getProtocol()) || path.endsWith("/")) {
			return null;
		}
		File file;
		try {
			file = new File(resolved.toURI());
		} catch (URISyntaxException | IllegalArgumentException e) {
			file = new File(resolved.getPath());
		}
		return file.exists() ? null
				: pluginId + ": library " + path + " is not in the plug-in (plugin.xml names a file its ZIP does not ship)";
	}

	/**
	 * The plug-in ids declared by the {@code plugin.xml} files under some folders.
	 *
	 * @param folders folders to search, e.g. what a plug-in ZIP extracted into {@code plugins}
	 * @return the ids, in a stable order
	 * @throws IOException if a folder cannot be read
	 */
	public static Set<String> declaredIds(Collection<File> folders) throws IOException {
		Set<String> ids = new LinkedHashSet<String>();
		for (File folder : folders) {
			List<Path> descriptors;
			try (Stream<Path> files = Files.walk(folder.toPath())) {
				descriptors = files.filter(p -> p.getFileName().toString().equals("plugin.xml")).sorted()
						.collect(Collectors.toList());
			}
			for (Path descriptor : descriptors) {
				Matcher m = PLUGIN_ID.matcher(new String(Files.readAllBytes(descriptor), StandardCharsets.UTF_8));
				if (m.find()) {
					ids.add(m.group(1));
				}
			}
		}
		return ids;
	}

	/**
	 * Checks the plug-ins declared under the given folders and prints the result.
	 * <p>
	 * Start it in the unpacked download, with {@code -Dunbbayes.home=<download folder>} and the download's
	 * jars on the class path.
	 *
	 * @param args folders (inside {@code plugins}) whose {@code plugin.xml} files name the plug-ins to check
	 * @throws IOException if the plug-ins cannot be read
	 */
	public static void main(String[] args) throws IOException {
		List<File> folders = new ArrayList<File>();
		for (String arg : args) {
			folders.add(new File(arg));
		}
		Set<String> ids = declaredIds(folders);
		if (ids.isEmpty()) {
			System.out.println("FAIL no plugin.xml under " + folders);
			System.exit(2);
		}
		List<String> problems = check(ids);
		for (String problem : problems) {
			System.out.println("FAIL " + problem);
		}
		System.out.println((problems.isEmpty() ? "OK " : "FAILED ") + ids);
		// JPF and plug-ins may start non-daemon threads; the verdict is printed, so end the JVM
		System.exit(problems.isEmpty() ? 0 : 1);
	}
}
