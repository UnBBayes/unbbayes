package unbbayes.learning.mebn;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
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
			Map<String, ResidentNode> residents = new HashMap<String, ResidentNode>();
			JSONArray order = schema.getJSONArray("order");
			JSONObject families = theory.getJSONObject("families");
			for (int i = 0; i < order.length(); i++) {
				String attr = order.getString(i);
				JSONObject fam = families.getJSONObject(attr);
				JSONObject map = fam.getJSONObject("map");
				JSONArray features = map.getJSONArray("features");
				JSONObject declared = attrs.getJSONObject(attr);
				if (!declared.getString("etype").equals(fam.getString("entity_type"))
						|| declared.getInt("r") != fam.getInt("states")) {
					throw new IllegalArgumentException(attr + ": the family disagrees with the schema (entity type or number of states)");
				}
				if (!map.isNull("gate")) {
					notExported.add(attr + ": has a gate (not exported yet)");
					continue;
				}
				if (features.length() == 0) {
					residents.put(attr, addMarginalAttribute(mebn, attr, fam.getString("entity_type"),
							fam.getInt("states"), map.getJSONArray("table")));
					continue;
				}
				String why = unsupported(schema, fam, features);
				for (int j = 0; why == null && j < features.length(); j++) {
					String parent = features.getJSONObject(j).getString("attr");
					if (!residents.containsKey(parent)) {
						why = "parent " + parent + " is not exported";
					}
				}
				if (why != null) {
					notExported.add(attr + ": " + why + " (not exported yet)");
					continue;
				}
				residents.put(attr, addFamilyWithParents(mebn, schema, residents, attr, fam, features));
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
	private ResidentNode addMarginalAttribute(MultiEntityBayesianNetwork mebn, String name, String type, int states,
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
		return node;
	}

	/** The reason why a family with parents cannot be written yet, or null. */
	private String unsupported(JSONObject schema, JSONObject fam, JSONArray features) throws JSONException {
		if (!"table".equals(fam.optString("local_distribution", "table"))) {
			return "local distribution " + fam.optString("local_distribution");
		}
		for (int i = 0; i < features.length(); i++) {
			JSONObject f = features.getJSONObject(i);
			if (!"VALUE".equals(f.getJSONArray("agg").getString(0))) {
				return "aggregator " + f.getJSONArray("agg").getString(0);
			}
			JSONArray path = f.getJSONArray("path");
			for (int k = 0; k < path.length(); k++) {
				if (!path.getJSONObject(k).getBoolean("fwd")) {
					return "a path against a relation";
				}
			}
		}
		return null;
	}

	/**
	 * A family whose parents are all <code>VALUE</code> over paths that follow relations forwards (one related
	 * instance): one input node per feature, the context nodes that tie the ordinary variables along the paths, and a
	 * nested "if any ... have" script over the rows of the table (the first feature is the most significant, as in
	 * the learner's <code>config_index</code>).
	 */
	private ResidentNode addFamilyWithParents(MultiEntityBayesianNetwork mebn, JSONObject schema,
			Map<String, ResidentNode> residents, String name, JSONObject fam, JSONArray features) throws JSONException {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ObjectEntity childType = entity(mebn, fam.getString("entity_type"));
		ResidentNode node = addResident(mebn, mfrag, name, childType);
		node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		List<String> stateNames = addStates(mebn, node, name, fam.getInt("states"));
		// ordinary variables by the path that reaches them (the child's own is the empty path)
		Map<String, OrdinaryVariable> byPath = new HashMap<String, OrdinaryVariable>();
		byPath.put("", node.getOrdinaryVariableList().get(0));
		List<OrdinaryVariable> featureVars = new ArrayList<OrdinaryVariable>();
		List<ResidentNode> featureParents = new ArrayList<ResidentNode>();
		for (int j = 0; j < features.length(); j++) {
			JSONObject f = features.getJSONObject(j);
			JSONArray path = f.getJSONArray("path");
			String key = "";
			OrdinaryVariable current = byPath.get("");
			String currentType = fam.getString("entity_type");
			for (int k = 0; k < path.length(); k++) {
				String fk = path.getJSONObject(k).getString("fk");
				key = key + "/" + fk;
				OrdinaryVariable next = byPath.get(key);
				String nextType = fkTarget(schema, fk, currentType);
				if (next == null) {
					next = new OrdinaryVariable(uniqueOvName(mfrag, "o" + nextType), entity(mebn, nextType).getType(), mfrag);
					mfrag.addOrdinaryVariable(next);
					addEqualToContext(mebn, mfrag, name, byPath.size(), next, residentOf(mebn, fk), current);
					byPath.put(key, next);
				}
				current = next;
				currentType = nextType;
			}
			ResidentNode parent = residents.get(f.getString("attr"));
			if (parent == null) {
				throw new IllegalArgumentException(name + " has the parent " + f.getString("attr") + ", which is not exported");
			}
			addInput(mebn, mfrag, node, parent, current, name + "_in" + j);
			featureVars.add(current);
			featureParents.add(parent);
		}
		node.setTableFunction(familyScript(stateNames, fam.getJSONObject("map").getJSONArray("table"), featureVars,
				featureParents, 0, 0, features.length()));
		return node;
	}

	private List<String> addStates(MultiEntityBayesianNetwork mebn, ResidentNode node, String name, int states) {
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
		return stateNames;
	}

	private static String uniqueOvName(MFrag mfrag, String base) {
		String name = base;
		int n = 2;
		while (mfrag.getOrdinaryVariableByName(name) != null) {
			name = base + n++;
		}
		return name;
	}

	private static String fkTarget(JSONObject schema, String fk, String from) throws JSONException {
		JSONArray fks = schema.getJSONArray("fks");
		for (int i = 0; i < fks.length(); i++) {
			JSONObject o = fks.getJSONObject(i);
			if (o.getString("name").equals(fk)) {
				if (!o.getString("src").equals(from)) {
					throw new IllegalArgumentException("The relation " + fk + " does not start at " + from);
				}
				return o.getString("dst");
			}
		}
		throw new IllegalArgumentException("Unknown relation in a path: " + fk);
	}

	private ResidentNode residentOf(MultiEntityBayesianNetwork mebn, String relation) {
		for (MFrag m : mebn.getDomainMFragList()) {
			ResidentNode r = m.getDomainResidentNodeByName(relation);
			if (r != null) {
				return r;
			}
		}
		throw new IllegalArgumentException("The relation " + relation + " is not exported");
	}

	/** The context node <code>equalTo(target, relation(source))</code>. */
	private void addEqualToContext(MultiEntityBayesianNetwork mebn, MFrag mfrag, String owner, int index,
			OrdinaryVariable target, ResidentNode relation, OrdinaryVariable source) {
		String name = owner + "_ctx" + index;
		if (mebn.getNamesUsed().contains(name)) {
			throw new IllegalArgumentException("Duplicate name in the schema: " + name);
		}
		BuiltInRV equalTo = new BuiltInRVEqualTo();
		ContextNode ctx = new ContextNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		NodeFormulaTree root = new NodeFormulaTree(equalTo.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO,
				equalTo);
		root.setMnemonic(equalTo.getMnemonic());
		root.addChild(new NodeFormulaTree(target.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, target));
		ResidentNodePointer pointer = new ResidentNodePointer(relation, ctx);
		try {
			pointer.addOrdinaryVariable(source, 0);
		} catch (Exception e) {
			throw new IllegalStateException("Cannot bind " + source.getName() + " in " + name, e);
		}
		root.addChild(new NodeFormulaTree(relation.getName(), EnumType.OPERAND, EnumSubType.NODE, pointer));
		ctx.setFormulaTree(root);
		mfrag.addContextNode(ctx);
	}

	/** An input node that is an instance of {@code parent} on {@code ov}, and the edge from it to {@code child}. */
	private void addInput(MultiEntityBayesianNetwork mebn, MFrag mfrag, ResidentNode child, ResidentNode parent,
			OrdinaryVariable ov, String name) {
		if (mebn.getNamesUsed().contains(name)) {
			throw new IllegalArgumentException("Duplicate name in the schema: " + name);
		}
		InputNode input = new InputNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		mfrag.addInputNode(input);
		try {
			input.setInputInstanceOf(parent);
			input.getResidentNodePointer().addOrdinaryVariable(ov, 0);
			mfrag.addEdge(new Edge(input, child));
		} catch (Exception e) {
			throw new IllegalStateException("Cannot connect " + parent.getName() + " to " + child.getName(), e);
		}
	}

	/** The "then" part of an if: the grammar wants a statement, "[ ... ]", so a nested if goes inside brackets. */
	private static String then(String script) {
		return script.startsWith("if") ? "[ " + script + " ]" : script;
	}

	/**
	 * The script of the rows of a table: for feature {@code depth} one "if any o have (P = state)" per state, the
	 * last as the else, and inside each the script of the next feature.
	 */
	private String familyScript(List<String> childStates, JSONArray table, List<OrdinaryVariable> vars,
			List<ResidentNode> parents, int depth, int rowOffset, int features) throws JSONException {
		if (depth == features) {
			JSONArray row = table.getJSONArray(rowOffset);
			double[] p = new double[row.length()];
			for (int k = 0; k < p.length; k++) {
				p[k] = row.getDouble(k);
			}
			return LpdScript.table(childStates, p);
		}
		ResidentNode parent = parents.get(depth);
		List<String> states = new ArrayList<String>();
		for (unbbayes.prs.mebn.entity.Entity e : parent.getPossibleValueList()) {
			states.add(e.getName());
		}
		int stride = 1;
		for (int d = depth + 1; d < features; d++) {
			stride *= parents.get(d).getPossibleValueList().size();
		}
		StringBuilder sb = new StringBuilder();
		for (int s = 0; s < states.size(); s++) {
			String inner = familyScript(childStates, table, vars, parents, depth + 1, rowOffset + s * stride, features);
			if (s + 1 < states.size()) {
				sb.append(s == 0 ? "if" : "else if").append(" any ").append(vars.get(depth).getName()).append(" have ( ")
						.append(parent.getName()).append(" = ").append(states.get(s)).append(" ) ").append(then(inner)).append("\n");
			} else {
				sb.append("else ").append(inner).append("\n");
			}
		}
		return sb.toString();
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
