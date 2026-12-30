package unbbayes.tools;

import java.io.File;
import java.io.IOException;
import java.net.JarURLConnection;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.security.CodeSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.java.plugin.PluginManager;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.IntegrityCheckReport;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.Library;
import org.java.plugin.registry.PluginAttribute;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginPrerequisite;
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
 * <p>
 * <b>Both loaders (#2395).</b> {@code check-plugins.sh --loader both} runs this check once with JPF's loader and once with
 * ours ({@code -Dunbbayes.plugin.loader}), each in its own JVM on the same installed download, with
 * {@code -D}{@value #REPORT} naming a file. There each run writes, one line each: the verdict; the plug-ins that start;
 * for every class that a {@code plugin.xml} names, or that a plug-in can see in more than one place, the file it came
 * from; and for every resource in more than one place, the files that {@code getResource} and {@code getResources} give.
 * {@code --compare} then prints every line that differs. Everything runs on one thread.
 */
public final class PluginLoadCheck {

	/** A class name: dotted, its last part starting with an upper-case letter. */
	private static final Pattern CLASS_NAME = Pattern.compile("(?:[a-z_][\\w]*\\.)+[A-Z][\\w$]*");

	/** The id of a plug-in descriptor: {@code <plugin id="..."}. */
	private static final Pattern PLUGIN_ID = Pattern.compile("<plugin\\s[^>]*\\bid\\s*=\\s*\"([^\"]+)\"");

	/** The system property that names the file for the report of what this loader gave. */
	static final String REPORT = "plugin.check.report";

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

		boolean missing = false;
		for (String id : expectedIds) {
			if (!registry.isPluginDescriptorAvailable(id)) {
				missing = true;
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
		if (missing) { // #4732: say what the manager did have, or a failure that doesn't come back tells nothing
			problems.addAll(state(holder));
		}
		return problems;
	}

	/**
	 * The plug-in manager's state: its folder, every plug-in it registered and what it left out.
	 *
	 * @return lines that start with {@code state:}
	 */
	static List<String> state(UnBBayesPluginContextHolder holder) {
		PluginManager manager = holder.getPluginManager();
		File folder = holder.getPluginsDirectory();
		List<String> lines = new ArrayList<String>();
		String[] files = folder.list();
		lines.add("state: manager " + manager.getClass().getName() + ", plug-in folder " + folder + " holds "
				+ (files == null ? "nothing" : String.join(", ", new TreeSet<String>(java.util.Arrays.asList(files)))));
		for (PluginDescriptor each : sorted(manager.getRegistry())) {
			lines.add("state: registered " + each.getId() + " " + each.getVersion() + " from " + each.getLocation()
					+ (manager.isPluginActivated(each) ? ", started" : manager.isBadPlugin(each) ? ", failed to start" : ", not started"));
		}
		for (IntegrityCheckReport.ReportItem item : manager.getRegistry().getRegistrationReport().getItems()) {
			lines.add("state: " + item.getSeverity() + " " + item.getMessage());
		}
		return lines;
	}

	private static Collection<PluginDescriptor> sorted(PluginRegistry registry) {
		Map<String, PluginDescriptor> all = new TreeMap<String, PluginDescriptor>();
		for (PluginDescriptor each : registry.getPluginDescriptors()) {
			all.put(each.getId(), each);
		}
		return all.values();
	}

	/**
	 * What the loader of this run gives, to compare with another run: see the class comment. It starts every plug-in,
	 * so call it after {@link #check(Collection)}.
	 *
	 * @param home the download folder, left out of the addresses
	 * @return one entry per question: its kind, plug-in and name (joined by tabs) to the answer
	 */
	static Map<String, String> report(File home) throws IOException {
		PluginManager manager = UnBBayesPluginContextHolder.newInstance().getPluginManager();
		PluginRegistry registry = manager.getRegistry();
		String root = home.toURI().toString().replaceFirst("^file:", "").replaceFirst("/$", "");
		Map<String, String> report = new LinkedHashMap<String, String>();
		for (PluginDescriptor each : sorted(registry)) {
			String started;
			try {
				manager.activatePlugin(each.getId());
				started = "starts";
			} catch (Throwable e) {
				started = "does not start";
			}
			report.put(key("plugin", each.getId(), each.getVersion().toString()), started);
		}

		Set<URL> application = new LinkedHashSet<URL>();
		for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
			File file = new File(entry).getAbsoluteFile();
			if (!file.getName().equals("test-classes")) { // where this check is; UnBBayes doesn't have it
				application.add(file.toURI().toURL());
			}
		}
		Map<URL, Set<String>> listed = new LinkedHashMap<URL, Set<String>>(); // each place is read once

		for (PluginDescriptor plugin : sorted(registry)) {
			String id = plugin.getId();
			Set<URL> places = new LinkedHashSet<URL>(application);
			places.addAll(libraries(manager, plugin));
			for (PluginPrerequisite needed : plugin.getPrerequisites()) {
				if (needed.matches()) {
					places.addAll(libraries(manager, registry.getPluginDescriptor(needed.getPluginId())));
				}
			}
			Set<String> once = new java.util.HashSet<String>();
			Set<String> shared = new TreeSet<String>();
			for (URL place : places) {
				Set<String> names = listed.get(place);
				if (names == null) {
					names = names(place);
					listed.put(place, names);
				}
				for (String name : names) {
					if (!once.add(name)) {
						shared.add(name);
					}
				}
			}

			Set<String> classes = new TreeSet<String>(namedClasses(plugin));
			for (String name : shared) {
				if (name.endsWith(".class") && !name.endsWith("module-info.class") && !name.startsWith("META-INF/")) {
					classes.add(name.substring(0, name.length() - ".class".length()).replace('/', '.'));
				}
			}
			ClassLoader loader;
			try {
				loader = manager.getPluginClassLoader(plugin);
			} catch (RuntimeException e) { // a plug-in that failed to start has none
				report.put(key("loader", id, ""), "none");
				continue;
			}
			for (String name : classes) {
				report.put(key("class", id, name), classSource(loader, name, root));
			}
			for (String name : shared) {
				URL first = loader.getResource(name);
				report.put(key("getResource", id, name), first == null ? "nothing" : shorten(first, root));
				List<String> all = new ArrayList<String>();
				for (URL url : Collections.list(loader.getResources(name))) {
					all.add(shorten(url, root));
				}
				report.put(key("getResources", id, name), all.toString());
			}
		}
		return report;
	}

	private static String key(String kind, String plugin, String name) {
		return kind + "\t" + plugin + "\t" + name;
	}

	private static String shorten(URL url, String root) {
		return url.toExternalForm().replace(root, "<download>");
	}

	/** The classes that a {@code plugin.xml} names: the plug-in's own, and those in attributes and parameters. */
	static Set<String> namedClasses(PluginDescriptor plugin) {
		Set<String> found = new TreeSet<String>();
		addClass(found, plugin.getPluginClassName());
		for (PluginAttribute each : plugin.getAttributes()) {
			addClass(found, each.getValue());
		}
		for (Extension extension : plugin.getExtensions()) {
			addClasses(found, extension.getParameters());
		}
		for (ExtensionPoint point : plugin.getExtensionPoints()) {
			for (ExtensionPoint.ParameterDefinition each : point.getParameterDefinitions()) {
				addClass(found, each.getDefaultValue());
			}
		}
		return found;
	}

	private static void addClasses(Set<String> found, Collection<Extension.Parameter> parameters) {
		for (Extension.Parameter each : parameters) {
			addClass(found, each.rawValue());
			addClasses(found, each.getSubParameters());
		}
	}

	private static void addClass(Set<String> found, String value) {
		if (value != null && CLASS_NAME.matcher(value.trim()).matches()) {
			found.add(value.trim());
		}
	}

	/** Every library of a plug-in, also those that it doesn't export. */
	private static List<URL> libraries(PluginManager manager, PluginDescriptor plugin) {
		List<URL> urls = new ArrayList<URL>();
		for (Library library : plugin.getLibraries()) {
			urls.add(manager.getPathResolver().resolvePath(library, library.getPath()));
		}
		return urls;
	}

	/** The names of the files in a folder or jar; none if it isn't there. */
	static Set<String> names(URL place) throws IOException {
		Set<String> names = new LinkedHashSet<String>();
		if ("jar".equals(place.getProtocol())) { // inside a plug-in that is a ZIP
			JarURLConnection connection = (JarURLConnection) place.openConnection();
			String prefix = connection.getEntryName() == null ? "" : connection.getEntryName();
			try {
				for (JarEntry entry : Collections.list(connection.getJarFile().entries())) {
					if (!entry.isDirectory() && entry.getName().startsWith(prefix)) {
						names.add(entry.getName().substring(prefix.length()));
					}
				}
			} catch (java.io.FileNotFoundException notThere) {
				return names;
			}
			return names;
		}
		File file;
		try {
			file = new File(place.toURI());
		} catch (URISyntaxException | IllegalArgumentException e) {
			file = new File(place.getPath());
		}
		if (file.isDirectory()) {
			Path root = file.toPath();
			try (Stream<Path> files = Files.walk(root)) {
				files.filter(Files::isRegularFile)
						.forEach(each -> names.add(root.relativize(each).toString().replace(File.separatorChar, '/')));
			}
		} else if (file.isFile() && (file.getName().endsWith(".jar") || file.getName().endsWith(".zip"))) {
			try (JarFile jar = new JarFile(file)) {
				for (JarEntry entry : Collections.list(jar.entries())) {
					if (!entry.isDirectory()) {
						names.add(entry.getName());
					}
				}
			}
		}
		return names;
	}

	/** The file that a class comes from through this loader, without initializing it, or how loading it fails. */
	private static String classSource(ClassLoader loader, String name, String root) throws MalformedURLException {
		try {
			CodeSource source = Class.forName(name, false, loader).getProtectionDomain().getCodeSource();
			return source == null || source.getLocation() == null ? "the JDK" : shorten(source.getLocation(), root);
		} catch (Throwable e) {
			return "fails (" + e.getClass().getSimpleName() + ")";
		}
	}

	/**
	 * Compares the reports of two loaders.
	 *
	 * @param first the name of the first loader
	 * @param one its report
	 * @param second the name of the second loader
	 * @param other its report
	 * @return one line per difference, with the plug-in, the name and both answers; empty if they agree
	 */
	static List<String> differences(String first, Map<String, String> one, String second, Map<String, String> other) {
		Set<String> keys = new LinkedHashSet<String>(one.keySet());
		keys.addAll(other.keySet());
		List<String> lines = new ArrayList<String>();
		for (String key : keys) {
			String a = one.getOrDefault(key, "(not asked)");
			String b = other.getOrDefault(key, "(not asked)");
			if (!a.equals(b)) {
				String[] part = key.split("\t", -1);
				lines.add("plug-in " + part[1] + ", " + part[0] + " " + part[2] + ": loader " + first + " gives " + a
						+ "; loader " + second + " gives " + b);
			}
		}
		return lines;
	}

	private static void write(File file, Map<String, String> report) throws IOException {
		List<String> lines = new ArrayList<String>();
		report.forEach((key, answer) -> lines.add(key + "\t" + answer));
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
	}

	/** @return the report that a run wrote, or {@code null} if it wrote none: it didn't get to its end */
	static Map<String, String> read(File file) throws IOException {
		if (!file.isFile()) {
			return null;
		}
		Map<String, String> report = new LinkedHashMap<String, String>();
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
			int tab = line.lastIndexOf('\t');
			report.put(line.substring(0, tab), line.substring(tab + 1));
		}
		return report;
	}

	/** {@code --compare <loader> <report> <loader> <report>}: prints the differences; 0 if there are none. */
	static int compare(String[] args) throws IOException {
		Map<String, String> one = read(new File(args[2]));
		Map<String, String> other = read(new File(args[4]));
		if (one == null || other == null) {
			System.out.println("DIFF loader " + (one == null ? args[1] : args[3]) + " wrote no report: its check didn't finish");
			return 1;
		}
		List<String> differences = differences(args[1], one, args[3], other);
		for (String line : differences) {
			System.out.println("DIFF " + line);
		}
		long plugins = one.keySet().stream().filter(k -> k.startsWith("plugin\t")).count();
		long classes = one.keySet().stream().filter(k -> k.startsWith("class\t")).count();
		long resources = one.keySet().stream().filter(k -> k.startsWith("getResources\t")).count();
		System.out.println("COMPARED " + plugins + " plug-ins, " + classes + " classes, " + resources + " resources: "
				+ differences.size() + " differences");
		return differences.isEmpty() ? 0 : 1;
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
		if (args.length == 5 && "--compare".equals(args[0])) {
			System.exit(compare(args));
		}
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
		String file = System.getProperty(REPORT);
		if (file != null) {
			Map<String, String> report = new LinkedHashMap<String, String>();
			report.put(key("verdict", ids.toString(), "of the check"), problems.isEmpty() ? "OK" : "FAILED");
			report.putAll(report(new File(System.getProperty("unbbayes.home", "."))));
			write(new File(file), report);
		}
		// JPF and plug-ins may start non-daemon threads; the verdict is printed, so end the JVM
		System.exit(problems.isEmpty() ? 0 : 1);
	}
}
