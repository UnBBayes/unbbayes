package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.ExtensionPoint.ParameterDefinition;
import org.java.plugin.registry.Library;
import org.java.plugin.registry.ParameterType;
import org.java.plugin.registry.PluginAttribute;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.registry.PluginRegistry;

/**
 * Everything a registry says through the methods that UnBBayes' loader implements, one fact a line, so that JPF's and
 * ours can be compared. Nothing is sorted: the order has to be the same too.
 */
final class RegistryDump {

	private final List<String> lines = new ArrayList<String>();
	private final PluginRegistry registry;

	private final boolean depending;

	private RegistryDump(PluginRegistry registry, boolean depending) {
		this.registry = registry;
		this.depending = depending;
	}

	/** @return the facts, joined with line breaks */
	static String of(PluginRegistry registry) {
		return of(registry, true);
	}

	/**
	 * @param depending whether to list the plug-ins that depend on each one: JPF overflows the stack on that for
	 *        plug-ins that import each other
	 */
	static String of(PluginRegistry registry, boolean depending) {
		RegistryDump dump = new RegistryDump(registry, depending);
		for (PluginDescriptor plugin : registry.getPluginDescriptors()) {
			dump.plugin(plugin);
		}
		return String.join("\n", dump.lines);
	}

	private void line(Object... parts) {
		StringBuilder line = new StringBuilder();
		for (Object part : parts) {
			line.append(part).append(' ');
		}
		lines.add(line.toString());
	}

	private void plugin(PluginDescriptor plugin) {
		line("plugin", plugin.getId(), plugin.getVersion(), plugin.getUniqueId(), plugin.getVendor(),
				plugin.getPluginClassName(), plugin.getLocation(),
				plugin.getDocumentation() == null ? null : plugin.getDocumentation().getCaption());
		attributes(plugin.getAttributes(), " ");
		for (PluginPrerequisite needed : plugin.getPrerequisites()) {
			line(" import", needed.getId(), needed.getUniqueId(), needed.getPluginId(), needed.getPluginVersion(),
					needed.getMatchingRule(), needed.isOptional(), needed.isExported(), needed.isReverseLookup(),
					needed.matches());
		}
		for (Library library : plugin.getLibraries()) {
			line(" library", library.getId(), library.getUniqueId(), library.getPath(), library.isCodeLibrary(),
					library.getExports(), library.getVersion());
		}
		for (ExtensionPoint point : plugin.getExtensionPoints()) {
			point(point);
		}
		for (Extension extension : plugin.getExtensions()) {
			line(" extension", extension.getId(), extension.getUniqueId(), extension.getExtendedPluginId(),
					extension.getExtendedPointId(), extension.isValid());
			// JPF's Parameter.getDefinition fails with a NullPointerException if the point doesn't exist
			if (registry.isPluginDescriptorAvailable(extension.getExtendedPluginId()) && registry
					.getPluginDescriptor(extension.getExtendedPluginId())
					.getExtensionPoint(extension.getExtendedPointId()) != null) {
				parameters(extension.getParameters(), "  ");
			}
		}
		if (depending) {
			line(" depending", ids(registry.getDependingPlugins(plugin)));
		}
	}

	private static List<String> ids(Collection<PluginDescriptor> plugins) {
		List<String> ids = new ArrayList<String>();
		for (PluginDescriptor plugin : plugins) {
			ids.add(plugin.getId());
		}
		return ids;
	}

	private void attributes(Collection<PluginAttribute> attributes, String indent) {
		for (PluginAttribute attribute : attributes) {
			line(indent + "attribute", attribute.getId(), attribute.getValue());
			attributes(attribute.getSubAttributes(), indent + " ");
		}
	}

	private void point(ExtensionPoint point) {
		line(" point", point.getId(), point.getUniqueId(), point.getMultiplicity(), point.getParentPluginId(),
				point.getParentExtensionPointId(), point.isValid(),
				registry.isExtensionPointAvailable(point.getDeclaringPluginDescriptor().getId(), point.getId()));
		for (PluginDescriptor plugin : registry.getPluginDescriptors()) {
			for (ExtensionPoint other : plugin.getExtensionPoints()) {
				if (point.isSuccessorOf(other)) {
					line("  inherits", other.getUniqueId());
				}
			}
		}
		try {
			definitions(point.getParameterDefinitions(), "  ");
		} catch (IllegalArgumentException e) {
			line("  definitions unknown: the parent is missing");
		}
		for (Extension extension : point.getAvailableExtensions()) {
			line("  available", extension.getUniqueId());
		}
		for (Extension extension : point.getConnectedExtensions()) {
			line("  connected", extension.getUniqueId());
		}
	}

	private void definitions(Collection<ParameterDefinition> definitions, String indent) {
		for (ParameterDefinition definition : definitions) {
			line(indent + "definition", definition.getId(), definition.getMultiplicity(), definition.getType(),
					definition.getCustomData(), definition.getDefaultValue(),
					definition.getDeclaringExtensionPoint().getUniqueId());
			definitions(definition.getSubDefinitions(), indent + " ");
		}
	}

	private void parameters(Collection<Extension.Parameter> parameters, String indent) {
		for (Extension.Parameter parameter : parameters) {
			ParameterDefinition definition = parameter.getDefinition();
			String value = null;
			if (definition != null
					&& (definition.getType() == ParameterType.STRING || definition.getType() == ParameterType.FIXED)) {
				try {
					value = parameter.valueAsString();
				} catch (UnsupportedOperationException e) {
					value = "(invalid)";
				}
			}
			line(indent + "parameter", parameter.getId(), parameter.rawValue(),
					definition == null ? null : definition.getId(), value, parameter.getDeclaringExtension().getId());
			parameters(parameter.getSubParameters(), indent + " ");
		}
	}
}
