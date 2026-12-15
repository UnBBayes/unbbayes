package unbbayes.learning.mebn;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.exception.TypeException;

/**
 * Turns a theory learned by python/mebn-learning (<code>theory.json</code>, format
 * <code>mebn-learning-theory/1</code>) into an MTheory, through the public API of the MEBN classes only (#1756).
 *
 * <p>So far (slices 1 and 2 of the design note on #1756): the entity types, the relations (foreign keys, as resident
 * nodes with entity values and no parents) and the attributes that have no parents, with their table. A family with
 * parents or a gate is not exported yet and is listed in {@link #getNotExported()}.
 */
public class TheoryExporter {

	private final List<String> notExported = new ArrayList<String>();

	/** The families of the last theory exported that this version does not write yet, each with the reason. */
	public List<String> getNotExported() {
		return notExported;
	}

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
		notExported.clear();
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork(name);
		try {
			JSONObject schema = theory.getJSONObject("schema");
			JSONArray types = schema.getJSONArray("types");
			for (int i = 0; i < types.length(); i++) {
				addEntityType(mebn, types.getString(i));
			}
			JSONArray fks = schema.getJSONArray("fks");
			for (int i = 0; i < fks.length(); i++) {
				JSONObject fk = fks.getJSONObject(i);
				addRelation(mebn, fk.getString("name"), fk.getString("src"), fk.getString("dst"));
			}
			JSONObject attrs = new JSONObject();
			JSONArray attrList = schema.getJSONArray("attrs");
			for (int i = 0; i < attrList.length(); i++) {
				attrs.put(attrList.getJSONObject(i).getString("name"), attrList.getJSONObject(i));
			}
			JSONArray order = schema.getJSONArray("order");
			JSONObject families = theory.getJSONObject("families");
			for (int i = 0; i < order.length(); i++) {
				String attr = order.getString(i);
				JSONObject fam = families.getJSONObject(attr);
				JSONObject map = fam.getJSONObject("map");
				if (map.getJSONArray("features").length() > 0 || !map.isNull("gate")) {
					notExported.add(attr + ": has parents or a gate (not exported yet)");
					continue;
				}
				addMarginalAttribute(mebn, attr, fam.getString("entity_type"), fam.getInt("states"),
						map.getJSONArray("table"));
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

	private MFrag addMFrag(MultiEntityBayesianNetwork mebn, String name) {
		if (mebn.getNamesUsed().contains(name)) {
			throw new IllegalArgumentException("Duplicate name in the schema: " + name);
		}
		MFrag mfrag = new MFrag(name, mebn);
		mebn.getNamesUsed().add(name);
		mebn.addDomainMFrag(mfrag);
		return mfrag;
	}

	private ObjectEntity entity(MultiEntityBayesianNetwork mebn, String type) {
		ObjectEntity entity = mebn.getObjectEntityContainer().getObjectEntityByName(type);
		if (entity == null) {
			throw new IllegalArgumentException("Unknown entity type in the schema: " + type);
		}
		return entity;
	}

	/** A resident node of the given MFrag with one argument: an ordinary variable of the type of the entity. */
	private ResidentNode addResident(MultiEntityBayesianNetwork mebn, MFrag mfrag, String name, ObjectEntity argument) {
		if (mebn.getNamesUsed().contains(name)) {
			throw new IllegalArgumentException("Duplicate name in the schema: " + name);
		}
		OrdinaryVariable ov = new OrdinaryVariable("o" + argument.getName(), argument.getType(), mfrag);
		mfrag.addOrdinaryVariable(ov);
		ResidentNode node = new ResidentNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		mfrag.addResidentNode(node);
		try {
			node.addArgument(ov, true);
		} catch (Exception e) {
			throw new IllegalStateException("Cannot give the argument " + ov.getName() + " to " + name, e);
		}
		return node;
	}

	/** A foreign key: a resident node of the source entity whose values are the entities of the target. */
	private void addRelation(MultiEntityBayesianNetwork mebn, String name, String src, String dst) {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode node = addResident(mebn, mfrag, name, entity(mebn, src));
		ObjectEntity target = entity(mebn, dst);
		node.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
		node.addPossibleValueLink(target);
		target.addNodeToListIsPossibleValueOf(node);
	}

	/** An attribute without parents: a resident node with categorical states and one table. */
	private void addMarginalAttribute(MultiEntityBayesianNetwork mebn, String name, String type, int states,
			JSONArray table) throws JSONException {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode node = addResident(mebn, mfrag, name, entity(mebn, type));
		node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		List<String> stateNames = new ArrayList<String>();
		for (int k = 0; k < states; k++) {
			// not name_<number>: PR-OWL names the argument relationships of a node that way (Age_1), and the
			// individuals of one ontology must have distinct names
			String state = name + "_s" + k;
			if (mebn.getNamesUsed().contains(state)) {
				throw new IllegalArgumentException("Duplicate name in the schema: " + state);
			}
			CategoricalStateEntity value = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state);
			mebn.getNamesUsed().add(state);
			node.addPossibleValueLink(value);
			value.addNodeToListIsPossibleValueOf(node);
			stateNames.add(state);
		}
		if (table.length() != 1) {
			throw new IllegalArgumentException(name + " has no parents, so its table has one row, not " + table.length());
		}
		JSONArray row = table.getJSONArray(0);
		double[] p = new double[row.length()];
		for (int k = 0; k < p.length; k++) {
			p[k] = row.getDouble(k);
		}
		node.setTableFunction(LpdScript.table(stateNames, p));
	}

	/**
	 * Checks that the local distribution script of a resident node compiles.
	 *
	 * @throws unbbayes.prs.mebn.exception.MEBNException if it does not
	 */
	public static void checkScript(ResidentNode node) throws unbbayes.prs.mebn.exception.MEBNException {
		node.getCompiler().init(node.getTableFunction());
		node.getCompiler().parse();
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
