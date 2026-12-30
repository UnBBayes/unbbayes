/**
 * 
 */
package unbbayes.util.extension.manager;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EventListener;
import java.util.EventObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.java.plugin.PluginLifecycleException;
import org.java.plugin.PluginManager;
import org.java.plugin.PluginManager.PluginLocation;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.ManifestInfo;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.registry.PluginRegistry;
import org.java.plugin.registry.Version;
import org.java.plugin.standard.StandardPluginLocation;

import unbbayes.io.exception.UBIOException;
import unbbayes.util.ApplicationDirectory;
import unbbayes.util.ApplicationPropertyHolder;
import unbbayes.util.Debug;
import unbbayes.util.extension.install.PluginInstaller;
import unbbayes.util.extension.install.PluginStart;
import unbbayes.util.extension.loader.OwnPluginRegistry;
import unbbayes.util.extension.loader.PluginLoaders;


/**
 * This is a class that holds a virtually static (singleton) instance
 * of plugin manager used by UnBBayes core.
 * This class can be used to access plugin utility.
 * @author Shou Matsumoto
 *
 */
public class UnBBayesPluginContextHolder {

	/**
	 * System property that says this program runs without a plug-in folder on purpose, such as the web server, which has
	 * no desktop plug-ins (#2103). When it is {@code true}, a missing plug-in folder is reported as an information line
	 * instead of a warning. Unset (the desktop program), the warning stays: without plug-ins UnBBayes has no file formats.
	 */
	public static final String PLUGINS_OPTIONAL_PROPERTY = "unbbayes.plugins.optional";

	
	private String pluginsDirectoryName = null;
	private String pluginCoreID = null;
//	static {
//		pluginsDirectoryName = ApplicationPropertyHolder.getProperty().getProperty("unbbayes.util.extension.manager.UnBBayesPluginContextHolder.pluginsDirectoryName");
//		if (pluginsDirectoryName == null) {
//			pluginsDirectoryName = "plugins";
//		}
//		pluginCoreID = ApplicationPropertyHolder.getProperty().getProperty("unbbayes.util.extension.manager.UnBBayesPluginContextHolder.pluginCoreID");
//		if (pluginCoreID == null) {
//			pluginCoreID = "unbbayes.util.extension.core";
//		}
//	}
	
	/** Tells us if the plugin infrastructure is already initialized (published) */
	private boolean initialized = false;
	

	private List<OnReloadActionListener> onReloadListeners = new ArrayList<OnReloadActionListener>();

	/**
	 * Listeners added with {@link #addWeakListener(OnReloadActionListener)}.
	 * They are only weakly referenced, so they (and the windows/objects they belong to)
	 * can be garbage collected without being explicitly removed (see issue #35).
	 * Access is guarded by the lock of this list.
	 */
	private final List<WeakReference<OnReloadActionListener>> weakOnReloadListeners = new ArrayList<WeakReference<OnReloadActionListener>>();

	private PluginManager pluginManager;
	
	/**
     * SingletonHolder is loaded on the first execution of Singleton.getInstance() 
     * or the first access to SingletonHolder.INSTANCE, not before.
     * This is used for creating singleton instances of Plugin context holder
     */
    private static class SingletonHolder { 
    	private static final UnBBayesPluginContextHolder INSTANCE = new UnBBayesPluginContextHolder();
    }
	
	/**
	 * Default constructor is protected in order to help
	 * subclasses.
	 * This constructor initializes the values of some attributes, such as
	 * pluginsDirectoryName, plugin manager or pluginCoreID
	 */
	protected UnBBayesPluginContextHolder() {
		this.setPluginsDirectoryName(ApplicationPropertyHolder.getProperty().getProperty("unbbayes.util.extension.manager.UnBBayesPluginContextHolder.pluginsDirectoryName"));
		if (this.getPluginsDirectoryName() == null) {
			this.setPluginsDirectoryName("plugins");
		}
		this.setPluginCoreID(ApplicationPropertyHolder.getProperty().getProperty("unbbayes.util.extension.manager.UnBBayesPluginContextHolder.pluginCoreID"));
		if (this.getPluginCoreID() == null) {
			this.setPluginCoreID("unbbayes.util.extension.core");
		}
		this.setPluginManager(PluginLoaders.newManager());
	}
	
	/**
	 * Obtains a singleton instance of {@link UnBBayesPluginContextHolder}
	 * @return
	 */
	public static UnBBayesPluginContextHolder newInstance() {
		return SingletonHolder.INSTANCE;
	}
	
	/**
	 * Return a singleton instance of plugin manager used
	 * by UnBBayes
	 * @return a singleton instance of plugin manager.
	 */
	public PluginManager getPluginManager() {
		return this.pluginManager;
	}
	
