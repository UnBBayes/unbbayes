package unbbayes.util.extension.loader;

import org.java.plugin.registry.MatchingRule;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.registry.Version;
import org.w3c.dom.Element;

/** An {@code <import>}: another plug-in that this one needs. Optional, exported and reverse-lookup ones are refused. */
final class OwnPrerequisite extends OwnElement<PluginPrerequisite> implements PluginPrerequisite {

	private final String pluginId;
	private final Version pluginVersion;
	private final MatchingRule rule;
	/** true only in a registry that lists what is on the disk: an optional import is refused otherwise */
	private final boolean optional;

	static OwnPrerequisite read(OwnPluginDescriptor plugin, Element element) throws ManifestProblem {
		String needed = Xml.attribute(element, "plugin-id");
		if (Xml.isBlank(needed)) {
			throw new ManifestProblem("An import of plug-in " + plugin.getId() + " has a blank plugin-id");
		}
		if (needed.equals(plugin.getId())) {
			throw new ManifestProblem("Plug-in " + plugin.getId() + " imports itself");
		}
		for (String kind : new String[] { "optional", "exported", "reverse-lookup" }) {
			if ("true".equals(Xml.attribute(element, kind)) && !plugin.getRegistry().isForListing()) {
				String form = "its import of " + needed + " is " + kind + "=\"true\"";
				throw ManifestProblem.unsupported("Plug-in " + plugin.getId() + " is left out: " + form + ", which isn't supported",
						form);
			}
		}
		String id = Xml.attribute(element, "id");
		return new OwnPrerequisite(plugin, Xml.isBlank(id) ? "prerequisite:" + needed : id, needed, element);
	}

	private OwnPrerequisite(OwnPluginDescriptor plugin, String id, String needed, Element element) throws ManifestProblem {
		super(plugin, id);
		pluginId = needed;
		optional = "true".equals(Xml.attribute(element, "optional"));
		String version = Xml.attribute(element, "plugin-version");
		pluginVersion = version == null ? null : Version.parse(version);
		String match = Xml.attribute(element, "match");
		rule = match == null ? MatchingRule.COMPATIBLE : MatchingRule.fromCode(match);
	}

	@Override
	public String getUniqueId() {
		return uniqueId();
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

	@Override
	public boolean isExported() {
		return false;
	}

	@Override
	public boolean isOptional() {
		return optional;
	}

	@Override
	public boolean isReverseLookup() {
		return false;
	}

	@Override
	public boolean matches() {
		OwnPluginRegistry registry = plugin.getRegistry();
		if (!registry.isPluginDescriptorAvailable(pluginId)) {
			return false;
		}
		if (pluginVersion == null) {
			return true;
		}
		Version found = registry.getPluginDescriptor(pluginId).getVersion();
		if (rule == MatchingRule.EQUAL) {
			return found.equals(pluginVersion);
		}
		if (rule == MatchingRule.EQUIVALENT) {
			return found.isEquivalentTo(pluginVersion);
		}
		if (rule == MatchingRule.GREATER_OR_EQUAL) {
			return found.isGreaterOrEqualTo(pluginVersion);
		}
		return found.isCompatibleWith(pluginVersion);
	}
}
