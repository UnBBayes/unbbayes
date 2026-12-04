package unbbayes.actions;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A small builder for the JSON Schemas of action arguments (issue #486). Keeps the schemas
 * short to write and readable in the source:
 * <pre>
 * Schema.object()
 *     .required("name", Schema.string("The node's name"))
 *     .optional("states", Schema.strings("Its states"))
 * </pre>
 * The result is a plain JSON Schema object ({@code "type": "object"}), which is what MCP's
 * {@code inputSchema} and OpenAI-style tool definitions expect.
 */
public final class Schema {

	private final JSONObject properties = new JSONObject();
	private final JSONArray required = new JSONArray();
	private final Set<String> names = new LinkedHashSet<String>();

	private Schema() {
	}

	/** An empty object schema; add properties with {@link #required} and {@link #optional}. */
	public static Schema object() {
		return new Schema();
	}

	/** Adds a required property. */
	public Schema required(String name, JSONObject schema) {
		properties.put(name, schema);
		required.put(name);
		names.add(name);
		return this;
	}

	/** Adds an optional property. */
	public Schema optional(String name, JSONObject schema) {
		properties.put(name, schema);
		names.add(name);
		return this;
	}

	/** The property names, in the order added; for {@link Args#allowOnly(Set)}. */
	public Set<String> names() {
		return names;
	}

	/** The JSON Schema. Extra properties are not allowed. */
	public JSONObject toJSON() {
		JSONObject ret = new JSONObject();
		ret.put("type", "object");
		ret.put("properties", properties);
		if (required.length() > 0) {
			ret.put("required", required);
		}
		ret.put("additionalProperties", false);
		return ret;
	}

	/** A string property. */
	public static JSONObject string(String description) {
		return new JSONObject().put("type", "string").put("description", description);
	}

	/** A string property with a fixed set of values. */
	public static JSONObject choice(String description, String... values) {
		return string(description).put("enum", new JSONArray(Arrays.asList(values)));
	}

	/** A list-of-strings property. */
	public static JSONObject strings(String description) {
		return new JSONObject().put("type", "array").put("items", new JSONObject().put("type", "string"))
				.put("description", description);
	}

	/** A number property. */
	public static JSONObject number(String description) {
		return new JSONObject().put("type", "number").put("description", description);
	}

	/** A boolean property. */
	public static JSONObject bool(String description) {
		return new JSONObject().put("type", "boolean").put("description", description);
	}

	/** A free-form object property; {@code description} says what goes in it. */
	public static JSONObject anyObject(String description) {
		return new JSONObject().put("type", "object").put("description", description);
	}

	/** A list property whose items are described by {@code items}. */
	public static JSONObject list(String description, JSONObject items) {
		return new JSONObject().put("type", "array").put("items", items).put("description", description);
	}
}