	/**
	 * Loads plugins situated at {@link #getPluginsDirectory()} folder
	 * and publish them (make them usable).
	 * Plug-ins of the per-user folder ({@link #getUserPluginsDirectory()}, created if missing) are loaded too, also
	 * when the folder above does not exist (#1782). If the two folders hold several copies of a plug-in, the
	 * newest one that can be used is loaded, wherever it is (#3421); of the same version, the one in the folder above. A copy
	 * whose id cannot be read (a broken manifest) skips that choice and is passed on as it is.
	 * If the folder above does not exist, a warning is printed to the standard error
	 * and only the user plug-ins are published.
	 * @throws IOException
	 */
	public synchronized void publishPlugins() throws IOException {
		// search for files inside plugin directory.
		// The directory is resolved against the installation folder rather than only the working directory (issue #34)
		File pluginsDir = getPluginsDirectory();
		File[] plugins = null;
		if (pluginsDir.isDirectory()) {
			plugins = pluginsDir.listFiles();
		} else if (pluginsDir.isFile()) {
			plugins = new File[1];
			plugins[0] = pluginsDir;
		} else {
			if (Boolean.getBoolean(PLUGINS_OPTIONAL_PROPERTY)) {
				// a program that runs without plug-ins on purpose (the web server, #2103) says so as information, not as a warning
				System.out.println("[INFO] " + getClass().getName() + ": no plug-in folder at " + pluginsDir.getAbsolutePath()
						+ "; running without plug-ins, as this program is meant to.");
			} else {
				// without plug-ins UnBBayes has no file formats (NET, XMLBIF, DNE...), so tell the user even when not debugging
				System.err.println("[WARNING] " + getClass().getName() + ": plug-in folder not found at " 
						+ pluginsDir.getAbsolutePath() 
						+ ". No plug-in will be loaded. Start UnBBayes from its installation folder or set -D" 
						+ ApplicationDirectory.HOME_PROPERTY + "=<installation folder>.");
			}
		}

		// publish (load) plugins
		Set<PluginLocation> locations = new LinkedHashSet<PluginLocation>();
		PluginCopies copies = new PluginCopies(getPluginCoreID());
		if (plugins != null) {
			Arrays.sort(plugins); // same order on every machine, so which of two copies of the same version loads is stable
			addPlugins(plugins, copies, locations, false);
		}
		// plug-ins that the user added: to UnBBayes' own folder (#4072), and to the per-user one that UnBBayes 4 uses too (#1782)
		File[] ownPlugins = listOwnPlugins(copies.versionOf(getPluginCoreID()), pluginsDir);
		File[] userPlugins = listUserPlugins();

		if (plugins != null || ownPlugins.length > 0 || userPlugins.length > 0) {
			try {
				boolean hasCore = copies.has(getPluginCoreID());
				addPlugins(ownPlugins, copies, locations, hasCore); // after the installed ones, which win if the version is the same
				addPlugins(userPlugins, copies, locations, hasCore);
				Supplier<PluginRegistry> registries = () -> PluginLoaders.newRegistry();
				List<PluginDescriptor> running = new ArrayList<PluginDescriptor>(getPluginManager().getRegistry().getPluginDescriptors());
				Map<String, PluginCopies.Chosen> atNextStart = copies.choose(registries, !running.isEmpty());
				Map<String, PluginCopies.Chosen> chosen = running.isEmpty() ? atNextStart : chooseBeside(running, copies, registries);
				for (PluginCopies.Chosen each : chosen.values()) {
					if (!each.isRefused()) { // made for another UnBBayes, or needs one that is (#2395)
						locations.add(each.getCopy().getLocation());
					}
				}

				// enable plugin
				getPluginManager().publishPlugins(locations.toArray(new PluginLocation[locations.size()]));
				// #2367: a plug-in whose prerequisite is not installed is refused without any message; say so.
				// #2377: once per session, so a reload does not repeat it; the GUI shows the new ones once too.
				for (Map.Entry<String, PluginCopies.Chosen> each : atNextStart.entrySet()) { // in the order of the folders
					running.stream().filter(plugin -> plugin.getId().equals(each.getKey()))
							.forEach(plugin -> reportCopiesOfRunning(plugin, each.getValue()));
				}
				for (Map.Entry<String, PluginCopies.Chosen> each : chosen.entrySet()) {
					if (each.getValue().isRefused()) {
						reportRefused(each.getKey(), each.getValue().getCopy().getVersion(), each.getValue().getReason(), null);
						reportLeftOut(each.getKey(), each.getValue());
						continue;
					}
					reportUnusable(each.getKey(), each.getValue(), each.getValue().getCopy().getVersion());
					reportLeftOut(each.getKey(), each.getValue());
				}
				for (String problem : findPluginProblems()) {
					reportPluginProblem(problem);
				}
			} catch (Throwable e) {
				throw new UBIOException(e);
			}
		}
	    
	    // if we published the plugins, they are initialized.
	    initialized = true;
	}
	
	/**
	 * Every problem {@link #publishPlugins()} has printed in this session (#2377). A reload finds the same problems
	 * again; only the ones not in this set are printed, so each warning appears once per session.
	 */
	private final Set<String> reportedPluginProblems = new LinkedHashSet<String>();

	/** Problems printed but not yet taken by {@link #takeUnshownPluginProblems()}, in the order they were found. */
	private final List<String> unshownPluginProblems = new ArrayList<String>();

	/** Folders whose plug-in another copy replaces, and that the console has named in this session. */
	private final Set<String> reportedCopies = new HashSet<String>();

	/**
	 * Reads which plug-in each file holds. One whose id can't be read (a broken manifest) is passed on as it is.
	 * @param hasCore whether the core is known already. Its version says which UnBBayes is running, so another copy never counts.
	 */
	private void addPlugins(File[] files, PluginCopies copies, Set<PluginLocation> unread, boolean hasCore) {
		for (File file : files) {
			try {
				PluginLocation location = StandardPluginLocation.create(file);
				if (location == null) {
					continue;
				}
				ManifestInfo manifest = readManifest(location);
				if (manifest == null || manifest.getId() == null || manifest.getVersion() == null) {
					unread.add(location);
				} else if (hasCore && manifest.getId().equals(getPluginCoreID())) {
					if (reportedCopies.add(file.getAbsolutePath())) {
						System.err.println("[WARNING] The plug-in " + file.getAbsolutePath() + " (version " + manifest.getVersion()
								+ ") was not loaded: it is the core of an UnBBayes, and this one has its own. Remove it.");
					}
				} else {
					copies.add(manifest.getId(), new PluginCopies.Copy(location, file.getAbsolutePath(), manifest.getVersion()));
				}
			} catch (Throwable e) {
				Debug.println(getClass(), "Error loading plugin for file " + file, e);
			}
		}
	}

