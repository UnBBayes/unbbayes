package unbbayes.util.extension.loader;

import org.java.plugin.registry.Documentation;
import org.java.plugin.registry.PluginElement;
import org.java.plugin.registry.PluginFragment;

/** What the parts of a plug-in's manifest share: their id and the plug-in that declares them. */
abstract class OwnElement<T extends PluginElement<T>> implements PluginElement<T> {

	final OwnPluginDescriptor plugin;

	private final String id;

	OwnElement(OwnPluginDescriptor plugin, String id) throws ManifestProblem {
		if (Xml.isBlank(id)) {
			throw new ManifestProblem("A manifest element has a blank id in plug-in " + plugin.getId());
		}
		this.plugin = plugin;
		this.id = id;
	}

	@Override
	public String getId() {
		return id;
	}

	/** @return the id preceded by the plug-in's, as JPF writes it */
	String uniqueId() {
		return plugin.getRegistry().makeUniqueId(plugin.getId(), id);
	}

	@Override
	public OwnPluginDescriptor getDeclaringPluginDescriptor() {
		return plugin;
	}

	@Override
	public PluginFragment getDeclaringPluginFragment() {
		return null; // fragments are refused
	}

	@Override
	public Documentation<T> getDocumentation() {
		throw Unsupported.method(getClass().getSimpleName() + ".getDocumentation");
	}

	@Override
	public String getDocsPath() {
		throw Unsupported.method(getClass().getSimpleName() + ".getDocsPath");
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (other == null || other.getClass() != getClass()) {
			return false;
		}
		OwnElement<?> element = (OwnElement<?>) other;
		return plugin.equals(element.plugin) && id.equals(element.id);
	}

	@Override
	public int hashCode() {
		return id.hashCode();
	}

	@Override
	public String toString() {
		return getClass().getSimpleName() + " " + plugin.getId() + "@" + id;
	}
}
