package unbbayes.util.extension.loader;

import java.net.MalformedURLException;
import java.net.URL;
import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.StringTokenizer;

import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.ExtensionPoint.ParameterDefinition;
import org.java.plugin.registry.ParameterType;

/** A parameter's text read as its definition's type says, with the rules of JPF's value parser. */
final class ParameterValue {

	/** The value, or null if there is no text to read. */
	final Object value;

	/** Why the text doesn't fit, or null if it does. */
	final String problem;

	private ParameterValue(Object value, String problem) {
		this.value = value;
		this.problem = problem;
	}

	private static ParameterValue of(Object value) {
		return new ParameterValue(value, null);
	}

	private static ParameterValue wrong(String problem) {
		return new ParameterValue(null, problem);
	}

	static ParameterValue parse(OwnPluginRegistry registry, ParameterDefinition definition, String raw) {
		ParameterType type = definition.getType();
		if (raw == null || type == ParameterType.ANY || type == ParameterType.NULL) {
			return of(null);
		}
		if (type == ParameterType.STRING) {
			return of(raw);
		}
		String text = raw.trim();
		if (text.isEmpty()) {
			return of(null);
		}
		try {
			return parseTrimmed(registry, definition, type, text);
		} catch (ParseException e) {
			return wrong("\"" + text + "\" isn't a " + type.toCode());
		} catch (IllegalArgumentException e) {
			// an unknown plug-in, or an id without its "@"
			return wrong("\"" + text + "\" isn't a " + type.toCode() + ": " + e.getMessage());
		}
	}

	private static ParameterValue parseTrimmed(OwnPluginRegistry registry, ParameterDefinition definition,
			ParameterType type, String text) throws ParseException {
		String custom = definition.getCustomData();
		if (type == ParameterType.BOOLEAN) {
			if ("true".equals(text) || "false".equals(text)) {
				return of(Boolean.valueOf(text));
			}
			return wrong("\"" + text + "\" is neither true nor false");
		}
		if (type == ParameterType.NUMBER) {
			return of(NumberFormat.getInstance(Locale.ENGLISH).parse(text));
		}
		if (type == ParameterType.DATE) {
			return of(new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).parse(text));
		}
		if (type == ParameterType.TIME) {
			return of(new SimpleDateFormat("HH:mm:ss", Locale.ENGLISH).parse(text));
		}
		if (type == ParameterType.DATE_TIME) {
			return of(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).parse(text));
		}
		if (type == ParameterType.PLUGIN_ID) {
			return of(registry.getPluginDescriptor(text));
		}
		if (type == ParameterType.EXTENSION_POINT_ID) {
			ExtensionPoint point = findPoint(registry, text);
			if (point == null) {
				return wrong("there is no extension point " + text);
			}
			if (custom != null) {
				ExtensionPoint parent = findPoint(registry, custom);
				if (parent == null) {
					return wrong("there is no extension point " + custom + " (custom-data)");
				}
				if (!point.isSuccessorOf(parent)) {
					return wrong("extension point " + text + " doesn't inherit from " + custom);
				}
			}
			return of(point);
		}
		if (type == ParameterType.EXTENSION_ID) {
			Extension extension = null;
			for (Extension each : registry.getPluginDescriptor(registry.extractPluginId(text)).getExtensions()) {
				if (each.getId().equals(registry.extractId(text))) {
					extension = each;
				}
			}
			if (extension == null) {
				return wrong("there is no extension " + text);
			}
			if (custom != null) {
				ExtensionPoint wanted = findPoint(registry, custom);
				if (wanted == null) {
					return wrong("there is no extension point " + custom + " (custom-data)");
				}
				ExtensionPoint extended = findPoint(registry,
						registry.makeUniqueId(extension.getExtendedPluginId(), extension.getExtendedPointId()));
				if (extended == null) {
					return wrong("the point that extension " + text + " extends is unknown");
				}
				if (!extended.equals(wanted) && !extended.isSuccessorOf(wanted)) {
					return wrong("extension " + text + " doesn't extend " + custom);
				}
			}
			return of(extension);
		}
		if (type == ParameterType.FIXED) {
			StringTokenizer allowed = new StringTokenizer(custom == null ? "" : custom, "|");
			while (allowed.hasMoreTokens()) {
				if (text.equals(allowed.nextToken().trim())) {
					return of(text);
				}
			}
			return wrong("\"" + text + "\" isn't one of the allowed values " + custom);
		}
		try { // RESOURCE: an absolute address, or a path inside the plug-in, which has no value yet
			return of(new URL(text));
		} catch (MalformedURLException e) {
			return of(null);
		}
	}

	/** A point that exists: as in JPF, a parameter may name one that isn't valid. */
	private static ExtensionPoint findPoint(OwnPluginRegistry registry, String uniqueId) {
		return registry.declaredExtensionPoint(registry.extractPluginId(uniqueId), registry.extractId(uniqueId));
	}
}