	/**
	 * A reload can't replace what is loaded already, so the other plug-ins have to fit what is running, and not what comes with
	 * the next start.
	 * @return the choice for each plug-in that isn't running
	 */
	private static Map<String, PluginCopies.Chosen> chooseBeside(List<PluginDescriptor> running, PluginCopies copies,
			Supplier<PluginRegistry> registries) {
		for (PluginDescriptor each : running) {
			copies.setOnly(each.getId(), new PluginCopies.Copy(each.getLocation(), each.getVersion()));
		}
		Map<String, PluginCopies.Chosen> chosen = copies.choose(registries, false);
		for (PluginDescriptor each : running) {
			chosen.remove(each.getId());
		}
		return chosen;
	}

	/** After a reload: says what waits for the next start, and which newer copy won't be used then either, and why. */
	private void reportCopiesOfRunning(PluginDescriptor running, PluginCopies.Chosen atNextStart) {
		String id = running.getId();
		Version next = atNextStart.getCopy().getVersion();
		reportUnusable(id, atNextStart, running.getVersion());
		if (next.equals(running.getVersion())) {
			if (atNextStart.getCopy().isAt(running.getLocation())) {
				reportLeftOut(id, atNextStart);
			}
		} else if (atNextStart.isUnusable()) {
			reportUnusable(id, next, atNextStart.getReason(), running.getVersion());
		} else {
			reportPluginProblem("version " + next + " of the plug-in " + id + " is not used yet: version " + running.getVersion()
					+ " is running. Close UnBBayes and start it again to use version " + next + ".");
		}
	}

	/** Reports the newer copies of a plug-in that can't be used (#3421), as problems, which the GUI shows too. */
	private void reportUnusable(String id, PluginCopies.Chosen chosen, Version used) {
		for (Map.Entry<PluginCopies.Copy, PluginCopies.Reason> newer : chosen.getUnusable().entrySet()) {
			reportUnusable(id, newer.getKey().getVersion(), newer.getValue(), used);
		}
	}

	/** @param reason why this version can't be used, or null if the framework refuses its manifest */
	private void reportUnusable(String id, Version version, PluginCopies.Reason reason, Version used) {
		if (reason != null && reason.isOtherMajor()) {
			reportRefused(id, version, reason, used);
			return;
		}
		PluginPrerequisite needed = reason == null ? null : reason.getNeeded();
		String why = reason != null && reason.getUnsupportedForm() != null ? reason.getUnsupportedForm()
						+ ", which UnBBayes' plug-in loader doesn't support."
				: needed == null ? "there is a mistake in its plugin.xml, or it extends a plug-in that is not there."
				: needed.matches() ? "it needs the plug-in " + needed.getPluginId() + ", which cannot be used either."
				: explainUnsatisfied(needed);
		reportPluginProblem("version " + version + " of the plug-in " + id + " is not used: " + why + " Version " + used
				+ " is used instead.");
	}

	/** Names on the console, once per session, the copies of a plug-in that a newer one replaces (#3421). */
	private void reportLeftOut(String id, PluginCopies.Chosen chosen) {
		PluginCopies.Copy used = chosen.getCopy();
		for (PluginCopies.Copy other : chosen.getLeftOut()) {
			if (reportedCopies.add(other.getPath())) {
				System.err.println("[WARNING] The plug-in " + other.getPath() + " (version " + other.getVersion()
						+ ") was not loaded: version " + used.getVersion() + " of " + id + " is used, from " + used.getPath()
						+ ". Remove the copy that you don't need.");
			}
		}
	}

	/**
	 * Reports a plug-in that isn't loaded because it, or one that it needs, was made for another major version of UnBBayes (#2395):
	 * a line on the console, and an entry for {@link #takeUnshownRefusals()}. Once per session.
	 * @param used the older version that is used instead, or null
	 */
	private void reportRefused(String id, Version version, PluginCopies.Reason reason, Version used) {
		boolean itself = reason == null || reason.isOtherMajor();
		RefusedPlugin refused = new RefusedPlugin(id, version.toString(), itself && reason != null ? reason.getMadeFor() : 0,
				reason != null && reason.isForNewer(), itself ? null : reason.getNeeded().getPluginId(), used == null ? null : used.toString());
		if (reportedPluginProblems.add(refused.toString())) {
			System.err.println("[WARNING] " + refused);
			unshownRefusals.add(refused);
		}
	}

	/** Refusals printed but not yet taken by {@link #takeUnshownRefusals()}. */
	private final List<RefusedPlugin> unshownRefusals = new ArrayList<RefusedPlugin>();

	/**
	 * The plug-ins found since the last call that aren't loaded because they were made for another major version of UnBBayes, or need
	 * one that was. The GUI names all of them in one message, in the user's language.
	 * @return the new ones, empty if none; never <code>null</code>
	 */
	public synchronized List<RefusedPlugin> takeUnshownRefusals() {
		List<RefusedPlugin> ret = new ArrayList<RefusedPlugin>(unshownRefusals);
		unshownRefusals.clear();
		return ret;
	}

	/** Prints a problem on the console and keeps it for the GUI's notice, unless this session already reported it. */
	private void reportPluginProblem(String problem) {
		if (reportedPluginProblems.add(problem)) {
			System.err.println("[WARNING] " + problem);
			unshownPluginProblems.add(problem);
		}
	}

