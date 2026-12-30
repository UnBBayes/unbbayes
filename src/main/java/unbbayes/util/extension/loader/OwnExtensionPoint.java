package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionMultiplicity;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.PluginDescriptor;
import org.w3c.dom.Element;

/** An {@code <extension-point>} and the extensions that fit it. */
final class OwnExtensionPoint extends OwnElement<ExtensionPoint> implements ExtensionPoint {

	private final ExtensionMultiplicity multiplicity;
	private final String parentPluginId;
	private final String parentPointId;
	private final List<ParameterDefinition> definitions;

	private List<ParameterDefinition> merged;
	private Map<String, Extension> available;
	private Map<String, Extension> connected;

	OwnExtensionPoint(OwnPluginDescriptor plugin, Element element) throws ManifestProblem {
		super(plugin, Xml.attribute(element, "id"));
		String written = Xml.attribute(element, "extension-multiplicity");
		multiplicity = written == null ? ExtensionMultiplicity.ANY : ExtensionMultiplicity.fromCode(written);
		parentPointId = Xml.attribute(element, "parent-point-id");
		String parent = Xml.attribute(element, "parent-plugin-id");
		parentPluginId = parent == null && parentPointId != null ? plugin.getId() : parent;
		definitions = OwnParameterDefinition.read(this, null, element);
	}

	void registryChanged() {
		merged = null;
		available = null;
		connected = null;
	}

	private boolean hasParent() {
		return parentPluginId != null && parentPointId != null;
	}

	@Override
	public String getUniqueId() {
		return uniqueId();
	}

	@Override
	public ExtensionMultiplicity getMultiplicity() {
		return multiplicity;
	}

	/** Its own definitions, then those of its parents that it doesn't define again. */
	@Override
	public Collection<ParameterDefinition> getParameterDefinitions() {
		if (!hasParent()) {
			return Collections.unmodifiableList(definitions);
		}
		if (merged == null) {
			List<ParameterDefinition> all = new ArrayList<ParameterDefinition>(definitions);
			Set<String> ids = new HashSet<String>();
			for (ParameterDefinition definition : definitions) {
				ids.add(definition.getId());
			}
			ExtensionPoint parent = plugin.getRegistry().getExtensionPoint(parentPluginId, parentPointId);
			for (ParameterDefinition definition : parent.getParameterDefinitions()) {
				if (!ids.contains(definition.getId())) {
					all.add(definition);
				}
			}
			merged = all;
		}
		return Collections.unmodifiableList(merged);
	}

	@Override
	public ParameterDefinition getParameterDefinition(String definitionId) {
		for (ParameterDefinition definition : getParameterDefinitions()) {
			if (definition.getId().equals(definitionId)) {
				return definition;
			}
		}
		throw new IllegalArgumentException("parameter definition with ID " + definitionId
				+ " not found in extension point " + getUniqueId() + " and all its parents");
	}

	private void collectExtensions() {
		if (connected != null) {
			return;
		}
		Map<String, Extension> all = new HashMap<String, Extension>();
		Map<String, Extension> fitting = new HashMap<String, Extension>();
		for (PluginDescriptor other : plugin.getRegistry().getPluginDescriptors()) {
			for (Extension extension : other.getExtensions()) {
				if (plugin.getId().equals(extension.getExtendedPluginId())
						&& getId().equals(extension.getExtendedPointId())) {
					all.put(extension.getUniqueId(), extension);
					if (extension.isValid()) {
						fitting.put(extension.getUniqueId(), extension);
					}
				}
			}
		}
		available = all;
		connected = fitting;
	}

	@Override
	public Collection<Extension> getAvailableExtensions() {
		collectExtensions();
		return Collections.unmodifiableCollection(available.values());
	}

	@Override
	public Extension getAvailableExtension(String uniqueId) {
		throw Unsupported.method("ExtensionPoint.getAvailableExtension");
	}

	@Override
	public boolean isExtensionAvailable(String uniqueId) {
		throw Unsupported.method("ExtensionPoint.isExtensionAvailable");
	}

	@Override
	public Collection<Extension> getConnectedExtensions() {
		collectExtensions();
		return Collections.unmodifiableCollection(connected.values());
	}

	@Override
	public Extension getConnectedExtension(String uniqueId) {
		throw Unsupported.method("ExtensionPoint.getConnectedExtension");
	}

	@Override
	public boolean isExtensionConnected(String uniqueId) {
		throw Unsupported.method("ExtensionPoint.isExtensionConnected");
	}

	/** The parent point exists, and the number of extensions fits the point's multiplicity. */
	@Override
	public boolean isValid() {
		OwnPluginRegistry registry = plugin.getRegistry();
		if (hasParent() && registry.findExtensionPoint(parentPluginId, parentPointId) == null) {
			return false;
		}
		if (multiplicity == ExtensionMultiplicity.ANY) {
			return true;
		}
		Collection<Extension> all = getAvailableExtensions();
		if (multiplicity == ExtensionMultiplicity.ONE) {
			return all.size() == 1;
		}
		if (multiplicity == ExtensionMultiplicity.NONE) {
			return all.isEmpty();
		}
		Set<String> plugins = new HashSet<String>();
		for (Extension extension : all) {
			if (!plugins.add(extension.getDeclaringPluginDescriptor().getId())) {
				return false;
			}
		}
		return true;
	}

	@Override
	public String getParentPluginId() {
		return parentPluginId;
	}

	@Override
	public String getParentExtensionPointId() {
		return parentPointId;
	}

	@Override
	public boolean isSuccessorOf(ExtensionPoint other) {
		if (!hasParent()) {
			return false;
		}
		if (parentPluginId.equals(other.getDeclaringPluginDescriptor().getId()) && parentPointId.equals(other.getId())) {
			return true;
		}
		try {
			return plugin.getRegistry().getExtensionPoint(parentPluginId, parentPointId).isSuccessorOf(other);
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	@Override
	public Collection<ExtensionPoint> getDescendants() {
		throw Unsupported.method("ExtensionPoint.getDescendants");
	}
}
