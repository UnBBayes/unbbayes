package unbbayes.util.extension.loader;

import java.net.URL;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.java.plugin.PathResolver;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.Identity;
import org.java.plugin.registry.IntegrityCheckReport;
import org.java.plugin.registry.ManifestInfo;
import org.java.plugin.registry.ManifestProcessingException;
import org.java.plugin.registry.MatchingRule;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginFragment;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.registry.PluginRegistry;
import org.java.plugin.registry.Version;
import org.java.plugin.util.ExtendedProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;

/**
 * UnBBayes' implementation of JPF's {@link PluginRegistry}: the plug-ins that were read, and what connects to what.
 * <p>
 * A manifest that can't be used (broken, a fragment, an unsupported import or export) is left out, and the reason goes
 * to the log and to {@link #getRegistrationReport()}. As in JPF, a plug-in whose import is missing or has the wrong
 * version, or which is part of a cycle, stays in the registry: {@link PluginPrerequisite#matches()} says false for the
 * first two, and the plug-in manager refuses to start it.
 */
public class OwnPluginRegistry implements PluginRegistry {

	private static final Logger LOGGER = LoggerFactory.getLogger(OwnPluginRegistry.class);

	private static final char UNIQUE_SEPARATOR = '@';

	private final PluginXmlReader reader;
	// a hash map, so that the plug-ins come in the same order as in JPF
	private final Map<String, PluginDescriptor> plugins = new HashMap<String, PluginDescriptor>();
	private final OwnReport report = new OwnReport();
	/** Plug-in id to the form in its manifest that only JPF supports, in the order in which they were refused. */
	private final Map<String, String> unsupported = new LinkedHashMap<String, String>();

	/** An empty registry. */
	public OwnPluginRegistry() {
		this(new PluginXmlReader());
	}

	/** Whether the forms that only JPF supports are let through, see {@link #forListing()}. */
	private boolean listing;

	/**
	 * A registry to list what is on the disk, not to load it: a manifest with a form that only JPF supports is read like
	 * any other, so that the plug-in manager can show it and remove it. Never give it to a plug-in manager.
	 */
	static OwnPluginRegistry forListing() {
		OwnPluginRegistry registry = new OwnPluginRegistry();
		registry.listing = true;
		return registry;
	}

	/** @return whether this registry only lists plug-ins */
	boolean isForListing() {
		return listing;
	}

	/** @param reader what reads the manifests */
	OwnPluginRegistry(PluginXmlReader reader) {
		this.reader = reader;
	}

	/**
	 * Adds the plug-ins of these manifests. A plug-in that is already registered isn't replaced; of two new ones with one
	 * id, the higher version is taken.
	 *
	 * @return the plug-ins that were added, by the address of their manifest
	 */
	@Override
	public synchronized Map<String, Identity> register(URL[] manifests) throws ManifestProcessingException {
		// hash maps keyed as JPF's, so that the same one of two equal versions wins
		Map<String, URL> locations = new HashMap<String, URL>();
		Map<String, Element> roots = new HashMap<String, Element>();
		for (URL manifest : manifests) {
			try {
				Element root = reader.read(manifest).getDocumentElement();
				if ("plugin-fragment".equals(root.getNodeName())) {
					unsupported.put(Xml.attribute(root, "id"), "it is a plug-in fragment");
					refuse("Plug-in fragment " + Xml.attribute(root, "id") + " is left out: fragments aren't supported ("
							+ manifest + ")");
				} else if (!"plugin".equals(root.getNodeName())) {
					refuse("Not a plug-in manifest: " + manifest);
				} else {
					locations.put(manifest.toExternalForm(), manifest);
					roots.put(manifest.toExternalForm(), root);
				}
			} catch (Exception e) {
				refuse("Can't read the plug-in manifest " + manifest + ": " + e.getMessage());
			}
		}
		Map<String, String> chosen = new LinkedHashMap<String, String>(); // plug-in id to address
		Map<String, Version> versions = new HashMap<String, Version>();
		for (Map.Entry<String, Element> each : roots.entrySet()) {
			String id = Xml.attribute(each.getValue(), "id");
			if (plugins.containsKey(id)) {
				refuse("Plug-in " + id + " is already registered: " + each.getKey() + " is left out");
				continue;
			}
			Version version = Version.parse(Xml.attribute(each.getValue(), "version"));
			Version other = versions.get(id);
			if (other == null || other.compareTo(version) < 0) {
				if (other != null) {
					refuse("Plug-in " + id + " is there twice: " + chosen.get(id) + " is left out");
				}
				chosen.put(id, each.getKey());
				versions.put(id, version);
			} else {
				refuse("Plug-in " + id + " is there twice: " + each.getKey() + " is left out");
			}
		}
		Map<String, Identity> added = new HashMap<String, Identity>();
		// in the order of the addresses' hash map, as JPF registers them
		for (Map.Entry<String, Element> each : roots.entrySet()) {
			if (!each.getKey().equals(chosen.get(Xml.attribute(each.getValue(), "id")))) {
				continue;
			}
			try {
				OwnPluginDescriptor plugin = new OwnPluginDescriptor(this, locations.get(each.getKey()), each.getValue());
				plugins.put(plugin.getId(), plugin);
				added.put(each.getKey(), plugin);
			} catch (ManifestProcessingException e) {
				if (e instanceof ManifestProblem && ((ManifestProblem) e).getUnsupportedForm() != null) {
					unsupported.put(Xml.attribute(each.getValue(), "id"), ((ManifestProblem) e).getUnsupportedForm());
				}
				refuse(e.getMessage() + " (" + each.getKey() + ")");
			} catch (RuntimeException e) {
				refuse("Can't register " + each.getKey() + ": " + e);
			}
		}
		if (!added.isEmpty()) {
			for (PluginDescriptor plugin : plugins.values()) {
				((OwnPluginDescriptor) plugin).registryChanged();
			}
		}
		return added;
	}