	/**
	 * Starts every plug-in that is connected to an extension point, and reports each one that fails to start for a
	 * reason {@link #findPluginProblems()} cannot see, such as a class missing from its ZIP (#2866), and the plug-ins
	 * that need it. Like the other problems, each is printed once per session and handed to the GUI by
	 * {@link #takeUnshownPluginProblems()}.
	 * <p>
	 * The desktop calls this after it publishes the plug-ins. Until 4.50.0 its own dependency error window did the
	 * same check, and started the plug-ins as a side effect; that start is kept here. No lock is held while the
	 * plug-ins start, so a plug-in may use this object from another thread meanwhile.
	 *
	 * @throws IOException when the plug-ins cannot be published
	 * @see #getErroneousPluginIDDependencyMap()
	 */
	public void activateConnectedPlugins() throws IOException {
		Set<String> failed = new java.util.TreeSet<String>(getErroneousPluginIDDependencyMap().keySet());
		synchronized (this) {
			// a plug-in with no extension of its own is started only because another needs it: the map leaves it out
			for (PluginDescriptor descriptor : getPluginManager().getRegistry().getPluginDescriptors()) {
				if (getPluginManager().isBadPlugin(descriptor)) {
					failed.add(descriptor.getId());
				}
			}
			failed.removeAll(findUnsatisfiedPlugins().keySet()); // already named, with what they need
			for (String id : failed) {
				String needed = findNeeded(getPluginManager().getRegistry().getPluginDescriptor(id), failed);
				if (needed == null) {
					notStarted.add(id);
				} else {
					notStartedNeeding.put(id, needed);
				}
				reportPluginProblem((needed != null) ? needsUnusable(id, needed) : cannotBeUsed(id)
						+ "it is installed but did not start. Check that its ZIP was unzipped completely and is for this version of UnBBayes.");
			}
		}
	}

	/** The plug-ins that are installed, have what they need and still didn't start. */
	private final Set<String> notStarted = new java.util.TreeSet<String>();

	/**
	 * @return the ids of the plug-ins that {@link #activateConnectedPlugins()} couldn't start, for a reason of their own: not those that are only
	 *         missing another plug-in. The plug-in manager says it in the user's language (#4558)
	 */
	public synchronized Set<String> getNotStarted() {
		return new java.util.TreeSet<String>(notStarted);
	}

	/** The plug-ins that didn't start because one that they need didn't, each with that one. */
	private final java.util.Map<String, String> notStartedNeeding = new java.util.TreeMap<String, String>();

	/**
	 * @return the ids of the plug-ins that {@link #activateConnectedPlugins()} couldn't start because one that they need can't be used, each with
	 *         the id of that one (#4558)
	 */
	public synchronized java.util.Map<String, String> getNotStartedNeeding() {
		return new java.util.TreeMap<String, String>(notStartedNeeding);
	}

	/** How every problem starts: which plug-in, and what the user will notice. */
	private static String cannotBeUsed(String id) {
		return "the plug-in " + id + " cannot be used and will not appear in UnBBayes: ";
	}

	/** The problem of a plug-in that needs another one that is installed but cannot be used itself. */
	private static String needsUnusable(String id, String needed) {
		return cannotBeUsed(id) + "it needs the plug-in " + needed + ", which cannot be used either.";
	}

	/** The first of the given plug-ins that this one cannot do without, or <code>null</code> if it needs none of them. */
	private static String findNeeded(PluginDescriptor descriptor, Collection<String> ids) {
		for (PluginPrerequisite needed : descriptor.getPrerequisites()) {
			if (!needed.isOptional() && ids.contains(needed.getPluginId())) {
				return needed.getPluginId();
			}
		}
		return null;
	}

	/**
	 * The plug-in problems found since the last call, for a one-time notice in the GUI (#2377). Users who start
	 * UnBBayes from the launcher never see the console, so the GUI shows these once: a problem taken here is not
	 * returned again in this session, even if a reload finds it again.
	 *
	 * @return the new problems (sentences from {@link #findPluginProblems()}), empty if none; never <code>null</code>
	 */
	public synchronized List<String> takeUnshownPluginProblems() {
		List<String> ret = new ArrayList<String>(unshownPluginProblems);
		unshownPluginProblems.clear();
		return ret;
	}

	/**
	 * The plug-ins that are in the plug-ins folder but cannot work, in words a user can act on (#2367).
	 * The plug-in framework registers such a plug-in and then never activates it, with no message (its own log
	 * is off), so the plug-in just does not show up. The cause reported is a prerequisite plug-in that is not
	 * installed (for example MEBN Gibbs needs the Gibbs sampling plug-in, which needs the Monte Carlo sampling
	 * plug-in): install the ZIP of the missing plug-in too. The plug-ins that need such a plug-in are named as well,
	 * since they do not show up either, and so is a prerequisite whose installed version does not fit (#2866).
	 * Other integrity errors (folders a descriptor declares but the ZIP does not ship, a plug-in registered
	 * twice when the plug-ins are reloaded) are left out: they appear in working installs too.
	 *
	 * @return one sentence per problem, empty if every plug-in is fine; never <code>null</code>
	 * @see #publishPlugins()
	 */
	public synchronized List<String> findPluginProblems() {
		List<String> problems = new ArrayList<String>();
		for (List<String> ofOnePlugin : findUnsatisfiedPlugins().values()) {
			problems.addAll(ofOnePlugin);
		}
		return problems;
	}

