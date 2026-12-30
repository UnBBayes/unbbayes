package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.java.plugin.registry.PluginAttribute;
import org.w3c.dom.Element;

/** An {@code <attribute>} of a plug-in, with the ones nested in it. */
final class OwnAttribute extends OwnElement<PluginAttribute> implements PluginAttribute {

	private final String value;
	private final OwnAttribute parent;
	private final List<PluginAttribute> children = new ArrayList<PluginAttribute>();

	OwnAttribute(OwnPluginDescriptor plugin, OwnAttribute parent, Element element) throws ManifestProblem {
		super(plugin, Xml.attribute(element, "id"));
		this.parent = parent;
		String written = Xml.attribute(element, "value");
		value = written == null ? "" : written;
		for (Element child : Xml.children(element, "attribute")) {
			children.add(new OwnAttribute(plugin, this, child));
		}
	}

	@Override
	public String getValue() {
		return value;
	}

	@Override
	public Collection<PluginAttribute> getSubAttributes() {
		return Collections.unmodifiableList(children);
	}

	@Override
	public PluginAttribute getSubAttribute(String id) {
		return only(getSubAttributes(id), id, plugin);
	}

	@Override
	public Collection<PluginAttribute> getSubAttributes(String id) {
		return withId(children, id);
	}

	@Override
	public PluginAttribute getSuperAttribute() {
		return parent;
	}

	static Collection<PluginAttribute> withId(Collection<PluginAttribute> attributes, String id) {
		List<PluginAttribute> found = new ArrayList<PluginAttribute>();
		for (PluginAttribute attribute : attributes) {
			if (attribute.getId().equals(id)) {
				found.add(attribute);
			}
		}
		return Collections.unmodifiableList(found);
	}

	/** @return the one attribute, or null if there is none */
	static PluginAttribute only(Collection<PluginAttribute> found, String id, OwnPluginDescriptor plugin) {
		if (found.size() > 1) {
			throw new IllegalArgumentException("more than one attribute with ID " + id + " defined in plug-in "
					+ plugin.getUniqueId());
		}
		return found.isEmpty() ? null : found.iterator().next();
	}
}
