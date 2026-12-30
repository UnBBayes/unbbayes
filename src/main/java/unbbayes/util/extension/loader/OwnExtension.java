package unbbayes.util.extension.loader;

import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.java.plugin.PathResolver;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.ExtensionPoint.ParameterDefinition;
import org.java.plugin.registry.ParameterMultiplicity;
import org.java.plugin.registry.ParameterType;
import org.java.plugin.registry.PluginDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;

/** An {@code <extension>}: what a plug-in adds to an extension point, if its parameters fit. */
final class OwnExtension extends OwnElement<Extension> implements Extension {

	private static final Logger LOGGER = LoggerFactory.getLogger(OwnExtension.class);

	private final String pluginId;
	private final String pointId;
	private final List<Parameter> parameters;
	private Boolean valid;

	OwnExtension(OwnPluginDescriptor plugin, Element element) throws ManifestProblem {
		super(plugin, Xml.attribute(element, "id"));
		pluginId = Xml.attribute(element, "plugin-id");
		pointId = Xml.attribute(element, "point-id");
		if (Xml.isBlank(pluginId) || Xml.isBlank(pointId)) {
			throw new ManifestProblem("Extension " + getId() + " of plug-in " + plugin.getId()
					+ " has a blank plugin-id or point-id");
		}
		parameters = read(null, element);
	}

	private List<Parameter> read(OwnParameter parent, Element element) throws ManifestProblem {
		List<Parameter> read = new ArrayList<Parameter>();
		for (Element each : Xml.children(element, "parameter")) {
			read.add(new OwnParameter(parent, each));
		}
		return Collections.unmodifiableList(read);
	}

	void registryChanged() {
		valid = null;
	}

	@Override
	public String getUniqueId() {
		return uniqueId();
	}

	@Override
	public Collection<Parameter> getParameters() {
		return parameters;
	}

	@Override
	public Parameter getParameter(String parameterId) {
		return only(parameters, parameterId);
	}

	@Override
	public Collection<Parameter> getParameters(String parameterId) {
		return withId(parameters, parameterId);
	}

	@Override
	public String getExtendedPluginId() {
		return pluginId;
	}

	@Override
	public String getExtendedPointId() {
		return pointId;
	}

	/** Checks the parameters as JPF does, and says once why an extension is left out. */
	@Override
	public boolean isValid() {
		if (valid == null) {
			String problem = findProblem();
			valid = problem == null;
			if (problem != null) {
				String line = "Plug-in " + plugin.getId() + ": extension " + getId() + " is left out: " + problem;
				LOGGER.warn(line);
				plugin.getRegistry().reportInvalidExtension(this, line);
			}
		}
		return valid;
	}

	private String findProblem() {
		ExtensionPoint point = point();
		if (point == null) {
			return "there is no extension point " + pluginId + "@" + pointId;
		}
		try {
			return findProblem(point.getParameterDefinitions(), parameters, "");
		} catch (IllegalArgumentException e) {
			return e.getMessage(); // the parent of the extension point is missing
		}
	}

	/** The point, whether or not it is valid itself. */
	private ExtensionPoint point() {
		OwnPluginRegistry registry = plugin.getRegistry();
		if (!registry.isPluginDescriptorAvailable(pluginId)) {
			return null;
		}
		return registry.getPluginDescriptor(pluginId).getExtensionPoint(pointId);
	}

	/** @return why the parameters don't fit the definitions, naming the parameter, or null */
	private static String findProblem(Collection<ParameterDefinition> definitions, Collection<Parameter> given,
			String path) {
		Map<String, List<Parameter>> byId = new LinkedHashMap<String, List<Parameter>>();
		for (Parameter parameter : given) {
			if (parameter.getDefinition() == null) {
				return "parameter " + path + parameter.getId() + ": the extension point doesn't declare it";
			}
			byId.computeIfAbsent(parameter.getId(), key -> new ArrayList<Parameter>()).add(parameter);
		}
		for (ParameterDefinition definition : definitions) {
			String name = path + definition.getId();
			List<Parameter> group = byId.getOrDefault(definition.getId(), Collections.<Parameter>emptyList());
			ParameterMultiplicity allowed = definition.getMultiplicity();
			boolean tooFew = group.isEmpty()
					&& (allowed == ParameterMultiplicity.ONE || allowed == ParameterMultiplicity.ONE_OR_MORE);
			boolean tooMany = group.size() > 1
					&& (allowed == ParameterMultiplicity.ONE || allowed == ParameterMultiplicity.NONE_OR_ONE);
			if (tooFew || tooMany) {
				return "parameter " + name + ": " + (tooFew ? "is missing" : "is given " + group.size() + " times")
						+ " (multiplicity " + allowed.toCode() + ")";
			}
			for (Parameter parameter : group) {
				ParameterValue parsed = ((OwnExtension.OwnParameter) parameter).parse();
				if (parsed.problem != null) {
					return "parameter " + name + ": " + parsed.problem;
				}
				if (definition.getType() != ParameterType.ANY) {
					String problem = findProblem(definition.getSubDefinitions(), parameter.getSubParameters(), name + "/");
					if (problem != null) {
						return problem;
					}
				}
			}
		}
		return null;
	}