	/**
	 * The plug-ins with a prerequisite that is missing, directly or through another plug-in, in the order found.
	 * It reads the registry only: no plug-in is started.
	 *
	 * @return plug-in id to its problems, as {@link #findPluginProblems()} words them; never <code>null</code>
	 */
	private Map<String, List<String>> findUnsatisfiedPlugins() {
		Map<String, List<String>> problems = new java.util.LinkedHashMap<String, List<String>>();
		try {
			for (Map.Entry<String, String> each : findUnsupported().entrySet()) {
				List<String> ofThis = new ArrayList<String>();
				ofThis.add(cannotBeUsed(each.getKey()) + unsupportedForm(each.getValue()));
				problems.put(each.getKey(), ofThis);
			}
			for (PluginDescriptor descriptor : getPluginManager().getRegistry().getPluginDescriptors()) {
				for (PluginPrerequisite needed : descriptor.getPrerequisites()) {
					if (needed.isOptional() || needed.matches()) {
						continue;
					}
					List<String> ofThis = problems.get(descriptor.getId());
					if (ofThis == null) {
						ofThis = new ArrayList<String>();
						problems.put(descriptor.getId(), ofThis);
					}
					ofThis.add(cannotBeUsed(descriptor.getId()) + explainUnsatisfied(needed));
				}
			}
			addDependents(problems);
		} catch (RuntimeException e) {
			// the check is only a help for the user: never let it stop UnBBayes from starting
			Debug.println(getClass(), "Plug-in prerequisite check failed", e);
		}
		return problems;
	}

	/**
	 * The plug-ins that our own loader left out for the form of their manifest (#2395), and of which no other copy is in use.
	 * JPF supports these forms, so with JPF there are none.
	 *
	 * @return plug-in id to what isn't supported
	 */
	private Map<String, String> findUnsupported() {
		PluginRegistry registry = getPluginManager().getRegistry();
		Map<String, String> found = new java.util.TreeMap<String, String>();
		if (registry instanceof OwnPluginRegistry) {
			found.putAll(((OwnPluginRegistry) registry).getUnsupported());
			found.keySet().removeIf(registry::isPluginDescriptorAvailable);
		}
		return found;
	}

	/** The end of the sentence for a manifest that has a form that only JPF supports. */
	private static String unsupportedForm(String form) {
		return form + ", which UnBBayes' plug-in loader doesn't support. Install a version of the plug-in without it.";
	}

	/**
	 * Why a prerequisite is not met, and what the user can do: the plug-in is not installed, or it is and its version
	 * does not fit (#2866). The core is a prerequisite like any other, but it has no ZIP to add: UnBBayes itself is
	 * the version to change.
	 * <p>
	 * An installed version can also be too new: a descriptor with no <code>match</code> attribute accepts only
	 * versions with the same major number.
	 *
	 * @param needed a prerequisite that does not match
	 * @return the end of the problem's sentence, after {@link #cannotBeUsed(String)}
	 */
	private String explainUnsatisfied(PluginPrerequisite needed) {
		String id = needed.getPluginId();
		if (findUnsupported().containsKey(id)) {
			return "it needs the plug-in " + id + ", which cannot be used either."; // installed, so no ZIP to add
		}
		if (!getPluginManager().getRegistry().isPluginDescriptorAvailable(id)) {
			return "it needs the plug-in " + id + ", which is not installed. Install the ZIP of " + id
					+ " into the plugins folder.";
		}
		Version installed = getPluginManager().getRegistry().getPluginDescriptor(id).getVersion();
		Version wanted = needed.getPluginVersion();
		boolean tooOld = installed.compareTo(wanted) < 0;
		String version = wanted + ((tooOld && needed.getMatchingRule() != org.java.plugin.registry.MatchingRule.EQUAL)
				? " or newer" : "");
		if (id.equals(getPluginCoreID())) {
			return tooOld
					? "it needs UnBBayes " + version + ", and this is UnBBayes " + installed + ". Update UnBBayes."
					: "it was made for UnBBayes " + version + ", and this is UnBBayes " + installed
							+ ". Install a version of the plug-in made for this UnBBayes.";
		}
		return tooOld
				? "it needs version " + version + " of the plug-in " + id + ", and version " + installed
						+ " is installed. Install the newer ZIP of " + id + " in its place."
				: "it was made for version " + version + " of the plug-in " + id + ", and version " + installed
						+ " is installed. Install a version of this plug-in made for it.";
	}

	/**
	 * Adds the plug-ins that need one of the given plug-ins, then the ones that need those, until none is left. The
	 * prerequisites alone do not show them: the plug-in they name is installed, it just cannot be used itself.
	 *
	 * @param problems plug-in id to its problems; the dependents are added to it
	 */
	private void addDependents(Map<String, List<String>> problems) {
		boolean added = !problems.isEmpty();
		while (added) {
			added = false;
			for (PluginDescriptor descriptor : getPluginManager().getRegistry().getPluginDescriptors()) {
				if (problems.containsKey(descriptor.getId())) {
					continue;
				}
				String needed = findNeeded(descriptor, problems.keySet());
				if (needed != null) {
					List<String> ofThis = new ArrayList<String>();
					ofThis.add(needsUnusable(descriptor.getId(), needed));
					problems.put(descriptor.getId(), ofThis);
					added = true;
				}
			}
		}
	}

//	/**
//	 * Activates all plugins connected to a given extension point.
//	 * Basically, it does {@link #getPluginManager()}.activatePlugin() for
//	 * every connected extensions of a given extension point.
//	 * @param point : extension point to activate.
//	 */
//	public static void activateAllExtensionPoint(ExtensionPoint point) {
//		for (Extension extension : point.getConnectedExtensions()) {
//			PluginDescriptor descr = extension.getDeclaringPluginDescriptor();
//            try {
//				getPluginManager().activatePlugin(descr.getId());
//			} catch (PluginLifecycleException e) {
//				Debug.println(getClass(), "Error loading plugin " + extension, e);;
//				// we could not load this plugin, but we shall continue
//				continue;
//			}
//		}
//	}

	/**
	 * @return the pluginsDirectoryName
	 */
	public String getPluginsDirectoryName() {
		return pluginsDirectoryName;
	}

	/**
	 * @param pluginsDirectoryName the pluginsDirectoryName to set
	 */
	public void setPluginsDirectoryName(String pluginsDirectoryName) {
		this.pluginsDirectoryName = pluginsDirectoryName;
	}
	
