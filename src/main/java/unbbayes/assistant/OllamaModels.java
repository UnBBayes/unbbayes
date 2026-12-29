package unbbayes.assistant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The models in an Ollama's list, and where each one runs (issue #3479). Ollama also offers models that run on
 * its own servers, through the same address as the others. Its list marks them with {@code remote_model} and
 * {@code remote_host}; their names prove nothing.
 */
public final class OllamaModels {

	/** Where a model runs. */
	public enum Place {
		/** On the computer that the Ollama runs on. */
		WITH_OLLAMA,
		/** On Ollama's servers. */
		OLLAMAS_SERVERS,
		/** Not in the list, so it may be on Ollama's servers. */
		UNKNOWN
	}

	/** Name, and whether it runs elsewhere, in Ollama's order. */
	private final Map<String, Boolean> remote = new LinkedHashMap<String, Boolean>();

	/**
	 * @param tags the answer's text of Ollama's {@code /api/tags}
	 * @throws JSONException if it isn't one
	 */
	OllamaModels(String tags) throws JSONException {
		JSONArray models = new JSONObject(tags).optJSONArray("models");
		for (int i = 0; models != null && i < models.length(); i++) {
			JSONObject model = models.getJSONObject(i);
			remote.put(model.getString("name"),
					!model.optString("remote_model", "").isEmpty() || !model.optString("remote_host", "").isEmpty());
		}
	}

	/** All names, in Ollama's order. */
	public List<String> names() {
		return new ArrayList<String>(remote.keySet());
	}

	/** The names of the models that run on Ollama's own computer: the only ones UnBBayes may pick by itself. */
	public List<String> installed() {
		List<String> ret = names();
		ret.removeIf(remote::get);
		return ret;
	}

	/** Where the model runs. As in Ollama, a name without a tag means {@code :latest}. */
	public Place place(String model) {
		for (Map.Entry<String, Boolean> each : remote.entrySet()) {
			if (each.getKey().equalsIgnoreCase(model) || each.getKey().equalsIgnoreCase(model + ":latest")) {
				return each.getValue() ? Place.OLLAMAS_SERVERS : Place.WITH_OLLAMA;
			}
		}
		return Place.UNKNOWN;
	}
}