	private void refuse(String message) {
		LOGGER.warn(message);
		report.add(IntegrityCheckReport.Error.MANIFEST_PROCESSING_FAILED, null, message);
	}

	/**
	 * The plug-ins that were left out only because their manifest has a form that our loader doesn't support and JPF does: a
	 * fragment, an optional, exported or reverse-lookup import, or a partial export. The application tells the user.
	 *
	 * @return plug-in id to what isn't supported, such as {@code its import of x is optional="true"}; a copy
	 */
	public synchronized Map<String, String> getUnsupported() {
		return new LinkedHashMap<String, String>(unsupported);
	}

	void reportInvalidExtension(Identity extension, String message) {
		report.add(IntegrityCheckReport.Error.INVALID_EXTENSION, extension, message);
	}

	/** What a manifest says about itself, without registering it. */
	@Override
	public ManifestInfo readManifestInfo(URL manifest) throws ManifestProcessingException {
		try {
			return new Info(reader.read(manifest).getDocumentElement());
		} catch (Exception e) {
			throw new ManifestProblem("Can't read the plug-in manifest " + manifest + ": " + e.getMessage(), e);
		}
	}

	@Override
	public Collection<String> unregister(String[] ids) {
		throw Unsupported.method("PluginRegistry.unregister");
	}

	@Override
	public synchronized PluginDescriptor getPluginDescriptor(String pluginId) {
		PluginDescriptor plugin = plugins.get(pluginId);
		if (plugin == null) {
			throw new IllegalArgumentException("unknown plug-in ID - " + pluginId);
		}
		return plugin;
	}

	@Override
	public synchronized boolean isPluginDescriptorAvailable(String pluginId) {
		return plugins.containsKey(pluginId);
	}

	@Override
	public synchronized Collection<PluginDescriptor> getPluginDescriptors() {
		return Collections.unmodifiableCollection(plugins.values());
	}

	/** @return the point, only if it exists and is valid */
	ExtensionPoint findExtensionPoint(String pluginId, String pointId) {
		ExtensionPoint point = declaredExtensionPoint(pluginId, pointId);
		return point != null && point.isValid() ? point : null;
	}

	/** The point as a manifest declares it, valid or not; {@code null} if there is none. */
	ExtensionPoint declaredExtensionPoint(String pluginId, String pointId) {
		PluginDescriptor plugin = plugins.get(pluginId);
		return plugin == null ? null : plugin.getExtensionPoint(pointId);
	}

	@Override
	public ExtensionPoint getExtensionPoint(String pluginId, String pointId) {
		if (!isPluginDescriptorAvailable(pluginId)) {
			throw new IllegalArgumentException("unknown plug-in ID " + pluginId + " provided for extension point " + pointId);
		}
		ExtensionPoint point = findExtensionPoint(pluginId, pointId);
		if (point == null) {
			throw new IllegalArgumentException("unknown extension point ID - " + makeUniqueId(pluginId, pointId));
		}
		return point;
	}

	@Override
	public ExtensionPoint getExtensionPoint(String uniqueId) {
		return getExtensionPoint(extractPluginId(uniqueId), extractId(uniqueId));
	}

	@Override
	public boolean isExtensionPointAvailable(String pluginId, String pointId) {
		return findExtensionPoint(pluginId, pointId) != null;
	}

	@Override
	public boolean isExtensionPointAvailable(String uniqueId) {
		return isExtensionPointAvailable(extractPluginId(uniqueId), extractId(uniqueId));
	}

	@Override
	public Collection<PluginFragment> getPluginFragments() {
		return Collections.<PluginFragment>emptyList(); // fragments are refused
	}

	@Override
	public Collection<PluginDescriptor> getDependingPlugins(PluginDescriptor descriptor) {
		Map<String, PluginDescriptor> found = new HashMap<String, PluginDescriptor>();
		collectDepending(descriptor, found);
		return found.values();
	}