	/** System property that moves the per-user plug-in folder (default: <code>~/.unbbayes/plugins</code>). */
	public static final String USER_PLUGINS_PROPERTY = "unbbayes.user.plugins";

	private File userPluginsDirectory = null;

	/**
	 * The per-user plug-in folder, next to the read-only app folder (#1782): the value set with
	 * {@link #setUserPluginsDirectory(File)}, else the system property {@value #USER_PLUGINS_PROPERTY},
	 * else <code>.unbbayes/plugins</code> in the user's home. {@link #publishPlugins()} creates it on first start.
	 * @return the folder; it may not exist yet. Null only if the home folder is unknown.
	 */
	public File getUserPluginsDirectory() {
		if (userPluginsDirectory != null) {
			return userPluginsDirectory;
		}
		String configured = System.getProperty(USER_PLUGINS_PROPERTY);
		if (configured != null && configured.trim().length() > 0) {
			return new File(configured.trim());
		}
		String home = System.getProperty("user.home");
		return (home == null) ? null : new File(new File(home, ".unbbayes"), "plugins");
	}

	/** @param dir the per-user plug-in folder to use instead of the default; null restores the default. */
	public void setUserPluginsDirectory(File dir) {
		this.userPluginsDirectory = dir;
	}

	private File ownPluginsDirectory = null;

	/** @param dir UnBBayes' own folder for plug-ins to use instead of the default, see {@link #getOwnPluginsDirectory(Version)}; null restores it */
	public void setOwnPluginsDirectory(File dir) {
		this.ownPluginsDirectory = dir;
	}

	/**
	 * UnBBayes' own folder for plug-ins, which the plug-in manager changes (#4072): <code>~/.unbbayes/5/plugins</code> for UnBBayes 5. A folder chosen
	 * with {@link #setUserPluginsDirectory(File)} or {@value #USER_PLUGINS_PROPERTY} takes the place of both folders.
	 * @param core the version of the UnBBayes that is running
	 * @return the folder; it may not exist yet. Null only if the home folder is unknown
	 */
	public File getOwnPluginsDirectory(Version core) {
		if (ownPluginsDirectory != null) {
			return ownPluginsDirectory;
		}
		String configured = System.getProperty(USER_PLUGINS_PROPERTY);
		if (userPluginsDirectory != null || configured != null && configured.trim().length() > 0) {
			return getUserPluginsDirectory();
		}
		return PluginInstaller.getFolder(core.getMajor());
	}

	/**
	 * At the first publication, makes what waits for the restart (#4067), and then lists what UnBBayes' own folder holds. Empty if it is the same as the
	 * per-user folder, which is listed for it, or if this program runs without plug-ins on purpose.
	 */
	private File[] listOwnPlugins(Version core, File program) {
		if (core == null || Boolean.getBoolean(PLUGINS_OPTIONAL_PROPERTY)) {
			return new File[0];
		}
		File own = getOwnPluginsDirectory(core);
		if (own == null) {
			return new File[0];
		}
		File shared = getUserPluginsDirectory();
		if (!initialized) {
			PluginStart.run(own, program, shared, core);
		}
		return shared != null && own.getAbsoluteFile().equals(shared.getAbsoluteFile()) ? new File[0] : list(own);
	}

	private static File[] list(File dir) {
		File[] found = dir.isDirectory() ? dir.listFiles(file -> !file.getName().startsWith(".")) : null;
		if (found == null) {
			return new File[0];
		}
		Arrays.sort(found); // same order on every machine, so which of two copies of the same version loads is stable
		return found;
	}

	/** Creates the per-user folder if needed and lists what it holds; empty (never null) if there is none or it cannot be made. */
	private File[] listUserPlugins() {
		File dir = getUserPluginsDirectory();
		if (dir == null || Boolean.getBoolean(PLUGINS_OPTIONAL_PROPERTY)) {
			return new File[0];
		}
		if (!dir.exists() && !dir.mkdirs()) {
			Debug.println(getClass(), "Could not create the user plug-in folder " + dir);
		}
		return list(dir);
	}

	/** What a location says about its plug-in, or null if it cannot be read. */
	private ManifestInfo readManifest(PluginLocation location) {
		try {
			return getPluginManager().getRegistry().readManifestInfo(location.getManifestLocation());
		} catch (Throwable e) {
			Debug.println(getClass(), "Could not read the plug-in id of " + location, e);
			return null;
		}
	}

	/**
	 * Obtains the folder (or file) from where {@link #publishPlugins()} loads plugins.
	 * {@link #getPluginsDirectoryName()} is resolved with {@link ApplicationDirectory#resolve(String)},
	 * so a relative name (by default "plugins") is looked up next to the UnBBayes jar
	 * before the working directory, and launching UnBBayes from another folder still finds
	 * its plugins (issue #34).
	 * @return the resolved plugins folder. It may not exist.
	 */
	public File getPluginsDirectory() {
		return ApplicationDirectory.resolve(getPluginsDirectoryName());
	}
	
	/**
	 * The ID of the core plugin.
	 * @return the pluginCoreID
	 */
	public String getPluginCoreID() {
		return pluginCoreID;
	}

	/**
	 * The ID of the core plugin.
	 * @param pluginCoreID the pluginCoreID to set
	 */
	public void setPluginCoreID(String newPluginCoreID) {
		pluginCoreID = newPluginCoreID;
	}

	/**
	 * Tells us if the plugin infrastructure is already initialized (published).
	 * {@link #publishPlugins()} initializes the plugins.
	 * @return true if the plugins were published. False otherwise.
	 */
	public boolean isInitialized() {
		return initialized;
	}

