package unbbayes.util.extension.loader;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.java.plugin.JpfException;
import org.java.plugin.PathResolver;
import org.java.plugin.Plugin;
import org.java.plugin.PluginClassLoader;
import org.java.plugin.PluginLifecycleException;
import org.java.plugin.PluginManager;
import org.java.plugin.registry.Identity;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.registry.PluginRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * UnBBayes' implementation of JPF's {@link PluginManager}: it publishes plug-ins to the registry, starts them and gives
 * each one its {@link OwnPluginClassLoader}.
 * <p>
 * A plug-in starts once, after everything that it imports. If starting fails, the plug-in is bad for the rest of the run:
 * it isn't tried again, and nor are those that import it. Plug-ins can't be stopped or disabled, because nothing in
 * UnBBayes does that. This isn't plug-in API.
 */
public class OwnPluginManager extends PluginManager {

	private static final Logger LOGGER = LoggerFactory.getLogger(OwnPluginManager.class);

	/** The bundle of JPF's messages for a failed start, so that a failure reads as before. */
	private static final String MESSAGES = "org.java.plugin.standard";

	private final PluginRegistry registry;
	private final PathResolver pathResolver;

	// read by the class loaders without the manager's lock, so concurrent
	private final Map<String, Plugin> active = new ConcurrentHashMap<String, Plugin>();
	private final Set<String> activating = ConcurrentHashMap.newKeySet();
	private final Set<String> bad = ConcurrentHashMap.newKeySet();
	private final Map<String, PluginClassLoader> classLoaders = new ConcurrentHashMap<String, PluginClassLoader>();

	/**
	 * @param registry an empty registry
	 * @param pathResolver where the paths of each plug-in's libraries point to
	 */
	OwnPluginManager(PluginRegistry registry, PathResolver pathResolver) {
		this.registry = registry;
		this.pathResolver = pathResolver;
	}

	@Override
	public PluginRegistry getRegistry() {
		return registry;
	}

	@Override
	public PathResolver getPathResolver() {
		return pathResolver;
	}

	/**
	 * Adds the plug-ins of these places to the registry. One that is registered already isn't replaced.
	 *
	 * @return the plug-ins that were added, by the address of their manifest
	 */
	@Override
	public synchronized Map<String, Identity> publishPlugins(PluginLocation[] locations) throws JpfException {
		URL[] manifests = new URL[locations.length];
		Map<String, URL> contexts = new HashMap<String, URL>();
		for (int i = 0; i < locations.length; i++) {
			manifests[i] = locations[i].getManifestLocation();
			contexts.put(manifests[i].toExternalForm(), locations[i].getContextLocation());
		}
		Map<String, Identity> added = registry.register(manifests);
		for (Map.Entry<String, Identity> each : added.entrySet()) {
			pathResolver.registerContext(each.getValue(), contexts.get(each.getKey()));
		}
		for (PluginClassLoader loader : classLoaders.values()) {
			notifyClassLoader(loader); // an import that was missing may be there now
		}
		return added;
	}

	/** @return the plug-in's object, after starting the plug-in if it isn't started */
	@Override
	public Plugin getPlugin(String id) throws PluginLifecycleException {
		Plugin plugin = active.get(id);
		return plugin != null ? plugin : activate(registry.getPluginDescriptor(id));
	}

	/** Starts the plug-in and, before it, the ones that it imports. Nothing happens if it is started already. */
	@Override
	public void activatePlugin(String id) throws PluginLifecycleException {
		if (!active.containsKey(id)) {
			activate(registry.getPluginDescriptor(id));
		}
	}

	/** One thread at a time: a second one that asks for the same plug-in waits, and gets the started one. */
	private synchronized Plugin activate(PluginDescriptor descriptor) throws PluginLifecycleException {
		String id = descriptor.getId();
		Plugin plugin = active.get(id);
		if (plugin != null) {
			return plugin;
		}
		checkNotBad(id);
		if (!activating.add(id)) {
			// a plug-in that asks for itself while it starts
			throw new PluginLifecycleException(MESSAGES, "pluginActivating", id);
		}
		try {
			startImports(descriptor);
			plugin = newPlugin(descriptor);
			initPlugin(plugin, descriptor);
			startPlugin(plugin);
			active.put(id, plugin);
			return plugin;
		} catch (PluginLifecycleException e) {
			bad.add(id);
			throw e;
		} catch (Exception | LinkageError e) { // a LinkageError: a class that the plug-in needs is missing or broken
			bad.add(id);
			LOGGER.warn("Plug-in {} failed to start", descriptor.getUniqueId(), e);
			throw new PluginLifecycleException(MESSAGES, "pluginStartFailed", descriptor.getUniqueId(), e);
		} finally {
			activating.remove(id);
		}
	}

