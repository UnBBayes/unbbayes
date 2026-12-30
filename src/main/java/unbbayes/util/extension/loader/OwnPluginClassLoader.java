package unbbayes.util.extension.loader;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.java.plugin.PluginClassLoader;
import org.java.plugin.PluginManager;
import org.java.plugin.registry.Library;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.util.IoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The class loader of one plug-in, with the search order of JPF's.
 * <p>
 * A class is looked for in the application, then in the plug-in's own code libraries, then in the code libraries of each
 * plug-in that it imports. A resource is looked for in the same places, and in the resource libraries of each plug-in
 * after its code libraries. An imported plug-in doesn't look further into its own imports.
 * <p>
 * A library without {@code <export>} is the plug-in's own. When an imported plug-in has a class in such a library, the
 * search ends with {@link ClassNotFoundException}; when it has a resource there, the next import is asked.
 */
final class OwnPluginClassLoader extends PluginClassLoader {

	/**
	 * False with JPF's jar, whose {@link PluginClassLoader} didn't register itself: the JVM then allows no subclass to,
	 * and {@link #getClassLoadingLock(String)} is the loader itself, as in JPF's loader.
	 */
	static final boolean PARALLEL = registerAsParallelCapable();

	private static final Logger LOGGER = LoggerFactory.getLogger(OwnPluginClassLoader.class);

	/** The plug-ins that this one imports, in the order in which they are asked. */
	private volatile PluginDescriptor[] imports;
	/** The resource libraries; {@code null} if the plug-in has none. */
	private volatile URLClassLoader resources;
	/** Each library, by {@link #key(URL)}, and whether it has an export, so that other plug-ins see what is in it. */
	private volatile Map<String, Boolean> exported;

	OwnPluginClassLoader(PluginManager manager, PluginDescriptor descriptor, ClassLoader parent) {
		super(manager, descriptor, libraries(manager, descriptor, true), parent);
		readLibraries();
		warnAboutNestedJars();
	}

	private static URL[] libraries(PluginManager manager, PluginDescriptor descriptor, boolean code) {
		List<URL> urls = new ArrayList<URL>();
		for (Library library : descriptor.getLibraries()) {
			if (library.isCodeLibrary() == code) {
				urls.add(manager.getPathResolver().resolvePath(library, library.getPath()));
			}
		}
		return urls.toArray(new URL[urls.size()]);
	}

	/** Reads what may change when plug-ins are added: the imports and the libraries. */
	private void readLibraries() {
		// a hash map by plug-in id, as JPF's loader builds: it decides which of two imports answers first
		Map<String, PluginDescriptor> needed = new HashMap<String, PluginDescriptor>();
		for (PluginPrerequisite each : getPluginDescriptor().getPrerequisites()) {
			if (each.matches()) {
				PluginDescriptor plugin = getPluginDescriptor().getRegistry().getPluginDescriptor(each.getPluginId());
				needed.put(plugin.getId(), plugin);
			}
		}
		imports = needed.values().toArray(new PluginDescriptor[needed.size()]);

		URL[] found = libraries(getPluginManager(), getPluginDescriptor(), false);
		resources = found.length == 0 ? null : new URLClassLoader(found, null);

		Map<String, Boolean> visible = new HashMap<String, Boolean>();
		for (Library library : getPluginDescriptor().getLibraries()) {
			// in a ZIP, all libraries share one key, and the last one counts, as in JPF
			visible.put(key(getPluginManager().getPathResolver().resolvePath(library, library.getPath())),
					!library.getExports().isEmpty());
		}
		exported = visible;
	}

	/** One key for a jar or folder however its address is written: without {@code jar:} and from {@code !/} on (#601). */
	private static String key(URL url) {
		String key = url.toExternalForm();
		if (key.startsWith("jar:")) {
			key = key.substring("jar:".length());
		}
		int bang = key.indexOf("!/");
		if (bang >= 0) {
			key = key.substring(0, bang);
		} else if (key.endsWith("!")) {
			key = key.substring(0, key.length() - 1);
		}
		return key;
	}

	/** A jar inside a plug-in's ZIP is not opened, so say which one, instead of only missing its classes. */
	private void warnAboutNestedJars() {
		for (URL url : getURLs()) {
			if ("jar".equals(url.getProtocol()) && url.getFile().toLowerCase(Locale.ROOT).endsWith(".jar")) {
				LOGGER.warn("Plug-in {}: the classes of a jar inside a ZIP aren't found; unzip the plug-in: {}",
						getPluginDescriptor().getId(), url);
			}
		}
	}

	@Override
	protected void pluginsSetChanged() {
		List<URL> known = Arrays.asList(getURLs());
		for (URL url : libraries(getPluginManager(), getPluginDescriptor(), true)) {
			if (!known.contains(url)) {
				addURL(url);
			}
		}
		readLibraries();
	}

	@Override
	protected void dispose() {
		try {
			close();
			if (resources != null) {
				resources.close();
			}
		} catch (IOException e) {
			LOGGER.warn("Can't close the class loader of {}", getPluginDescriptor().getId(), e);
		}
	}

	private OwnPluginClassLoader of(PluginDescriptor plugin) {
		return (OwnPluginClassLoader) getPluginManager().getPluginClassLoader(plugin);
	}

