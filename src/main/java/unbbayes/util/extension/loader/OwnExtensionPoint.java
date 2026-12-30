package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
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

	/** The point this one names as its parent, valid or not; {@code null} if it names none or there is no such point. */
	private OwnExtensionPoint parent() {
		return hasParent()
				? (OwnExtensionPoint) plugin.getRegistry().declaredExtensionPoint(parentPluginId, parentPointId) : null;
	}

	/**
	 * This point, its parent, the parent's parent and so on. A broken manifest can make parents go in a circle, so it
	 * stops at a point already there; nothing here may follow parents by recursion.
	 */
	private Set<OwnExtensionPoint> lineage() {
		Set<OwnExtensionPoint> points = new LinkedHashSet<OwnExtensionPoint>();
		for (OwnExtensionPoint point = this; point != null && points.add(point); point = point.parent()) {
			// the step does the work
		}
		return points;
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
			// throws, as before, if the parent isn't a valid point
			plugin.getRegistry().getExtensionPoint(parentPluginId, parentPointId);
			for (OwnExtensionPoint point : lineage()) {
				for (ParameterDefinition definition : point.definitions) {
					if (ids.add(definition.getId())) {
						all.add(definition);
					}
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

	/**
	 * Every extension of this point, by unique id, in the order of the plug-ins' own maps, which is JPF's. Nothing is
	 * checked here: {@link #isValid} counts these, and checking an extension can ask whether a point, this one too,
	 * is valid.
	 */
	private List<Extension> extending() {
		List<Extension> found = new ArrayList<Extension>();
		for (PluginDescriptor other : plugin.getRegistry().getPluginDescriptors()) {
			for (Extension extension : other.getExtensions()) {
				if (plugin.getId().equals(extension.getExtendedPluginId())
						&& getId().equals(extension.getExtendedPointId())) {
					found.add(extension);
				}
			}
		}
		return found;
	}

	private void collectAvailable() {
		if (available != null) {
			return;
		}
		Map<String, Extension> all = new HashMap<String, Extension>();
		for (Extension extension : extending()) {
			all.put(extension.getUniqueId(), extension);
		}
		available = all;
	}

	/** Those that fit the point's parameter definitions. */
	private void collectConnected() {
		if (connected != null) {
			return;
		}
		Map<String, Extension> fitting = new HashMap<String, Extension>();
		for (Extension extension : extending()) {
			if (extension.isValid()) {
				fitting.put(extension.getUniqueId(), extension);
			}
		}
		connected = fitting;
	}

	@Override
	public Collection<Extension> getAvailableExtensions() {
		collectAvailable();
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
		collectConnected();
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

	/** Every parent exists, and each point of the line takes the number of extensions it has. */
	@Override
	public boolean isValid() {
		for (OwnExtensionPoint point : lineage()) {
			if (point.hasParent() && point.parent() == null || !point.multiplicityFits()) {
				return false;
			}
		}
		return true;
	}

	private boolean multiplicityFits() {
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
		for (OwnExtensionPoint point : lineage()) {
			if (!point.hasParent()) {
				return false;
			}
			if (point.parentPluginId.equals(other.getDeclaringPluginDescriptor().getId())
					&& point.parentPointId.equals(other.getId())) {
				return true;
			}
			if (plugin.getRegistry().findExtensionPoint(point.parentPluginId, point.parentPointId) == null) {
				return false;
			}
		}
		return false;
	}

	@Override
	public Collection<ExtensionPoint> getDescendants() {
		throw Unsupported.method("ExtensionPoint.getDescendants");
	}
}