	private void startImports(PluginDescriptor descriptor) throws PluginLifecycleException {
		for (PluginPrerequisite needed : descriptor.getPrerequisites()) {
			String id = needed.getPluginId();
			if (activating.contains(id)) {
				LOGGER.warn("Plug-ins that import each other: {} and {}", descriptor.getId(), id);
				continue; // as JPF does
			}
			Object[] both = { descriptor.getId(), id };
			if (bad.contains(id)) {
				throw new PluginLifecycleException(MESSAGES, "pluginPrerequisiteBad", both);
			}
			if (!needed.matches()) {
				throw new PluginLifecycleException(MESSAGES, "pluginPrerequisiteNotMatches", both);
			}
			activate(registry.getPluginDescriptor(id));
		}
	}

	/** An object of the plug-in's class, or one that does nothing if it names none. */
	private Plugin newPlugin(PluginDescriptor descriptor) throws PluginLifecycleException {
		String name = descriptor.getPluginClassName();
		if (name == null || name.trim().isEmpty()) {
			return new EmptyPlugin();
		}
		Class<?> pluginClass;
		try {
			pluginClass = getPluginClassLoader(descriptor).loadClass(name);
		} catch (ClassNotFoundException e) {
			throw new PluginLifecycleException(MESSAGES, "pluginClassNotFound", name, e);
		}
		try {
			return (Plugin) pluginClass.getDeclaredConstructor().newInstance();
		} catch (ReflectiveOperationException | ClassCastException e) {
			throw new PluginLifecycleException(MESSAGES, "pluginClassInstantiationFailed", descriptor.getId(), e);
		}
	}

	private void checkNotBad(String id) {
		if (bad.contains(id)) {
			throw new IllegalArgumentException("plug-in " + id + " disabled as it wasn't properly initialized");
		}
	}

	@Override
	public Plugin getPluginFor(Object object) {
		if (object == null) {
			return null;
		}
		ClassLoader loader = object instanceof Class<?> ? ((Class<?>) object).getClassLoader()
				: object instanceof ClassLoader ? (ClassLoader) object : object.getClass().getClassLoader();
		if (!(loader instanceof PluginClassLoader)) {
			return null;
		}
		PluginDescriptor descriptor = ((PluginClassLoader) loader).getPluginDescriptor();
		Plugin plugin = active.get(descriptor.getId());
		if (plugin == null) {
			throw new IllegalStateException("can't get plug-in " + descriptor);
		}
		return plugin;
	}

	@Override
	public boolean isPluginActivated(PluginDescriptor descriptor) {
		return active.containsKey(descriptor.getId());
	}

	@Override
	public boolean isBadPlugin(PluginDescriptor descriptor) {
		return bad.contains(descriptor.getId());
	}

	@Override
	public boolean isPluginActivating(PluginDescriptor descriptor) {
		return activating.contains(descriptor.getId());
	}

	/** @return the one class loader of the plug-in, made when first asked for; asking doesn't start the plug-in */
	@Override
	public PluginClassLoader getPluginClassLoader(PluginDescriptor descriptor) {
		checkNotBad(descriptor.getId());
		// not the manager's lock: a class may be loaded while a plug-in starts
		return classLoaders.computeIfAbsent(descriptor.getId(),
				id -> new OwnPluginClassLoader(this, descriptor, OwnPluginManager.class.getClassLoader()));
	}

	@Override
	public void shutdown() {
		throw Unsupported.method("PluginManager.shutdown");
	}

	@Override
	public void deactivatePlugin(String id) {
		throw Unsupported.method("PluginManager.deactivatePlugin");
	}

	@Override
	public PluginDescriptor[] disablePlugin(PluginDescriptor descriptor) {
		throw Unsupported.method("PluginManager.disablePlugin");
	}

	@Override
	public PluginDescriptor[] enablePlugin(PluginDescriptor descriptor, boolean includeDependings) {
		throw Unsupported.method("PluginManager.enablePlugin");
	}

	@Override
	public boolean isPluginEnabled(PluginDescriptor descriptor) {
		throw Unsupported.method("PluginManager.isPluginEnabled");
	}

	@Override
	public void registerListener(EventListener listener) {
		throw Unsupported.method("PluginManager.registerListener");
	}

	@Override
	public void unregisterListener(EventListener listener) {
		throw Unsupported.method("PluginManager.unregisterListener");
	}

	/** For a plug-in that names no class of its own. */
	private static final class EmptyPlugin extends Plugin {
		@Override
		protected void doStart() {
			// nothing to start
		}

		@Override
		protected void doStop() {
			// nothing to stop
		}
	}
}