	@Override
	protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
		try {
			return getParent().loadClass(name);
		} catch (ClassNotFoundException notInTheApplication) {
			Class<?> found = loadOwn(name, resolve, this);
			if (found == null) {
				for (PluginDescriptor each : imports) {
					found = of(each).loadOwn(name, resolve, this);
					if (found != null) {
						break;
					}
				}
			}
			if (found == null) {
				throw new ClassNotFoundException(name);
			}
			return found;
		}
	}

	/**
	 * The class from this plug-in's own libraries, or one that this loader already gave.
	 *
	 * @param requestor the loader that was asked first
	 * @return the class, or {@code null} if this plug-in doesn't have it
	 * @throws ClassNotFoundException if the plug-in isn't started, or hides the class from the requestor
	 */
	private Class<?> loadOwn(String name, boolean resolve, OwnPluginClassLoader requestor) throws ClassNotFoundException {
		PluginManager manager = getPluginManager();
		if (this != requestor && !manager.isPluginActivated(getPluginDescriptor())
				&& !manager.isPluginActivating(getPluginDescriptor())) {
			String message = "can't load class " + name + ", plug-in " + getPluginDescriptor() + " is not activated yet";
			LOGGER.warn(message);
			throw new ClassNotFoundException(message);
		}
		synchronized (getClassLoadingLock(name)) {
			Class<?> found = findLoadedClass(name);
			boolean loaded = found != null;
			if (!loaded) {
				try {
					found = findClass(name);
				} catch (ClassNotFoundException notHere) {
					return null;
				}
			}
			checkVisible(found, requestor);
			if (resolve && !loaded) {
				resolveClass(found);
			}
			return found;
		}
	}

	private void checkVisible(Class<?> found, OwnPluginClassLoader requestor) throws ClassNotFoundException {
		if (this == requestor) {
			return;
		}
		ProtectionDomain domain = found.getProtectionDomain();
		CodeSource source = domain == null ? null : domain.getCodeSource();
		URL library = source == null ? null : source.getLocation();
		if (library == null || !(found.getClassLoader() instanceof OwnPluginClassLoader)) {
			return; // of the system or the application
		}
		OwnPluginClassLoader owner = (OwnPluginClassLoader) found.getClassLoader();
		if (owner != this) {
			owner.checkVisible(found, requestor);
		} else if (!Boolean.TRUE.equals(exported.get(key(library)))) {
			String message = "class " + found.getName() + " is not visible for plug-in "
					+ requestor.getPluginDescriptor().getId();
			LOGGER.warn("{}: {} doesn't export {}", message, getPluginDescriptor().getId(), library);
			throw new ClassNotFoundException(message);
		}
	}

	@Override
	public URL findResource(String name) {
		Found found = findOwn(name, this);
		if (found != null) {
			return found.url;
		}
		for (PluginDescriptor each : imports) {
			found = of(each).findOwn(name, this);
			if (found != null && found.url != null) {
				return found.url;
			}
		}
		return null;
	}

	/** A resource that a plug-in has: its address, or no address if the plug-in hides it. */
	private static final class Found {
		private final URL url;

		Found(URL url) {
			this.url = url;
		}
	}

	/** @return {@code null} if neither the code nor the resource libraries of this plug-in have it */
	private Found findOwn(String name, OwnPluginClassLoader requestor) {
		URL url = super.findResource(name);
		URLClassLoader others = resources;
		if (url == null && others != null) {
			url = others.findResource(name);
		}
		if (url == null) {
			return null;
		}
		return new Found(isVisible(name, url, requestor) ? url : null);
	}

	@Override
	public Enumeration<URL> findResources(String name) throws IOException {
		List<URL> found = new ArrayList<URL>();
		findOwn(found, name, this);
		for (PluginDescriptor each : imports) {
			of(each).findOwn(found, name, this);
		}
		return Collections.enumeration(found);
	}

	private void findOwn(List<URL> found, String name, OwnPluginClassLoader requestor) throws IOException {
		addVisible(found, super.findResources(name), name, requestor);
		URLClassLoader others = resources;
		if (others != null) {
			addVisible(found, others.findResources(name), name, requestor);
		}
	}

	private void addVisible(List<URL> found, Enumeration<URL> urls, String name, OwnPluginClassLoader requestor) {
		while (urls.hasMoreElements()) {
			URL url = urls.nextElement();
			if (isVisible(name, url, requestor)) {
				found.add(url);
			}
		}
	}

	private boolean isVisible(String name, URL url, OwnPluginClassLoader requestor) {
		if (this == requestor) {
			return true;
		}
		try {
			// the library is the address without the name at its end
			String file = url.getFile();
			URL library = new URL(url.getProtocol(), url.getHost(), file.substring(0, file.length() - name.length()));
			if (Boolean.TRUE.equals(exported.get(key(library)))) {
				return true;
			}
		} catch (MalformedURLException e) {
			LOGGER.warn("Can't tell which library has {}", url, e);
		}
		LOGGER.warn("Resource {} of plug-in {} is not visible for plug-in {}", name, getPluginDescriptor().getId(),
				requestor.getPluginDescriptor().getId());
		return false;
	}

	/**
	 * A native library is a file in one of the plug-in's resource libraries. One inside a jar or ZIP isn't unpacked, and
	 * the log says so.
	 */
	@Override
	protected String findLibrary(String name) {
		if (name == null || name.trim().isEmpty()) {
			return null;
		}
		String file = System.mapLibraryName(name);
		for (Library library : getPluginDescriptor().getLibraries()) {
			if (library.isCodeLibrary()) {
				continue;
			}
			URL url = getPluginManager().getPathResolver().resolvePath(library, library.getPath() + file);
			File local = IoUtil.url2file(url);
			if (local != null) {
				if (local.isFile()) {
					return local.getAbsolutePath();
				}
			} else if (IoUtil.isResourceExists(url)) {
				LOGGER.warn("Plug-in {}: the native library {} is inside a jar or ZIP, which isn't supported; unzip it: {}",
						getPluginDescriptor().getId(), file, url);
			}
		}
		return null;
	}
}
