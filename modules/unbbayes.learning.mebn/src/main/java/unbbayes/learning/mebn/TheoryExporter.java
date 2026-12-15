package unbbayes.learning.mebn;

import java.io.File;
import java.io.IOException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.exception.TypeException;

/**
 * Turns a theory learned by python/mebn-learning (<code>theory.json</code>, format
 * <code>mebn-learning-theory/1</code>) into an MTheory, through the public API of the MEBN classes only (#1756).
 *
 * <p>Slice 1: the entity types of the schema. Relations, attributes, parents and local distributions follow in the
 * next slices (design note on #1756).
 */
public class TheoryExporter {

	/** The format of the files this exporter reads. */
	public static final String FORMAT = "mebn-learning-theory/1";

	/**
	 * @param theory the parsed <code>theory.json</code>
	 * @param name the name of the MTheory
	 * @return the MTheory
	 * @throws IllegalArgumentException if the format is not {@link #FORMAT} or the schema is malformed
	 */
	public MultiEntityBayesianNetwork export(JSONObject theory, String name) {
		String format = theory.optString("format", "");
		if (!FORMAT.equals(format)) {
			throw new IllegalArgumentException("Unsupported theory format '" + format + "'; expected " + FORMAT);
		}
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork(name);
		try {
			JSONArray types = theory.getJSONObject("schema").getJSONArray("types");
			for (int i = 0; i < types.length(); i++) {
				addEntityType(mebn, types.getString(i));
			}
		} catch (JSONException e) {
			throw new IllegalArgumentException("Malformed schema in the theory: " + e.getMessage(), e);
		}
		return mebn;
	}

	private void addEntityType(MultiEntityBayesianNetwork mebn, String type) {
		if (mebn.getNamesUsed().contains(type)) {
			throw new IllegalArgumentException("Duplicate name in the schema: " + type);
		}
		ObjectEntity entity;
		try {
			entity = mebn.getObjectEntityContainer().createObjectEntity(type,
					mebn.getObjectEntityContainer().getRootObjectEntity());
		} catch (TypeException e) {
			throw new IllegalArgumentException("The entity type '" + type + "' cannot be created: " + e.getMessage(), e);
		}
		if (entity == null) {
			throw new IllegalArgumentException("The entity type '" + type + "' cannot be created");
		}
		mebn.getNamesUsed().add(type);
	}

	/**
	 * Saves the MTheory as UBF (with its PR-OWL file beside it, as the MEBN editor does).
	 * The path is made canonical first: {@link UbfIO} writes the name of the .owl file relative to the canonical
	 * folder of the .ubf, and where a folder is reached through a link (/var is /private/var on macOS) it would
	 * write an absolute path instead, which does not load back.
	 * Workaround for https://github.com/UnBBayes/unbbayes/issues/1996 (the fix belongs in {@link UbfIO}).
	 */
	public void save(MultiEntityBayesianNetwork mebn, File ubf) throws IOException {
		UbfIO.getInstance().saveMebn(ubf.getCanonicalFile(), mebn);
	}
}
