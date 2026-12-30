package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.ExtensionPoint.ParameterDefinition;
import org.java.plugin.registry.ParameterMultiplicity;
import org.java.plugin.registry.ParameterType;
import org.w3c.dom.Element;

/** A {@code <parameter-def>}: what an extension may or must say. */
final class OwnParameterDefinition extends OwnElement<ParameterDefinition> implements ParameterDefinition {

	private final OwnExtensionPoint point;
	private final ParameterMultiplicity multiplicity;
	private final ParameterType type;
	private final String customData;
	private final String defaultValue;
	private final Object parsedDefault;
	private final List<ParameterDefinition> subDefinitions;

	/** Reads the definitions that are directly inside an extension point or another definition. */
	static List<ParameterDefinition> read(OwnExtensionPoint point, OwnParameterDefinition parent, Element element)
			throws ManifestProblem {
		List<ParameterDefinition> definitions = new ArrayList<ParameterDefinition>();
		Set<String> ids = new HashSet<String>();
		for (Element each : Xml.children(element, "parameter-def")) {
			OwnParameterDefinition definition = new OwnParameterDefinition(point, each);
			if (!ids.add(definition.getId())) {
				throw new ManifestProblem("Duplicate parameter definition " + definition.getId() + " in extension point "
						+ point.getId() + " of plug-in " + point.getDeclaringPluginDescriptor().getId());
			}
			definitions.add(definition);
		}
		return definitions;
	}

	private OwnParameterDefinition(OwnExtensionPoint point, Element element) throws ManifestProblem {
		super(point.getDeclaringPluginDescriptor(), Xml.attribute(element, "id"));
		this.point = point;
		String written = Xml.attribute(element, "multiplicity");
		multiplicity = written == null ? ParameterMultiplicity.ONE : ParameterMultiplicity.fromCode(written);
		String code = Xml.attribute(element, "type");
		type = code == null ? ParameterType.STRING : ParameterType.fromCode(code);
		customData = Xml.attribute(element, "custom-data");
		defaultValue = Xml.attribute(element, "default-value");
		// checked while the plug-in is being registered, as in JPF: it can't name the plug-in's own parts
		ParameterValue parsed = ParameterValue.parse(plugin.getRegistry(), this, defaultValue);
		if (parsed.problem != null) {
			throw new ManifestProblem("Invalid default value \"" + defaultValue + "\" of parameter definition " + getId()
					+ " in plug-in " + plugin.getId() + ": " + parsed.problem);
		}
		parsedDefault = parsed.value;
		subDefinitions = type == ParameterType.ANY ? new ArrayList<ParameterDefinition>() : read(point, this, element);
	}

	Object parsedDefault() {
		return parsedDefault;
	}

	@Override
	public ParameterMultiplicity getMultiplicity() {
		return multiplicity;
	}

	@Override
	public ParameterType getType() {
		return type;
	}

	@Override
	public String getCustomData() {
		return customData;
	}

	@Override
	public String getDefaultValue() {
		return defaultValue;
	}

	@Override
	public Collection<ParameterDefinition> getSubDefinitions() {
		return Collections.unmodifiableList(subDefinitions);
	}

	@Override
	public ParameterDefinition getSubDefinition(String definitionId) {
		throw Unsupported.method("ParameterDefinition.getSubDefinition");
	}

	@Override
	public ExtensionPoint getDeclaringExtensionPoint() {
		return point;
	}

	@Override
	public ParameterDefinition getSuperDefinition() {
		throw Unsupported.method("ParameterDefinition.getSuperDefinition");
	}
}