	/**
	 * Triggers every listeners at {@link #getOnReloadListeners()}
	 * and at {@link #getWeakOnReloadListeners()}.
	 * @param origin : object that originated the notify event.
	 */
	public void notifyReload(Object origin) {
		// iterate on a copy of on reload listeners, so that we can avoid concurrent modification
		List<OnReloadActionListener> listeners = new ArrayList<UnBBayesPluginContextHolder.OnReloadActionListener>(this.getOnReloadListeners());
		// also notify weakly referenced listeners which were not garbage collected yet
		listeners.addAll(this.getWeakOnReloadListeners());
		for (OnReloadActionListener listener : listeners) {
			try{
				listener.onReload(new EventObject(origin));
			}catch (Throwable t) {
				Debug.println(getClass(), "Error during reloading", t);
			}
		}
	}
	
	/**
	 * Adds a new {@link OnReloadActionListener} into this plugin holder.
	 * These listeners will be trigged by {@link #notifyReload(Object)}
	 * @param listener
	 * @see #notifyReload(Object)
	 */
	public void addListener(OnReloadActionListener listener) {
		this.getOnReloadListeners().add(listener);
	}

	/**
	 * Adds a {@link OnReloadActionListener} which is only weakly referenced by this holder.
	 * Because this holder is a singleton, listeners added with {@link #addListener(OnReloadActionListener)}
	 * live (and keep alive everything they reference) until they are explicitly removed.
	 * Use this method instead for listeners owned by short-lived objects (e.g. network windows,
	 * controllers or I/O delegators): they stop being notified once garbage collected.
	 * <br/>
	 * <b>Important:</b> because the reference is weak, the caller must keep a strong
	 * reference to the listener (e.g. in a field of the owner object) for as long as
	 * it should be notified; an anonymous listener which is not stored anywhere else
	 * may be collected (and silently stop working) at any time.
	 * <br/>
	 * Adding the same listener instance more than once has no effect.
	 * @param listener : the listener to be notified by {@link #notifyReload(Object)}. Null is ignored.
	 * @see #removeListener(OnReloadActionListener)
	 * @see #getWeakOnReloadListeners()
	 */
	public void addWeakListener(OnReloadActionListener listener) {
		if (listener == null) {
			return;
		}
		synchronized (weakOnReloadListeners) {
			// remove references to collected listeners, so that the list stays bounded by the live listeners
			purgeWeakOnReloadListeners();
			for (WeakReference<OnReloadActionListener> ref : weakOnReloadListeners) {
				if (ref.get() == listener) {
					return;	// already registered
				}
			}
			weakOnReloadListeners.add(new WeakReference<OnReloadActionListener>(listener));
		}
	}

	/**
	 * Removes a listener added with either {@link #addListener(OnReloadActionListener)}
	 * or {@link #addWeakListener(OnReloadActionListener)}.
	 * @param listener : listener to be removed. Nothing happens if it is not registered.
	 */
	public void removeListener(OnReloadActionListener listener) {
		if (listener == null) {
			return;
		}
		this.getOnReloadListeners().remove(listener);
		synchronized (weakOnReloadListeners) {
			for (Iterator<WeakReference<OnReloadActionListener>> it = weakOnReloadListeners.iterator(); it.hasNext();) {
				OnReloadActionListener registered = it.next().get();
				if (registered == null || registered == listener) {
					it.remove();
				}
			}
		}
	}

	/**
	 * @return a new list (a snapshot) with the listeners added by {@link #addWeakListener(OnReloadActionListener)}
	 * that were not garbage collected yet. Changing the returned list does not affect this holder.
	 */
	public List<OnReloadActionListener> getWeakOnReloadListeners() {
		List<OnReloadActionListener> ret = new ArrayList<OnReloadActionListener>();
		synchronized (weakOnReloadListeners) {
			purgeWeakOnReloadListeners();
			for (WeakReference<OnReloadActionListener> ref : weakOnReloadListeners) {
				OnReloadActionListener listener = ref.get();
				if (listener != null) {
					ret.add(listener);
				}
			}
		}
		return ret;
	}

	/**
	 * Removes from {@link #weakOnReloadListeners} the references whose listeners were garbage collected.
	 * Callers must hold the lock of {@link #weakOnReloadListeners}.
	 */
	private void purgeWeakOnReloadListeners() {
		for (Iterator<WeakReference<OnReloadActionListener>> it = weakOnReloadListeners.iterator(); it.hasNext();) {
			if (it.next().get() == null) {
				it.remove();
			}
		}
	}

	/**
	 * @return the onReloadListeners
	 */
	public List<OnReloadActionListener> getOnReloadListeners() {
		return onReloadListeners;
	}

	/**
	 * @param onReloadListeners the onReloadListeners to set
	 */
	public void setOnReloadListeners(List<OnReloadActionListener> onReloadListeners) {
		this.onReloadListeners = onReloadListeners;
	}
	
	/**
	 * An interface to represent a listener, containing {@link #onReload(EventObject)}
	 * which shall be called on every plugin reload events (e.g. by pressing
	 * "reload plugins" button).
	 * This is useful if you implement hotplugging, which needs to 
	 * reload something when an event happens.
	 * @author Shou Matsumoto
	 *
	 */
	public interface OnReloadActionListener extends EventListener {
		/**
		 * This method will be called by UnBBayes when a plugin reload
		 * action is called.
		 * @param eventObject
		 */
		public abstract void onReload(EventObject eventObject);
	}

	/**
	 * @param pluginManager the pluginManager to set
	 */
	protected void setPluginManager(PluginManager pluginManager) {
		this.pluginManager = pluginManager;
	}