	private static Collection<Parameter> withId(List<Parameter> all, String id) {
		List<Parameter> found = new ArrayList<Parameter>();
		for (Parameter parameter : all) {
			if (parameter.getId().equals(id)) {
				found.add(parameter);
			}
		}
		return Collections.unmodifiableList(found);
	}

	private Parameter only(List<Parameter> all, String id) {
		Collection<Parameter> found = withId(all, id);
		if (found.size() > 1) {
			throw new IllegalArgumentException("more than one parameter with ID " + id + " defined in extension "
					+ getUniqueId());
		}
		return found.isEmpty() ? null : found.iterator().next();
	}

	/** A {@code <parameter>} of an extension, with the ones nested in it. */
	final class OwnParameter extends OwnElement<Parameter> implements Parameter {

		private final OwnParameter parent;
		private final String raw;
		private final List<Parameter> subParameters;

		OwnParameter(OwnParameter parent, Element element) throws ManifestProblem {
			super(OwnExtension.this.plugin, Xml.attribute(element, "id"));
			this.parent = parent;
			Element body = Xml.child(element, "value"); // a <value> wins over the attribute
			raw = body == null ? Xml.attribute(element, "value") : body.getTextContent();
			subParameters = read(this, element);
		}

		/** Reads the text as the definition says. The definition must exist. */
		ParameterValue parse() {
			return ParameterValue.parse(plugin.getRegistry(), getDefinition(), raw);
		}

		@Override
		public String rawValue() {
			return raw == null ? "" : raw;
		}

		@Override
		public Collection<Parameter> getSubParameters() {
			return subParameters;
		}

		@Override
		public Parameter getSubParameter(String parameterId) {
			return only(subParameters, parameterId);
		}

		@Override
		public Collection<Parameter> getSubParameters(String parameterId) {
			return withId(subParameters, parameterId);
		}

		@Override
		public Extension getDeclaringExtension() {
			return OwnExtension.this;
		}

		/** Anything under a parameter of type {@code any} has that parameter's definition. */
		@Override
		public ParameterDefinition getDefinition() {
			Collection<ParameterDefinition> candidates;
			if (parent == null) {
				ExtensionPoint point = point();
				if (point == null) {
					return null;
				}
				try {
					candidates = point.getParameterDefinitions();
				} catch (IllegalArgumentException e) {
					return null; // the parent of the extension point is missing
				}
			} else {
				ParameterDefinition above = parent.getDefinition();
				if (above == null || above.getType() == ParameterType.ANY) {
					return above;
				}
				candidates = above.getSubDefinitions();
			}
			for (ParameterDefinition definition : candidates) {
				if (definition.getId().equals(getId())) {
					return definition;
				}
			}
			return null;
		}

		@Override
		public String valueAsString() {
			ParameterDefinition definition = getDefinition();
			ParameterValue parsed = definition == null ? null : parse();
			if (parsed == null || parsed.problem != null) {
				throw new UnsupportedOperationException("parameter value is invalid");
			}
			if (definition.getType() != ParameterType.STRING && definition.getType() != ParameterType.FIXED) {
				throw new UnsupportedOperationException("parameter type is not " + ParameterType.STRING);
			}
			return (String) (parsed.value != null ? parsed.value
					: ((OwnParameterDefinition) definition).parsedDefault());
		}

		@Override
		public Parameter getSuperParameter() {
			throw Unsupported.method("Parameter.getSuperParameter");
		}

		@Override
		public Boolean valueAsBoolean() {
			throw Unsupported.method("Parameter.valueAsBoolean");
		}

		@Override
		public Number valueAsNumber() {
			throw Unsupported.method("Parameter.valueAsNumber");
		}

		@Override
		public Date valueAsDate() {
			throw Unsupported.method("Parameter.valueAsDate");
		}

		@Override
		public PluginDescriptor valueAsPluginDescriptor() {
			throw Unsupported.method("Parameter.valueAsPluginDescriptor");
		}

		@Override
		public ExtensionPoint valueAsExtensionPoint() {
			throw Unsupported.method("Parameter.valueAsExtensionPoint");
		}

		@Override
		public Extension valueAsExtension() {
			throw Unsupported.method("Parameter.valueAsExtension");
		}

		@Override
		public URL valueAsUrl() {
			throw Unsupported.method("Parameter.valueAsUrl");
		}

		@Override
		public URL valueAsUrl(PathResolver resolver) {
			throw Unsupported.method("Parameter.valueAsUrl");
		}
	}
}
