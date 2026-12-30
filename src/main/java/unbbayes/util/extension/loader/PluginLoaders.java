package unbbayes.util.extension.loader;

import java.util.Locale;

import org.java.plugin.ObjectFactory;
import org.java.plugin.PluginManager;
import org.java.plugin.registry.PluginRegistry;
import org.java.plugin.standard.StandardPathResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Where the application gets its plug-in manager and registry: from JPF, or from UnBBayes' own loader (#2395).
 * <p>
 * Ours is the default. The system property {@value #PROPERTY} chooses, once for the whole run: {@code jpf} goes back to
 * JPF's, which stays in 5.0.x for that. UnBBayes never changes from one to the other by itself. This isn't plug-in API.
 */
public final class PluginLoaders {

	/** The system property that chooses the loader: {@code own} (the default) or {@code jpf}. */
	public static final String PROPERTY = "unbbayes.plugin.loader";

	/** The two loaders. */
	enum Loader {
		JPF, OWN
	}

	private static final Logger LOGGER = LoggerFactory.getLogger(PluginLoaders.class);

	private static Loader chosen;

	private PluginLoaders() {
	}

	/** @return a new plug-in manager, with its own empty registry, of the chosen loader */
	public static PluginManager newManager() {
		if (loader() == Loader.OWN) {
			return new OwnPluginManager(new OwnPluginRegistry(), new StandardPathResolver());
		}
		return ObjectFactory.newInstance().createManager();
	}

	/** @return a new empty registry of the chosen loader, to read manifests with */
	public static PluginRegistry newRegistry() {
		if (loader() == Loader.OWN) {
			return new OwnPluginRegistry();
		}
		return ObjectFactory.newInstance().createRegistry();
	}

	/**
	 * @return a new empty registry to list the plug-ins on the disk, not to load them: with our loader it also reads the
	 *         manifests that it refuses to load for their form
	 */
	public static PluginRegistry newListingRegistry() {
		return loader() == Loader.OWN ? OwnPluginRegistry.forListing() : newRegistry();
	}

	/** @return the loader of this run; the property is read the first time only */
	static synchronized Loader loader() {
		if (chosen == null) {
			chosen = read(System.getProperty(PROPERTY));
		}
		return chosen;
	}

	/** For tests: takes this loader from now on, or reads the property again if {@code null}. */
	static synchronized void use(Loader loader) {
		chosen = loader;
	}

	/**
	 * @param value what the property says, or {@code null} if it isn't set
	 * @return the loader for it: the default, with a line in the log, for a value that isn't known
	 */
	static Loader read(String value) {
		if (value == null) {
			return Loader.OWN;
		}
		String written = value.trim().toLowerCase(Locale.ROOT);
		if ("own".equals(written)) {
			return Loader.OWN;
		}
		if ("jpf".equals(written)) {
			LOGGER.warn("Plug-ins are loaded by JPF (-D{}=jpf)", PROPERTY);
			return Loader.JPF;
		}
		LOGGER.warn("Unknown value of -D{}: \"{}\". The known ones are own and jpf; plug-ins are loaded by UnBBayes' own loader.",
				PROPERTY, value);
		return Loader.OWN;
	}
}