	private void collectDepending(PluginDescriptor needed, Map<String, PluginDescriptor> found) {
		for (PluginDescriptor plugin : getPluginDescriptors()) {
			if (plugin.getId().equals(needed.getId())) {
				continue;
			}
			for (PluginPrerequisite prerequisite : plugin.getPrerequisites()) {
				if (prerequisite.getPluginId().equals(needed.getId()) && prerequisite.matches()) {
					if (!found.containsKey(plugin.getId())) {
						found.put(plugin.getId(), plugin);
						collectDepending(plugin, found);
					}
					break;
				}
			}
		}
	}

	@Override
	public IntegrityCheckReport checkIntegrity(PathResolver pathResolver) {
		return checkIntegrity(pathResolver, false);
	}

	/**
	 * A shorter check than JPF's: imports that are missing or have the wrong version, and extensions that don't fit their
	 * point. The path resolver isn't used: whether each library is there isn't checked.
	 *
	 * @param includeRegistrationReport whether to add what was left out when the plug-ins were registered
	 */
	@Override
	public synchronized IntegrityCheckReport checkIntegrity(PathResolver pathResolver, boolean includeRegistrationReport) {
		OwnReport found = new OwnReport();
		for (PluginDescriptor plugin : plugins.values()) {
			for (PluginPrerequisite needed : plugin.getPrerequisites()) {
				if (!needed.matches()) {
					found.add(IntegrityCheckReport.Error.UNSATISFIED_PREREQUISITE, plugin, "Plug-in " + plugin.getId()
							+ " needs plug-in " + needed.getPluginId() + ", which is missing or has another version");
				}
			}
			for (Extension extension : plugin.getExtensions()) {
				if (!extension.isValid()) {
					found.add(IntegrityCheckReport.Error.INVALID_EXTENSION, extension,
							"Extension " + extension.getUniqueId() + " doesn't fit its extension point");
				}
			}
		}
		if (includeRegistrationReport) {
			for (IntegrityCheckReport.ReportItem item : report.getItems()) {
				found.add(item.getCode(), item.getSource(), item.getMessage());
			}
		}
		return found;
	}

	/** The problems only: the manifests and extensions that were left out, each with its reason. */
	@Override
	public IntegrityCheckReport getRegistrationReport() {
		return report;
	}

	@Override
	public String makeUniqueId(String pluginId, String elementId) {
		return pluginId + UNIQUE_SEPARATOR + elementId;
	}

	@Override
	public String makeUniqueId(String pluginId, Version version) {
		return pluginId + UNIQUE_SEPARATOR + version;
	}

	@Override
	public String extractPluginId(String uniqueId) {
		return uniqueId.substring(0, separator(uniqueId));
	}

	@Override
	public String extractId(String uniqueId) {
		return uniqueId.substring(separator(uniqueId) + 1);
	}

	private static int separator(String uniqueId) {
		int at = uniqueId.indexOf(UNIQUE_SEPARATOR);
		if (at <= 0 || at >= uniqueId.length() - 1) {
			throw new IllegalArgumentException("invalid unique ID - " + uniqueId);
		}
		return at;
	}

	@Override
	public Version extractVersion(String uniqueId) {
		throw Unsupported.method("PluginRegistry.extractVersion");
	}

	@Override
	public void registerListener(RegistryChangeListener listener) {
		throw Unsupported.method("PluginRegistry.registerListener");
	}

	@Override
	public void unregisterListener(RegistryChangeListener listener) {
		throw Unsupported.method("PluginRegistry.unregisterListener");
	}

	@Override
	public void configure(ExtendedProperties configuration) {
		throw Unsupported.method("PluginRegistry.configure");
	}

	/** The head of a manifest. */
	private static final class Info implements ManifestInfo {

		private final String id;
		private final Version version;
		private final String vendor;
		private final String pluginId;
		private final Version pluginVersion;
		private final MatchingRule rule;

		Info(Element root) {
			id = Xml.attribute(root, "id");
			version = Version.parse(Xml.attribute(root, "version"));
			vendor = Xml.attribute(root, "vendor");
			pluginId = Xml.attribute(root, "plugin-id");
			String needed = Xml.attribute(root, "plugin-version");
			pluginVersion = needed == null ? null : Version.parse(needed);
			String match = Xml.attribute(root, "match");
			rule = match == null ? MatchingRule.COMPATIBLE : MatchingRule.fromCode(match); // JPF's default
		}

		@Override
		public String getId() {
			return id;
		}

		@Override
		public Version getVersion() {
			return version;
		}

		@Override
		public String getVendor() {
			return vendor;
		}

		@Override
		public String getPluginId() {
			return pluginId;
		}

		@Override
		public Version getPluginVersion() {
			return pluginVersion;
		}

		@Override
		public MatchingRule getMatchingRule() {
			return rule;
		}
	}
}