	/**
	 * This method checks if a given plugin descriptor is a valid plugin.
	 * If not valid, it returns a collection containing all plugin IDs
	 * that caused the descr to fail.
	 * 
	 * @param descr : descriptor of the plugin to perform sanity check.
	 * 
	 * @return non null collection. This is a collection containing all plugin IDs
	 * that caused the descr to fail.
	 */
	public Collection<String> getErroneousRequisiteID(PluginDescriptor descr) {
		// prepare return as non-null value
		Collection<String> ret = new ArrayList<String>();
		
		// checking what plugin dependency was erroneous, if something is wrong
		if (this.getPluginManager().isBadPlugin(descr)) {
			for (PluginPrerequisite requisite : descr.getPrerequisites()) {
				try {
					// TODO avoid this kind of exception driven test
					this.getPluginManager().getRegistry().getPluginDescriptor(requisite.getPluginId());
				} catch (Exception e) {
					ret.add(requisite.getPluginId());
				}
			}
		} else if (!this.getPluginManager().isPluginActivated(descr)) {
			try {
				// if the plugin was not already activated, activate it and try again.
				this.getPluginManager().activatePlugin(descr.getId());
			} catch (PluginLifecycleException e) {
				// if plugin activation was erroneous, that means the plugin itself was erroneous.
				// TODO avoid this kind of exception driven test
				ret.addAll(this.getErroneousRequisiteID(descr));
			}
		}
		
		return ret;
	}
	
	/**
	 * This method obtains a map containing an erroneous plugin ID as a key, mapped
	 * to a set of plugin ID's of the dependencies causing its erroneous state.
	 * You may use {@link #getPluginManager()}'s methods to extract the plugin
	 * descriptor from these IDs.
	 * @return : non-null map from plugin ID to all its erroneous dependencies (also, plugin IDs)
	 * @throws IOException : when a I/O access or plugin publish cannot be done.
	 */
	public Map<String, Set<String>> getErroneousPluginIDDependencyMap() throws IOException {
		// preparing  return
		Map<String, Set<String>> ret = new HashMap<String, Set<String>>();
		
		try {
	        // iterate over all IDs
	        for (PluginDescriptor desc : getPluginManager().getRegistry().getPluginDescriptors()) {
	        	try {
	        		ret.putAll(this.getErroneousPluginIDDependencyMap(desc.getId()));
	        	} catch (Throwable e) {
	    	    	continue;
	    	    } 
			}
	    } catch (Throwable e) {
	    	Debug.println(getClass(), "Error loading plugin dependency map", e);
	    } 
		
		return ret;
	}
	
	/**
	 * This method obtains a map containing an erroneous plugin ID as a key, mapped
	 * to a set of plugin ID's of the dependencies causing its erroneous state.
	 * You may use {@link #getPluginManager()}'s methods to extract the plugin
	 * descriptor from these IDs.
	 * @param extensionPointPluginID : this is the plugin ID from where this method will look for
	 * connected extension points. If null, the {@link #getPluginCoreID()} will
	 * be used. All extension points connected to this extensionPointPluginID will be checked
	 * @return : non-null map from plugin ID to all its erroneous dependencies (also, plugin IDs)
	 * @throws IOException : when a I/O access or plugin publish cannot be done.
	 */
	public Map<String, Set<String>> getErroneousPluginIDDependencyMap(String extensionPointPluginID) throws IOException {
		
		// preparing return
		Map<String, Set<String>> ret = new HashMap<String, Set<String>>();
		
		// the below code fixes incidents that happens when this method is called before plugin initialization
    	if (!this.isInitialized()) {
    		this.publishPlugins();
    	}
    	
    	// loads the "core" plugin, which is a stub that we use to declare extension points for core
	    PluginDescriptor core;
	    
	    try {
	    	if (extensionPointPluginID == null) {
	    		// no ID was informed. Use the default one
	    		core = this.getPluginManager().getRegistry().getPluginDescriptor(
	    					this.getPluginCoreID()
	    				);
	    	} else {
	    		// core id was informed. Use it to find connected extension points
	    		core = this.getPluginManager().getRegistry().getPluginDescriptor(
	    				extensionPointPluginID
	    				);
	    	}
		} catch (Throwable t) {
			// even the core plugin was erroneous... This may be serious, but let's report it as erroneous
			Debug.println(getClass(), "Error loading core plugin", t);
			ret.put(this.getPluginCoreID(), new HashSet<String>());	// assume core does not have dependencies
			return ret;
		}
        
	    // iterate over all extension points for core plugin
	    for (ExtensionPoint point : core.getExtensionPoints()) {
	    	try {
	    		for (Extension ext : point.getConnectedExtensions()) {
		    		try {
		    			PluginDescriptor descriptor = ext.getDeclaringPluginDescriptor();
		    			if (!this.getPluginManager().isPluginActivated(descriptor)) {
		    				// if the plugin is not active yet, lets test if it is valid by trying to activate it
		    				// TODO stop using this kind of exception based test
		    				try {
		    					this.getPluginManager().activatePlugin(descriptor.getId());
							} catch (Throwable e) {
								ret.put(descriptor.getId(), new HashSet<String>(this.getErroneousRequisiteID(descriptor)));
							}
		    			} else if (this.getPluginManager().isBadPlugin(descriptor)) {
		    				// if erroneous, fill the return map with the bad requisites
		    				ret.put(descriptor.getId(), new HashSet<String>(this.getErroneousRequisiteID(descriptor)));
		    			} 
		    		} catch (Throwable e) {
		    			Debug.println(getClass(), "Error loading extension for core plugin" + point, e);
		    			continue;
		    		}
		    	}
			} catch (Throwable e) {
				Debug.println(getClass(), "Error loading extension for core plugin" + point, e);
				continue;
			}
	    	
	    }
	    
	    return ret;

	}
}
