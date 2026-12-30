package unbbayes.util.extension.loader;

import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.java.plugin.registry.Documentation;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.Library;
import org.java.plugin.registry.PluginAttribute;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginFragment;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.registry.Version;
import org.w3c.dom.Element;

/** What one {@code plugin.xml} declares. */
final class OwnPluginDescriptor implements PluginDescriptor {

	private final OwnPluginRegistry registry;
	private final URL location;
	private final String id;
	private final Version version;
	private final String vendor;
	private final String className;
	private final Documentation<PluginDescriptor> documentation;
	private final List<PluginAttribute> attributes = new ArrayList<PluginAttribute>();
	// hash maps with JPF's keys: the order of the imports decides which plug-in answers for a class, as in JPF
	private final Map<String, PluginPrerequisite> prerequisites = new HashMap<String, PluginPrerequisite>();
	private final Map<String, Library> libraries = new HashMap<String, Library>();
	private final Map<String, ExtensionPoint> extensionPoints = new HashMap<String, ExtensionPoint>();
	private final Map<String, Extension> extensions = new HashMap<String, Extension>();

	OwnPluginDescriptor(OwnPluginRegistry registry, URL location, Element root) throws ManifestProblem {
		this.registry = registry;
		this.location = location;
		id = Xml.attribute(root, "id");
		if (Xml.isBlank(id)) {
			throw new ManifestProblem("A plug-in has a blank id: " + location);
		}
		version = Version.parse(Xml.attribute(root, "version"));
		String written = Xml.attribute(root, "vendor");
		vendor = written == null ? "" : written;
		String pluginClass = Xml.attribute(root, "class");
		className = Xml.isBlank(pluginClass) ? null : pluginClass;
		Element doc = Xml.child(root, "doc");
		documentation = doc == null ? null : new OwnDocumentation<PluginDescriptor>(this, doc);
		for (Element each : Xml.children(Xml.child(root, "attributes"), "attribute")) {
			attributes.add(new OwnAttribute(this, null, each));
		}
		for (Element each : Xml.children(Xml.child(root, "requires"), "import")) {
			OwnPrerequisite needed = OwnPrerequisite.read(this, each);
			add(prerequisites, needed.getPluginId(), needed, "imports of plug-in");
		}
		for (Element each : Xml.children(Xml.child(root, "runtime"), "library")) {
			OwnLibrary library = new OwnLibrary(this, each);
			add(libraries, library.getId(), library, "library ID");
		}
		for (Element each : Xml.children(root, "extension-point")) {
			OwnExtensionPoint point = new OwnExtensionPoint(this, each);
			add(extensionPoints, point.getId(), point, "extension point ID");
		}
		for (Element each : Xml.children(root, "extension")) {
			OwnExtension extension = new OwnExtension(this, each);
			String target = extension.getExtendedPluginId();
			if (!id.equals(target) && !prerequisites.containsKey(target)) {
				throw new ManifestProblem("Extension " + extension.getId() + " of plug-in " + id + " extends plug-in "
						+ target + ", which it doesn't import");
			}
			add(extensions, extension.getId(), extension, "extension ID");
		}
	}

	private <V> void add(Map<String, V> map, String key, V value, String what) throws ManifestProblem {
		if (map.put(key, value) != null) {
			throw new ManifestProblem("Duplicate " + what + " " + key + " in plug-in " + id);
		}
	}

	/** Forgets what depends on the other plug-ins of the registry. */
	void registryChanged() {
		for (ExtensionPoint point : extensionPoints.values()) {
			((OwnExtensionPoint) point).registryChanged();
		}
		for (Extension extension : extensions.values()) {
			((OwnExtension) extension).registryChanged();
		}
	}

	@Override
	public String getId() {
		return id;
	}

	@Override
	public String getUniqueId() {
		return registry.makeUniqueId(id, version);
	}

	@Override
	public String getVendor() {
		return vendor;
	}

	@Override
	public Version getVersion() {
		return version;
	}

	@Override
	public Collection<PluginAttribute> getAttributes() {
		return Collections.unmodifiableList(attributes);
	}

	@Override
	public PluginAttribute getAttribute(String attributeId) {
		return OwnAttribute.only(getAttributes(attributeId), attributeId, this);
	}

	@Override
	public Collection<PluginAttribute> getAttributes(String attributeId) {
		return OwnAttribute.withId(attributes, attributeId);
	}

	@Override
	public Collection<PluginPrerequisite> getPrerequisites() {
		return Collections.unmodifiableCollection(prerequisites.values());
	}

	@Override
	public PluginPrerequisite getPrerequisite(String prerequisiteId) {
		return prerequisites.get(prerequisiteId); // by the needed plug-in's id, as in JPF
	}

	@Override
	public Collection<ExtensionPoint> getExtensionPoints() {
		return Collections.unmodifiableCollection(extensionPoints.values());
	}

	@Override
	public ExtensionPoint getExtensionPoint(String pointId) {
		return extensionPoints.get(pointId);
	}

	@Override
	public Collection<Extension> getExtensions() {
		return Collections.unmodifiableCollection(extensions.values());
	}

	@Override
	public Extension getExtension(String extensionId) {
		return extensions.get(extensionId);
	}

	@Override
	public Collection<Library> getLibraries() {
		return Collections.unmodifiableCollection(libraries.values());
	}

	@Override
	public Library getLibrary(String libraryId) {
		return libraries.get(libraryId);
	}

	@Override
	public OwnPluginRegistry getRegistry() {
		return registry;
	}

	@Override
	public String getPluginClassName() {
		return className;
	}

	@Override
	public Collection<PluginFragment> getFragments() {
		return Collections.<PluginFragment>emptyList();
	}

	@Override
	public URL getLocation() {
		return location;
	}

	@Override
	public Documentation<PluginDescriptor> getDocumentation() {
		return documentation;
	}

	@Override
	public String getDocsPath() {
		throw Unsupported.method("PluginDescriptor.getDocsPath");
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof OwnPluginDescriptor)) {
			return false;
		}
		OwnPluginDescriptor descriptor = (OwnPluginDescriptor) other;
		return getUniqueId().equals(descriptor.getUniqueId())
				&& location.toExternalForm().equals(descriptor.location.toExternalForm());
	}

	@Override
	public int hashCode() {
		return id.hashCode();
	}

	@Override
	public String toString() {
		return "OwnPluginDescriptor " + getUniqueId();
	}
}
