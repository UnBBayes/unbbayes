package unbbayes.spike;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Spike #1734, option 1 (ServiceLoader plus our own package manager), measured the same way as {@link JpfBaseline}.
 * <p>
 * "Our own manager" in its smallest form: one URLClassLoader per plug-in folder, whose jars (and resource folders)
 * come from the plug-in's existing {@code plugin.xml} (the converter step: here it is read directly, a real build
 * would generate a small manifest from it), whose parent is the application loader, and which asks the loaders of
 * the plug-ins it imports before looking in its own jars (OSGi/JPF-style import, flattened to a simple delegation).
 * Every extension's {@code class} parameter is then loaded through its plug-in's loader without initialisation.
 * What ServiceLoader adds on top is the lookup of providers by a Java interface, which needs the core interfaces of
 * #1003 and is not measured here; the plug-in loading, which is the cost, is.
 * Usage: OwnLoaderBaseline &lt;plugins folder&gt;
 */
public final class OwnLoaderBaseline {

	private static final Pattern PLUGIN = Pattern.compile("<plugin\\s[^>]*\\bid\\s*=\\s*\"([^\"]+)\"");
	private static final Pattern IMPORT = Pattern.compile("<import\\s[^>]*plugin-id\\s*=\\s*\"([^\"]+)\"");
	private static final Pattern LIBRARY = Pattern.compile("<library\\s[^>]*path\\s*=\\s*\"([^\"]+)\"");
	private static final Pattern CLASS = Pattern.compile("<parameter\\s+id\\s*=\\s*\"class\"\\s+value\\s*=\\s*\"([^\"]+)\"");

	/** A plug-in loader that asks the loaders of its imports first, then its own jars, then the application. */
	static final class PluginLoader extends URLClassLoader {
		final List<PluginLoader> imports = new ArrayList<PluginLoader>();
		PluginLoader(URL[] urls, ClassLoader parent) {
			super(urls, parent);
		}
		@Override
		protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
			synchronized (getClassLoadingLock(name)) {
				Class<?> c = findLoadedClass(name);
				if (c == null) {
					for (PluginLoader imported : imports) {
						try { c = imported.loadOwn(name); break; } catch (ClassNotFoundException e) { /* next */ }
					}
				}
				if (c == null) {
					try { c = findClass(name); } catch (ClassNotFoundException e) { c = super.loadClass(name, false); }
				}
				if (resolve) resolveClass(c);
				return c;
			}
		}
		Class<?> loadOwn(String name) throws ClassNotFoundException {
			Class<?> c = findLoadedClass(name);
			return c != null ? c : findClass(name);
		}
	}

	public static void main(String[] args) throws Exception {
		long t0 = System.nanoTime();
		File root = new File(args[0]);
		Map<String, File> dirOf = new LinkedHashMap<String, File>();
		Map<String, String> text = new HashMap<String, String>();
		for (File d : root.listFiles()) {
			File xml = new File(d, "plugin.xml");
			if (!xml.isFile()) continue;
			String s = new String(Files.readAllBytes(xml.toPath()), StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", "");
			Matcher m = PLUGIN.matcher(s);
			if (m.find()) { dirOf.put(m.group(1), d); text.put(m.group(1), s); }
		}
		Map<String, PluginLoader> loaders = new HashMap<String, PluginLoader>();
		ClassLoader app = OwnLoaderBaseline.class.getClassLoader();
		for (String id : dirOf.keySet()) {
			List<URL> urls = new ArrayList<URL>();
			Matcher lib = LIBRARY.matcher(text.get(id));
			while (lib.find()) {
				File f = new File(dirOf.get(id), lib.group(1));
				if (f.exists()) urls.add(f.toURI().toURL());
			}
			loaders.put(id, new PluginLoader(urls.toArray(new URL[0]), app));
		}
		for (String id : dirOf.keySet()) {
			Matcher imp = IMPORT.matcher(text.get(id));
			while (imp.find()) {
				PluginLoader other = loaders.get(imp.group(1));
				if (other != null) loaders.get(id).imports.add(other);
			}
		}
		long t1 = System.nanoTime();
		int extensions = 0, loaded = 0, failed = 0;
		for (String id : dirOf.keySet()) {
			Matcher c = CLASS.matcher(text.get(id));
			while (c.find()) {
				extensions++;
				try { Class.forName(c.group(1), false, loaders.get(id)); loaded++; }
				catch (Throwable t) { failed++; System.out.println("  fail " + c.group(1) + ": " + t); }
			}
		}
		long t2 = System.nanoTime();
		System.out.printf("plugins=%d extensions=%d classes loaded=%d failed=%d publish=%d ms, resolve+load=%d ms%n",
				dirOf.size(), extensions, loaded, failed, (t1 - t0) / 1000000, (t2 - t1) / 1000000);
	}
}
