package unbbayes.learning.mebn;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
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
	private boolean nativeGates = true;
	/** Package-visible for the test of the noisy-or script, which needs the direct path context; always true in use. */
	boolean anyHelpers = true;
	/**
	 * An ANY helper reads a Boolean indicator of each related instance and has the chain option (#1759): c related instances cost c
	 * two-parent nodes, not r^c cells. Off by default: with it, UnBBayes' pruning of the SSBN (an enumeration of the routes of the network)
	 * can take for ever, so a query has to run with pruning off (RoundTrip does so by itself); the helper then is written over the
	 * instances themselves, tabulated over r^c cells.
	 */
	private boolean anyChain = false;
	/**
	 * R28 (#2175): an ANY over the children of a hub, or over the other children of the parent, is written as shared count nodes (an indicator
	 * per child, one hub count per group, an own-in node when the entity is one of the children) instead of a helper that reads every child.
	 * On by default; off only to compare with the direct form ({@code --any-as parents}). With {@link #setAnyChain} on, the chain wins.
	 */
	/** On by default; <code>-Dh9.hubcounts=false</code> is for a control run that compares the direct form with the hub form (the H9 engine report then says the default is off, and the harness refuses it). */
	/**
	 * The states of a helper node (indicator, own-in, hub feature, ANY helper): true and false, two. "Absurd" carries no mass in any of their tables,
	 * so a third state only multiplies the cells of every family that reads them (#2258). The names come from {@link #helperStateNames}, which
	 * both the builder and the cell guard call, so the guard counts the states of the nodes that are built.
	 */
	private boolean twoStateHelpers = true;

	/** The states of a hub count (R28 freezes them): the builder and the guard both read this list. */
	static final String[] HUB_COUNT_SUFFIXES = { "zero", "one", "many" };

	private static double log2(double x) {
		return Math.log(x) / Math.log(2);
	}

	/** log2 of the cells of a table: the product of the state counts of the node and of every parent. */
	static double cellsLog2(int... stateCounts) {
		double bits = 0;
		for (int n : stateCounts) {
			bits += log2(n);
		}
		return bits;
	}

	/** True when a table of that many bits is within the cell limit (2^20), exactly at the limit included. */
	static boolean withinCellLimit(double bits) {
		return bits <= CELL_LIMIT_BITS + 1e-9;
	}

	/**
	 * The state names of a helper node: true and false, named after the node, or (legacy Boolean) true, false and absurd. Both
	 * {@link #addTwoStates} and the cell guard take the count from here.
	 */
	static List<String> helperStateNames(String node, boolean legacyBoolean) {
		return legacyBoolean ? java.util.Arrays.asList("true", "false", "absurd") : java.util.Arrays.asList(node + "_true", node + "_false");
	}

	/** Development and test switch: with false, the hub-form and direct-form helpers are the old Boolean nodes with the absurd state. */
	void setTwoStateHelpers(boolean twoState) {
		this.twoStateHelpers = twoState;
	}
	/**
	 * The most common value of related instances (MODE) gets a helper node of its own, in the new table language (#3684). Off by default: such a family
	 * is then listed as not exported, as the registered studies say.
	 */
	private boolean modeHelpers = false;
	private boolean hubCounts = !"false".equals(System.getProperty("h9.hubcounts"));
	private final Map<String, ResidentNode> sharedNodes = new java.util.LinkedHashMap<String, ResidentNode>();
	private JSONArray hubReport = new JSONArray();

	/**
	 * A second feature on an attribute that an earlier feature of the family reads gets a deterministic copy node of its own (#2086). Always on
	 * in an export; the plain export gives wrong answers (the engine's bug), so this is not an option. Package-visible only so that a test can
	 * measure what the copy costs and reproduce the engine's bug.
	 */
	boolean copyForSameParent = true;
	private final Map<String, String> gateAs = new java.util.LinkedHashMap<String, String>();
	private final List<String> addedByExporter = new ArrayList<String>();

	/** The two ways a gate is written; the research lead's ruling on #1756 picks the first as the default. */
	public static final String GATE_AS_CONTEXT_NODE = "context_node";
	public static final String GATE_AS_INPUT_NODE = "input_node";

	/**
	 * Whether a gate is written as a context node of the family's own MFrag, with the gate-false row as the script's
	 * default distribution (MEBN's own mechanism; the default, "gate_as: context_node"). When false, or for a family the
	 * native route cannot write (an ANY first feature), the gate is an input node and an if-branch ("gate_as:
	 * input_node").
	 */
	public void setAnyChain(boolean anyChain) {
		this.anyChain = anyChain;
	}

	/** Whether an ANY over the children of a hub is written as count nodes: the default; the H9 run refuses an engine that says false. */
	public boolean isHubCounts() {
		return hubCounts;
	}

	public boolean isAnyChain() {
		return anyChain;
	}

	public void setHubCounts(boolean hubCounts) {
		this.hubCounts = hubCounts;
	}

	/** Whether the most common value of related instances is written, exactly, through a helper node; it needs MEBN 1.25.0 to be read. */
	public void setModeHelpers(boolean modeHelpers) {
		this.modeHelpers = modeHelpers;
	}

	/** The features written as hub counts in the last export, one object each: family, feature, shape, and the keys of the nodes. */
	public JSONArray getHubReport() {
		return hubReport;
	}

	public void setNativeGates(boolean nativeGates) {
		this.nativeGates = nativeGates;
	}

	/** For each gated family of the last export, how its gate was written ({@link #GATE_AS_CONTEXT_NODE} or {@link #GATE_AS_INPUT_NODE}). */
	public Map<String, String> getGateAs() {
		return gateAs;
	}

	private JSONObject report = new JSONObject();

	/**
	 * log2 of the largest table UnBBayes can build for one node: an SSBN has one parent node per related instance, so the
	 * table of an entity with c related instances of a parent with r states has states * r^c cells, in an array of floats.
	 */
	public static final int CELL_LIMIT_BITS = 20;

	/**
	 * The export report of the last export: for every family its fidelity class ({@code exact}, or {@code not_exported}
	 * with the reason, which is the research lead's {@code substituted} class: it is never counted), how its gate was
	 * written, the largest number of related instances it has in the training data and the log2 of the size of its table
	 * there, and whether UnBBayes can build that table; and the notes. {@code approximated} is true when some family is not
	 * exported. {@code counts} is true when every family is exact and can be built on the training data. Names are the
	 * learner's; when some of them are not identifiers UnBBayes accepts, {@code names} maps each to the identifier the MTheory
	 * uses ({@link Identifiers}, #2700).
	 */
	public JSONObject getReport() {
		return report;
	}

	private final Map<String, String> gateSub = new java.util.LinkedHashMap<String, String>();

	/** For each gated family of the last export, the name of its subclass node. */
	public Map<String, String> getGateSubclass() {
		return gateSub;
	}

	/**
	 * Notes for the export report. Whoever queries an exported MTheory needs the second one: with a native gate
	 * (<code>gate_as: context_node</code>) UnBBayes evaluates the gate as a context node against the findings; if the
	 * subclass is not observed for an entity it cannot prove the context and silently uses the gate-false (default)
	 * row, with no warning, whatever the parent. {@link RoundTrip} warns about it.
	 */
	public List<String> getExportNotes() {
		List<String> notes = new ArrayList<String>(addedByExporter);
		notes.add("Give every entity a finding for each of its relations (foreign keys). A missing one means that nobody knows the link: UnBBayes counts every "
				+ "entity that it could be, each as much as it explains the other findings (MEBN 1.26.0 or later, #4173). It doesn't mean that there is no link. The learner "
				+ "never saw an entity without one, so the model has no answer for that. RoundTrip warns (#2118).");
		if (gateAs.containsValue(GATE_AS_CONTEXT_NODE)) {
			notes.add("Native gates (gate_as: context_node) need the subclass observed for every queried entity: when it is not, UnBBayes "
					+ "cannot prove the context node and silently uses the gate-false (default) row. Gates written as input nodes "
					+ "(gate_as: input_node) marginalise the subclass instead.");
		}
		if (!numbersAsStates.isEmpty()) {
			notes.add("These columns of numbers are written with their groups as states, because they have empty cells or a cut that is infinite: " + String.join(", ", numbersAsStates)
					+ ". The model learned empty cells as a state of their own, and no number stands for that.");
		}
		return notes;
	}

	/** What the exporter put in the MTheory that the learner did not learn (the subclass tables). */
	public List<String> getAddedByExporter() {
		return addedByExporter;
	}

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
		return export(theory, name, Collections.<String, List<String>> emptyMap());
	}

	/**
	 * {@link #export(JSONObject, String)}, with the states named after the values in the user's tables (#3013). The answers are the same.
	 *
	 * @param labels template -> the value each of its states stands for, in the learner's order ({@code labels.json})
	 * @return the MTheory; {@link #getMapping()} has the way back from its names
	 * @throws IllegalArgumentException also when the labels are not this theory's
	 */
	public MultiEntityBayesianNetwork export(JSONObject theory, String name, JSONObject labels) throws JSONException {
		// the export without the labels has every other name the MTheory will have: nodes, MFrags, variables, helpers
		MultiEntityBayesianNetwork plain = export(theory, name);
		java.util.Set<String> taken = new java.util.HashSet<String>(plain.getNamesUsed());
		taken.add(name);
		for (MFrag mfrag : plain.getMFragList()) {
			for (Node n : mfrag.getNodes()) {
				taken.add(n.getName());
			}
		}
		Map<String, List<String>> names = StateNames.plan(theory.getJSONObject("schema"), labels, taken);
		Map<String, List<String>> byNode = new HashMap<String, List<String>>();
		for (Map.Entry<String, List<String>> e : names.entrySet()) {
			byNode.put(Identifiers.of(e.getKey()), e.getValue());
		}
		MultiEntityBayesianNetwork mebn = export(theory, name, byNode);
		mapping = StateNames.mapping(theory.getJSONObject("schema"), labels, names);
		for (Map.Entry<String, ResidentNode> e : groupNodes.entrySet()) {
			JSONObject attributes = mapping.getJSONObject("attributes");
			for (String attr : attributes.keySet()) {
				if (attributes.getJSONObject(attr).getString("written").equals(e.getKey())) {
					attributes.getJSONObject(attr).put("number", new JSONObject().put("group", e.getValue().getName())
							.put("whole", numbers.getJSONObject(attr).optBoolean("whole", false))); // not the cuts: they can be values of the user's tables
				}
			}
		}
		return mebn;
	}

	/** The mapping of the last export with labels ({@link StateNames#FORMAT}), or null. */
	public JSONObject getMapping() {
		return mapping;
	}

	private JSONObject mapping;
	/** The cuts of the columns of numbers, by the learner's name; null when they are written as states. */
	private JSONObject numbers;
	/** The two nodes of each column of numbers in the last export: the node of its groups, by the name of its number. */
	private final Map<String, ResidentNode> groupNodes = new java.util.LinkedHashMap<String, ResidentNode>();
	/** The nodes of all columns, of which some may not be written yet. */
	private final java.util.Set<String> columns = new java.util.HashSet<String>();
	private final List<String> numbersAsStates = new ArrayList<String>();

	/**
	 * Writes the columns of numbers as numbers (#3398), each with a second node for its groups. Without this, as before, only the groups are
	 * in the MTheory, as states.
	 *
	 * @param numbers {@code groups.json} of the data folder: column -> the {@code edges} of its groups, and {@code whole} for whole numbers
	 */
	public void setNumbers(JSONObject numbers) {
		this.numbers = numbers;
	}

	/** The state names of each attribute's node, in the learner's order; empty for the learner's own {@code <node>_s<k>}. */
	private Map<String, List<String>> namedStates = Collections.emptyMap();

	private MultiEntityBayesianNetwork export(JSONObject theory, String name, Map<String, List<String>> namedStates) {
		this.namedStates = namedStates;
		mapping = null;
		String format = theory.optString("format", "");
		if (!FORMAT.equals(format)) {
			throw new IllegalArgumentException("Unsupported theory format '" + format + "'; expected " + FORMAT);
		}
		notExported.clear();
		gateAs.clear();
		report = new JSONObject();
		gateSub.clear();
		addedByExporter.clear();
		sharedNodes.clear();
		groupNodes.clear();
		numbersAsStates.clear();
		hubReport = new JSONArray();
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork(name);
		// #2700: UnBBayes' table compiler reads a node name as letters, digits and underscores; import's names have dots
		// (Table.Column). Every name is written as its identifier, and the report maps them back.
		Map<String, String> names;
		Map<String, NumberNodes.Cuts> cuts;
		try {
			cuts = cutsOf(theory.getJSONObject("schema"));
			names = Identifiers.plan(theory.getJSONObject("schema"));
			if (!names.isEmpty()) {
				theory = Identifiers.renameTheory(theory, names); // schema positions only (#2711)
			}
		} catch (JSONException e) {
			throw new IllegalArgumentException("Malformed schema in the theory: " + e.getMessage(), e);
		}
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
			Map<String, ResidentNode> subs = new HashMap<String, ResidentNode>();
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
				if (features.length() == 0) {
					ResidentNode node = addMarginalAttribute(mebn, attr, fam.getString("entity_type"), fam.getInt("states"), map.getJSONArray("table"));
					residents.put(attr, cuts.containsKey(attr) ? splitNumber(mebn, node, cuts.get(attr)) : node);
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
				ResidentNode node = addFamilyWithParents(mebn, schema, residents, subs, theory.optJSONObject("subclass_shares"), attr, fam, features);
				residents.put(attr, cuts.containsKey(attr) ? splitNumber(mebn, node, cuts.get(attr)) : node);
			}
			report = buildReport(schema, order, families, residents);
			if (!names.isEmpty()) {
				// the report speaks the learner's names; "names" says how each one is written in the MTheory
				report = Identifiers.renameReport(report, Identifiers.inverse(names)); // names in their positions only (#2711)
				report.put("names", new JSONObject(names));
				for (int i = 0; i < notExported.size(); i++) { // its messages begin with the family's name
					notExported.set(i, learnersNames(notExported.get(i), names));
				}
			}
			if (!groupNodes.isEmpty()) {
				Map<String, String> learners = Identifiers.inverse(names);
				JSONObject written = new JSONObject();
				for (Map.Entry<String, ResidentNode> e : groupNodes.entrySet()) {
					String attr = learners.containsKey(e.getKey()) ? learners.get(e.getKey()) : e.getKey();
					written.put(attr, new JSONObject().put("number", e.getKey()).put("group", e.getValue().getName()));
				}
				report.put("numbers", written);
			}
		} catch (JSONException e) {
			throw new IllegalArgumentException("Malformed schema in the theory: " + e.getMessage(), e);
		}
		for (MFrag mfrag : mebn.getMFragList()) {
			layOut(mfrag);
		}
		return mebn;
	}

	/** The cuts of each column of numbers that can be a number in the MTheory, by its node's name. */
	private Map<String, NumberNodes.Cuts> cutsOf(JSONObject schema) throws JSONException {
		Map<String, NumberNodes.Cuts> out = new HashMap<String, NumberNodes.Cuts>();
		JSONArray attrs = schema.getJSONArray("attrs");
		columns.clear();
		for (int i = 0; i < attrs.length(); i++) {
			columns.add(Identifiers.of(attrs.getJSONObject(i).getString("name")));
		}
		for (int i = 0; numbers != null && i < attrs.length(); i++) {
			String attr = attrs.getJSONObject(i).getString("name");
			JSONObject column = numbers.optJSONObject(attr);
			if (column == null) {
				continue;
			}
			NumberNodes.Cuts read = NumberNodes.read(column);
			if (read == null) {
				numbersAsStates.add(attr);
				continue;
			}
			int groups = read.edges.size() + 1, states = attrs.getJSONObject(i).getInt("r");
			if (states == groups + 1) {
				numbersAsStates.add(attr); // empty cells are a state of their own, and no number stands for them
			} else if (states != groups) {
				throw new IllegalArgumentException("The cuts are not of this theory: " + attr + " has " + states + " states and " + groups + " groups");
			} else {
				out.put(Identifiers.of(attr), read);
			}
		}
		return out;
	}

	/**
	 * Makes the learned node a number and adds the node of its groups.
	 *
	 * @return the node of the groups, which the other tables read
	 */
	private ResidentNode splitNumber(MultiEntityBayesianNetwork mebn, ResidentNode node, NumberNodes.Cuts cuts) {
		List<Entity> entities = new ArrayList<Entity>(node.getPossibleValueList());
		List<String> states = StateNames.of(mebn, node.getName());
		if (states == null) {
			states = new ArrayList<String>();
			for (int k = 0; k < entities.size(); k++) {
				states.add(node.getName() + "_s" + k);
			}
		}
		NumberNodes.makeNumber(node, states, cuts);
		String name = node.getName() + NumberNodes.GROUP;
		for (int n = 2; columns.contains(name) || mebn.getNamesUsed().contains(name) || mebn.getNamesUsed().contains(name + "_MFrag"); n++) {
			name = node.getName() + NumberNodes.GROUP + "_" + n;
		}
		// in an MFrag of its own: where the number's context fails, the group must still follow from the number
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		OrdinaryVariable learned = node.getOrdinaryVariableList().get(0);
		ResidentNode group = addResident(mebn, mfrag, name, entity(mebn, learned.getValueType().getName().replaceAll("_label$", "")));
		group.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		for (Entity state : entities) {
			group.addPossibleValueLink(state);
			((CategoricalStateEntity) state).addNodeToListIsPossibleValueOf(group);
		}
		StateNames.remember(mebn, name, states);
		OrdinaryVariable own = group.getOrdinaryVariableList().get(0);
		addInput(mebn, mfrag, group, node, own, name + "_in0");
		group.setTableFunction(NumberNodes.groupOf(node, own.getName(), states, cuts.edges));
		groupNodes.put(node.getName(), group);
		return group;
	}

	/** {@code text} with each identifier of {@code names} that stands as a whole word put back as the learner's name. */
	static String learnersNames(String text, Map<String, String> names) {
		for (Map.Entry<String, String> e : names.entrySet()) {
			text = text.replaceAll("\\b" + java.util.regex.Pattern.quote(e.getValue()) + "\\b",
					java.util.regex.Matcher.quoteReplacement(e.getKey()));
		}
		return text;
	}

	/** Left and top margin of an MFrag's layout, in the editor's units (#2485). */
	static final double LAYOUT_MARGIN = 60;
	/** Distance between two columns of an MFrag's layout: wide enough for a node's name in the editor. */
	static final double LAYOUT_COLUMN = 200;
	/** Distance between two rows of an MFrag's layout. */
	static final double LAYOUT_ROW = 110;

	/**
	 * Gives every node of {@code mfrag} its own position (#2485), so that the MEBN editor does not draw them in one pile at
	 * (0, 0): one row per kind of node, from the top, context nodes, ordinary variables, input nodes and resident nodes, in the
	 * order the exporter added them, one column apart. A position is only drawing: no answer of the engine depends on it.
	 * <p>
	 * It runs once, at the end of {@link #export}: a node added to the MFrag afterwards (in the editor, or by code) keeps (0, 0), and
	 * {@link #save} does not lay the MFrag out again (#2503).
	 */
	static void layOut(MFrag mfrag) {
		java.util.List<java.util.List<? extends Node>> rows = new ArrayList<java.util.List<? extends Node>>();
		rows.add(mfrag.getContextNodeList());
		rows.add(mfrag.getOrdinaryVariableList());
		rows.add(mfrag.getInputNodeList());
		rows.add(mfrag.getResidentNodeList());
		int row = 0;
		for (java.util.List<? extends Node> nodes : rows) {
			if (nodes.isEmpty()) {
				continue;
			}
			for (int col = 0; col < nodes.size(); col++) {
				nodes.get(col).setPosition(LAYOUT_MARGIN + col * LAYOUT_COLUMN, LAYOUT_MARGIN + row * LAYOUT_ROW);
			}
			row++;
		}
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

	/**
	 * The states of a resident node in the learner's order. An MTheory whose states are named after the data (#3013) has its order in
	 * {@link StateNames}. In any other, state k is {@code <node name>_s<k>} (#2182). UnBBayes keeps a node's possible-value list sorted by name,
	 * not in creation order, so from 11 states up ({@code A_s10} sorts before {@code A_s2}) a position in that list is not a state index. A node whose states do
	 * not all follow that pattern (a Boolean one, an object-entity one) keeps the list order.
	 */
	static List<String> stateNames(ResidentNode node) {
		List<String> named = StateNames.of(node.getMFrag().getMultiEntityBayesianNetwork(), node.getName());
		if (named != null) {
			return named;
		}
		List<String> listed = new ArrayList<String>();
		for (unbbayes.prs.mebn.entity.Entity e : node.getPossibleValueList()) {
			listed.add(e.getName());
		}
		String prefix = NumberNodes.stateOwner(node) + "_s";
		String[] byIndex = new String[listed.size()];
		for (String name : listed) {
			int k = stateIndex(prefix, name);
			if (k < 0 || k >= byIndex.length || byIndex[k] != null) {
				if (listed.size() > 10) {
					// a categorical node this large that does not follow the pattern is read in UnBBayes' sorted order, which is not the learner's: say so (#2182, review)
					java.util.logging.Logger.getLogger(TheoryExporter.class.getName()).warning("The states of " + node.getName() + " (" + listed.size()
							+ ") do not follow the pattern " + prefix + "<k>: read in UnBBayes' list order, which is sorted by name");
				}
				return listed;
			}
			byIndex[k] = name;
		}
		return java.util.Arrays.asList(byIndex);
	}

	/** The k of {@code <prefix>k}, or -1 when the name does not have that form. */
	static int stateIndex(String prefix, String name) {
		if (!name.startsWith(prefix) || name.length() == prefix.length() || name.length() > prefix.length() + 9) {
			return -1;
		}
		for (int i = prefix.length(); i < name.length(); i++) {
			if (!Character.isDigit(name.charAt(i))) {
				return -1;
			}
		}
		return Integer.parseInt(name.substring(prefix.length()));
	}

	/** An attribute without parents: a resident node with categorical states and one table. */
	private ResidentNode addMarginalAttribute(MultiEntityBayesianNetwork mebn, String name, String type, int states,
			JSONArray table) throws JSONException {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode node = addResident(mebn, mfrag, name, entity(mebn, type));
		node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		List<String> stateNames = addStates(mebn, node, name, states, namedStates.get(name));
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

	private JSONObject buildReport(JSONObject schema, JSONArray order, JSONObject families,
			Map<String, ResidentNode> residents) throws JSONException {
		JSONObject out = new JSONObject();
		JSONObject fams = new JSONObject();
		boolean approximated = false;
		boolean counts = true;
		for (int i = 0; i < order.length(); i++) {
			String attr = order.getString(i);
			JSONObject fam = families.getJSONObject(attr);
			JSONObject entry = new JSONObject();
			if (!residents.containsKey(attr)) {
				String why = "";
				for (String n : notExported) {
					if (n.startsWith(attr + ":")) {
						why = n.substring(attr.length() + 1).trim();
					}
				}
				entry.put("fidelity", "not_exported").put("reason", why).put("approximated", true);
				approximated = true;
				counts = false;
			} else {
				JSONObject map = fam.getJSONObject("map");
				JSONArray related = map.optJSONArray("related");
				double bits = Math.log(fam.getInt("states")) / Math.log(2);
				int most = 0;
				double hubBits = 0;
				double modeBits = 0;
				JSONArray features = map.getJSONArray("features");
				for (int j = 0; j < features.length(); j++) {
					JSONObject f = features.getJSONObject(j);
					int c = 1;
					if (related != null && j < related.length()) {
						c = Math.max(1, related.getJSONObject(j).getInt("max"));
					}
					most = Math.max(most, c);
					boolean chained = anyChain && anyHelpers && "ANY".equals(f.getJSONArray("agg").getString(0)) && toMany(f.getJSONArray("path"));
					HubShape hub = !chained && hubCounts && anyHelpers && "ANY".equals(f.getJSONArray("agg").getString(0)) && toMany(f.getJSONArray("path"))
							? hubShape(schema, fam.getString("entity_type"), f.getJSONArray("path")) : null;
					if (hub != null) {
						// the feature is a parent of the family with the helper's states; the hub count has (its own states) x (helper states)^(c + own)
						// cells for c children, and the guard applies to it. The entity itself is one of the children of its own hub, so for the own
						// shape the hub count reads c + 1 indicators (the learner's c leaves the entity out). The state counts are those of the nodes built.
						int helperStates = helperStateNames("", !twoStateHelpers).size();
						int[] countTable = new int[1 + c + (hub.own ? 1 : 0)];
						java.util.Arrays.fill(countTable, helperStates);
						countTable[0] = HUB_COUNT_SUFFIXES.length;
						bits += cellsLog2(helperStates);
						hubBits = Math.max(hubBits, cellsLog2(countTable));
						continue;
					}
					if ("MODE".equals(f.getJSONArray("agg").getString(0))) {
						// the family reads the helper: the parent's states and "none". The helper's own table has a parent per related instance
						int states = parentStates(schema, f.getString("attr"));
						bits += cellsLog2(states + 1);
						modeBits = Math.max(modeBits, cellsLog2(states + 1) + c * log2(states));
						continue;
					}
					// a chained helper is one three-state parent whatever c is; otherwise one parent per related instance
					bits += chained ? cellsLog2(helperStateNames("", true).size()) /* the chain helper stays Boolean, with its absurd state */ : c * Math.log(parentStates(schema, f.getString("attr"))) / Math.log(2);
				}
				boolean buildable = withinCellLimit(bits) && withinCellLimit(hubBits) && withinCellLimit(modeBits);
				if (modeBits > 0) {
					entry.put("mode_table_cells_log2", modeBits);
				}
				if (hubBits > 0) {
					entry.put("hub_count_table_cells_log2", hubBits);
				}
				entry.put("fidelity", "exact").put("max_related_instances", most).put("table_cells_log2", bits)
						.put("buildable_on_training_data", buildable);
				if (!buildable) {
					counts = false;
				}
				if (gateAs.containsKey(attr)) {
					entry.put("gate_as", gateAs.get(attr));
				}
			}
			fams.put(attr, entry);
		}
		out.put("families", fams).put("approximated", approximated).put("counts", counts)
				.put("cell_limit_bits", CELL_LIMIT_BITS).put("notes", new JSONArray(getExportNotes())).put("hub_counts", hubReport);
		return out;
	}

	private static int parentStates(JSONObject schema, String attr) throws JSONException {
		JSONArray attrs = schema.getJSONArray("attrs");
		for (int i = 0; i < attrs.length(); i++) {
			if (attrs.getJSONObject(i).getString("name").equals(attr)) {
				return attrs.getJSONObject(i).getInt("r");
			}
		}
		throw new IllegalArgumentException("Unknown attribute: " + attr);
	}

	/** The reason why a family with parents cannot be written yet, or null. */
	private String unsupported(JSONObject schema, JSONObject fam, JSONArray features) throws JSONException {
		if (!"table".equals(fam.optString("local_distribution", "table"))) {
			return "local distribution " + fam.optString("local_distribution");
		}
		for (int i = 0; i < features.length(); i++) {
			JSONObject f = features.getJSONObject(i);
			String kind = f.getJSONArray("agg").getString(0);
			if (!"VALUE".equals(kind) && !"ANY".equals(kind) && !("MODE".equals(kind) && modeHelpers)) {
				return "aggregator " + kind;
			}
			JSONArray path = f.getJSONArray("path");
			String type = fam.getString("entity_type");
			for (int k = 0; k < path.length(); k++) {
				JSONObject step = path.getJSONObject(k);
				type = stepEnd(schema, step.getString("fk"), step.getBoolean("fwd"), type);
			}
		}
		return null;
	}

	/** The type reached by one step of a path. */
	private static String stepEnd(JSONObject schema, String fk, boolean fwd, String from) throws JSONException {
		JSONArray fks = schema.getJSONArray("fks");
		for (int i = 0; i < fks.length(); i++) {
			JSONObject o = fks.getJSONObject(i);
			if (o.getString("name").equals(fk)) {
				String start = fwd ? o.getString("src") : o.getString("dst");
				if (!start.equals(from)) {
					throw new IllegalArgumentException("The relation " + fk + " does not start at " + from);
				}
				return fwd ? o.getString("dst") : o.getString("src");
			}
		}
		throw new IllegalArgumentException("Unknown relation in a path: " + fk);
	}

	/**
	 * A family with parents: one input node per feature, the context nodes that tie the ordinary variables along the
	 * paths (a forward step is <code>equalTo(next, f(current))</code>, a backward one
	 * <code>equalTo(current, f(next))</code>), an input node for the gate when there is one, and a nested "if any ...
	 * have" script over the rows of the table (the first feature is the most significant, as in the learner's
	 * <code>config_index</code>). An <code>ANY(v)</code> feature has two states, false then true. A gated table has
	 * one more row, the last, used when the gate fails.
	 */
	private ResidentNode addFamilyWithParents(MultiEntityBayesianNetwork mebn, JSONObject schema,
			Map<String, ResidentNode> residents, Map<String, ResidentNode> subs, JSONObject shares, String name,
			JSONObject fam, JSONArray features) throws JSONException {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ObjectEntity childType = entity(mebn, fam.getString("entity_type"));
		ResidentNode node = addResident(mebn, mfrag, name, childType);
		node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		List<String> stateNames = addStates(mebn, node, name, fam.getInt("states"), namedStates.get(name));
		OrdinaryVariable own = node.getOrdinaryVariableList().get(0);
		// ordinary variables by the path that reaches them (the child's own is the empty path)
		Map<String, OrdinaryVariable> byPath = new HashMap<String, OrdinaryVariable>();
		byPath.put("", own);
		List<OrdinaryVariable> vars = new ArrayList<OrdinaryVariable>();
		List<ResidentNode> parents = new ArrayList<ResidentNode>();
		List<String> kinds = new ArrayList<String>();
		List<Integer> values = new ArrayList<Integer>();
		java.util.Set<String> attrsRead = new java.util.HashSet<String>();
		for (int j = 0; j < features.length(); j++) {
			JSONObject f = features.getJSONObject(j);
			JSONArray path = f.getJSONArray("path");
			String kind0 = f.getJSONArray("agg").getString(0);
			HubShape hub = "ANY".equals(kind0) && toMany(path) && anyHelpers && hubCounts && !anyChain
					? hubShape(schema, fam.getString("entity_type"), path) : null;
			if (hub != null) {
				ResidentNode feature = addHubFeature(mebn, schema, residents, name, j, fam.getString("entity_type"), f, hub);
				addInput(mebn, mfrag, node, feature, own, name + "_in" + j);
				vars.add(own);
				parents.add(feature);
				kinds.add("ANY");
				int trueAt = 0;
				for (int e = 0; e < feature.getPossibleValueList().size(); e++) {
					if (feature.getPossibleValueList().get(e).getName().equals(helperTrue(feature))) {
						trueAt = e;
					}
				}
				values.add(trueAt);
				continue;
			}
			if ("ANY".equals(kind0) && toMany(path) && anyHelpers) {
				// an ANY over a to-many slot is a helper resident node of its own, always (#1756, slice 7: one rule, so no path context is left in the family for the slot). With its path context in this MFrag,
				// an entity with no related instance would fail the context of the whole MFrag and drop every other parent (the gate,
				// the other features), whose conditions then read false and give the last else row
				ResidentNode helper = addAnyHelper(mebn, schema, residents, name, j, fam.getString("entity_type"), f);
				addInput(mebn, mfrag, node, helper, own, name + "_in" + j);
				vars.add(own);
				parents.add(helper);
				kinds.add("ANY");
				int trueAt = 0;
				for (int e = 0; e < helper.getPossibleValueList().size(); e++) {
					if (helper.getPossibleValueList().get(e).getName().equals(helperTrue(helper))) {
						trueAt = e; // the list is sorted by name, not in the order the states were added
					}
				}
				values.add(trueAt);
				continue;
			}
			if ("MODE".equals(kind0)) {
				// the helper has one state per row of the table: the parent's states, then "none"
				ResidentNode helper = addModeHelper(mebn, schema, residents, name, j, fam.getString("entity_type"), f);
				addInput(mebn, mfrag, node, helper, own, name + "_in" + j);
				vars.add(own);
				parents.add(helper);
				kinds.add("VALUE");
				values.add(-1);
				continue;
			}
			ResidentNode parent = residents.get(f.getString("attr"));
			if (parent == null) {
				throw new IllegalArgumentException(name + " has the parent " + f.getString("attr") + ", which is not exported");
			}
			if (!attrsRead.add(f.getString("attr")) && copyForSameParent) {
				// a second feature on the same attribute can reach the same parent instance as the first (two paths that end at one entity).
				// The SSBN has one node for that instance, and two inputs of one resident node on it are not compiled as two features
				// (#2086): the feature reads a deterministic copy of its own instead, which is a node per entity, so the two stay apart
				ResidentNode copy = addValueCopy(mebn, schema, name, j, fam.getString("entity_type"), f, parent);
				addInput(mebn, mfrag, node, copy, own, name + "_in" + j);
				vars.add(own);
				parents.add(copy);
				String kind = f.getJSONArray("agg").getString(0);
				kinds.add(kind);
				values.add("ANY".equals(kind) ? f.getJSONArray("agg").getInt(1) : -1);
				continue;
			}
			OrdinaryVariable current = walkPath(mebn, schema, mfrag, name, own, fam.getString("entity_type"), path, byPath);
			addInput(mebn, mfrag, node, parent, current, name + "_in" + j);
			vars.add(current);
			parents.add(parent);
			String kind = f.getJSONArray("agg").getString(0);
			kinds.add(kind);
			values.add("ANY".equals(kind) ? f.getJSONArray("agg").getInt(1) : -1);
		}
		JSONObject map = fam.getJSONObject("map");
		JSONArray table = map.getJSONArray("table");
		int cells = 1;
		for (int j = 0; j < parents.size(); j++) {
			cells *= "ANY".equals(kinds.get(j)) ? 2 : parents.get(j).getPossibleValueList().size();
		}
		boolean gated = !map.isNull("gate");
		if (table.length() != cells + (gated ? 1 : 0)) {
			throw new IllegalArgumentException(name + ": the table has " + table.length() + " rows, expected "
					+ (cells + (gated ? 1 : 0)));
		}
		String body = familyScript(stateNames, table, vars, parents, kinds, values, 0, 0);
		boolean useNative = gated && nativeGates && !"ANY".equals(kinds.get(0));
		if (gated) {
			gateAs.put(name, useNative ? GATE_AS_CONTEXT_NODE : GATE_AS_INPUT_NODE);
			gateSub.put(name, map.getJSONObject("gate").getString("sub"));
		}
		if (useNative) {
			JSONObject gate = map.getJSONObject("gate");
			ResidentNode sub = subs.get(gate.getString("sub"));
			if (sub == null) {
				sub = addSubclass(mebn, gate.getString("sub"), fam.getString("entity_type"), shares);
				subs.put(gate.getString("sub"), sub);
			}
			addGateContext(mebn, mfrag, name, sub, own, gate.getBoolean("positive"));
			body = defaultLastScript(stateNames, table, parents, kinds, values, vars, rowScript(stateNames, table.getJSONArray(cells)));
		} else if (gated) {
			JSONObject gate = map.getJSONObject("gate");
			ResidentNode sub = subs.get(gate.getString("sub"));
			if (sub == null) {
				sub = addSubclass(mebn, gate.getString("sub"), fam.getString("entity_type"), shares);
				subs.put(gate.getString("sub"), sub);
			}
			addInput(mebn, mfrag, node, sub, own, name + "_gate");
			String state = gate.getBoolean("positive") ? "true" : "false";
			body = "if any " + own.getName() + " have ( " + sub.getName() + " = " + state + " ) " + then(body) + "\nelse "
					+ rowScript(stateNames, table.getJSONArray(cells));
		}
		node.setTableFunction(body);
		return node;
	}


	private static boolean toMany(JSONArray path) throws JSONException {
		for (int k = 0; k < path.length(); k++) {
			if (!path.getJSONObject(k).getBoolean("fwd")) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Walks a path from {@code own}: an ordinary variable per step (shared by paths with the same prefix, through {@code byPath}), the context
	 * node that ties it, and for a path that returns to the entity's own type the not-equal context node. Returns the variable at the end.
	 */
	private OrdinaryVariable walkPath(MultiEntityBayesianNetwork mebn, JSONObject schema, MFrag mfrag, String name,
			OrdinaryVariable own, String ownType, JSONArray path, Map<String, OrdinaryVariable> byPath) throws JSONException {
		String key = "";
		OrdinaryVariable current = own;
		String currentType = ownType;
		for (int k = 0; k < path.length(); k++) {
			String fk = path.getJSONObject(k).getString("fk");
			boolean fwd = path.getJSONObject(k).getBoolean("fwd");
			key = key + (fwd ? "/" : "\\") + fk;
			OrdinaryVariable next = byPath.get(key);
			String nextType = stepEnd(schema, fk, fwd, currentType);
			if (next == null) {
				next = new OrdinaryVariable(uniqueOvName(mfrag, "o" + nextType), entity(mebn, nextType).getType(), mfrag);
				mfrag.addOrdinaryVariable(next);
				if (fwd) {
					addEqualToContext(mebn, mfrag, name, byPath.size(), next, residentOf(mebn, fk), current);
				} else {
					addEqualToContext(mebn, mfrag, name, byPath.size(), current, residentOf(mebn, fk), next);
				}
				byPath.put(key, next);
			}
			current = next;
			currentType = nextType;
		}
		if (current != own && currentType.equals(ownType) && !byPath.containsKey("neq" + key)) {
			// the learner does not count an entity as its own parent when a path returns to it
			addNotEqualContext(mebn, mfrag, name, byPath.size() + byPath.size() * 100, current, own);
			byPath.put("neq" + key, current);
		}
		return current;
	}

	/** The shape of a path whose ANY can be written as a hub count (R28): the hub type, the child type and the keys. */
	static final class HubShape {
		String hubType;
		String childType;
		String fkA; // null for the down shape
		String fkB;
		boolean own; // the entity is one of the children of its hub (up-down with child type = own type)
		boolean up() {
			return fkA != null;
		}
		String describe() {
			return up() ? "up-down " + fkA + " then ~" + fkB + (own ? " (own term)" : "") : "down ~" + fkB;
		}
	}

	/**
	 * The hub shape of a path, or null. Up-down: a forward step then a backward one that comes back down to the same hub type; the entity's hub
	 * is the target of the first. Down: one backward step to a child type other than the entity's own (a path that returns to its own type
	 * excludes the entity itself, which only the up-down form has an own term for).
	 */
	private static HubShape hubShape(JSONObject schema, String ownType, JSONArray path) throws JSONException {
		HubShape h = new HubShape();
		if (path.length() == 1 && !path.getJSONObject(0).getBoolean("fwd")) {
			String child = stepEnd(schema, path.getJSONObject(0).getString("fk"), false, ownType);
			if (child.equals(ownType)) {
				return null;
			}
			h.hubType = ownType;
			h.childType = child;
			h.fkB = path.getJSONObject(0).getString("fk");
			return h;
		}
		if (path.length() == 2 && path.getJSONObject(0).getBoolean("fwd") && !path.getJSONObject(1).getBoolean("fwd")) {
			String hub = stepEnd(schema, path.getJSONObject(0).getString("fk"), true, ownType);
			String child = stepEnd(schema, path.getJSONObject(1).getString("fk"), false, hub);
			h.hubType = hub;
			h.childType = child;
			h.fkA = path.getJSONObject(0).getString("fk");
			h.fkB = path.getJSONObject(1).getString("fk");
			h.own = child.equals(ownType);
			return h;
		}
		return null;
	}

	/** A node shared by key: made once by {@code make}, read by every feature that needs it. */
	private interface Maker {
		ResidentNode make() throws JSONException;
	}

	private ResidentNode shared(String key, Maker make) throws JSONException {
		ResidentNode n = sharedNodes.get(key);
		if (n == null) {
			n = make.make();
			sharedNodes.put(key, n);
		}
		return n;
	}

	private static String stateName(ResidentNode parent, int k) {
		// not by the position in the node's possible-value list: that one is sorted by name (A_s10 comes before A_s2), not in creation order
		return stateNames(parent).get(k);
	}

	/** The name of the "true" state of a two-state helper node (a categorical state, not a Boolean: it has no absurd state). */
	static String helperTrue(ResidentNode node) {
		return node.getTypeOfStates() == IResidentNode.BOOLEAN_RV_STATES ? "true" : node.getName() + "_true";
	}

	static String helperFalse(ResidentNode node) {
		return node.getTypeOfStates() == IResidentNode.BOOLEAN_RV_STATES ? "false" : node.getName() + "_false";
	}

	/** A table over the states of a helper: the given masses first, zero for any state after them (the legacy Boolean helper has "absurd"). */
	private static String helperTable(List<String> states, double... masses) {
		double[] p = new double[states.size()];
		System.arraycopy(masses, 0, p, 0, masses.length);
		return LpdScript.table(states, p);
	}

	/**
	 * Makes the node a categorical node with the two states true and false, named after the node (state names are global in a MEBN). With
	 * {@code legacyBoolean} (the chain form, --any-as chain, which UnBBayes can limit only on Boolean nodes) it stays the Boolean node with its
	 * absurd state.
	 */
	private List<String> addTwoStates(MultiEntityBayesianNetwork mebn, ResidentNode node, boolean legacyBoolean) {
		if (legacyBoolean || !twoStateHelpers) {
			node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
			return helperStateNames(node.getName(), true);
		}
		node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		List<String> states = new ArrayList<String>();
		for (String state : helperStateNames(node.getName(), false)) {
			if (mebn.getNamesUsed().contains(state)) {
				throw new IllegalArgumentException("Duplicate name in the schema: " + state);
			}
			CategoricalStateEntity value = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state);
			mebn.getNamesUsed().add(state);
			node.addPossibleValueLink(value);
			value.addNodeToListIsPossibleValueOf(node);
			states.add(state);
		}
		return states;
	}

	/**
	 * The feature node of an ANY over the children of a hub (R28, #2175): Boolean on the entity, true when the hub has a child in the state
	 * (the entity itself not counted when it is one of them). It reads the hub count, shared by every feature with the same (hub type,
	 * relation, attribute, state), and the own-in node. Its default distribution, the last row, is false: an entity with no hub, or a hub
	 * with no children, has no ANY.
	 */
	private ResidentNode addHubFeature(MultiEntityBayesianNetwork mebn, JSONObject schema, Map<String, ResidentNode> residents,
			String family, int j, String ownType, JSONObject feature, HubShape shape) throws JSONException {
		String name = family + "_any" + j;
		ResidentNode parent = residents.get(feature.getString("attr"));
		if (parent == null) {
			throw new IllegalArgumentException(family + " has the parent " + feature.getString("attr") + ", which is not exported");
		}
		final int k = feature.getJSONArray("agg").getInt(1);
		final String attr = feature.getString("attr");
		final String state = stateName(parent, k);
		final ResidentNode attribute = parent;
		final HubShape sh = shape;
		final ResidentNode indicator = shared("is|" + attr + "|" + k, new Maker() {
			public ResidentNode make() throws JSONException {
				return addIndicator(mebn, attr + "_is" + k, attribute, state, sh.childType, false);
			}
		});
		final String hubKey = "hub|" + shape.hubType + "|" + shape.fkB + "|" + attr + "|" + k;
		final ResidentNode hubCount = shared(hubKey, new Maker() {
			public ResidentNode make() throws JSONException {
				return addHubCount(mebn, attr + "_hub" + k + "_by_" + sh.fkB, indicator, sh);
			}
		});
		ResidentNode own = null;
		String ownKey = null;
		if (shape.own) {
			ownKey = "own|" + ownType + "|" + shape.fkA + "|" + shape.fkB + "|" + attr + "|" + k;
			own = shared(ownKey, new Maker() {
				public ResidentNode make() throws JSONException {
					return addOwnIn(mebn, attr + "_own" + k + "_" + sh.fkA + "_" + sh.fkB, attribute, state, sh);
				}
			});
		}
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode node = addResident(mebn, mfrag, name, entity(mebn, ownType));
		final List<String> bool = addTwoStates(mebn, node, false);
		OrdinaryVariable x = node.getOrdinaryVariableList().get(0);
		OrdinaryVariable h = x;
		if (shape.up()) {
			h = new OrdinaryVariable(uniqueOvName(mfrag, "o" + shape.hubType), entity(mebn, shape.hubType).getType(), mfrag);
			mfrag.addOrdinaryVariable(h);
			addEqualToContext(mebn, mfrag, name, 0, h, residentOf(mebn, shape.fkA), x);
		}
		addInput(mebn, mfrag, node, hubCount, h, name + "_hub");
		if (own != null) {
			addInput(mebn, mfrag, node, own, x, name + "_own");
		}
		String yes = helperTable(bool, 1, 0);
		String no = helperTable(bool, 0, 1);
		String hubOne = hubCount.getName() + "_one", hubMany = hubCount.getName() + "_many";
		String script;
		if (own != null) {
			script = "if any " + h.getName() + " have ( " + hubCount.getName() + " = " + hubMany + " ) " + yes + "\nelse if any "
					+ h.getName() + " have ( " + hubCount.getName() + " = " + hubOne + " ) " + then("if any " + x.getName() + " have ( "
							+ own.getName() + " = " + helperTrue(own) + " ) " + no + "\nelse " + yes) + "\nelse " + no;
		} else {
			script = "if any " + h.getName() + " have ( " + hubCount.getName() + " = " + hubMany + " ) " + yes + "\nelse if any "
					+ h.getName() + " have ( " + hubCount.getName() + " = " + hubOne + " ) " + yes + "\nelse " + no;
		}
		node.setTableFunction(script);
		String note = name + ": added by the exporter, deterministic, not learned: true when the " + sh.describe() + " group has a related "
				+ parent.getName() + " in state " + state + (own != null ? " other than the entity itself" : "")
				+ ", read from the shared hub count " + hubCount.getName() + " (R28, #2175); false with no hub or no child (its default distribution)";
		addedByExporter.add(note);
		node.setDescription(note);
		JSONObject r = new JSONObject().put("family", family).put("feature", j).put("node", name).put("shape", sh.describe())
				.put("indicator", indicator.getName()).put("hub_count", hubCount.getName());
		if (own != null) {
			r.put("own_in", own.getName());
		}
		hubReport.put(r);
		return node;
	}

	/**
	 * The hub count: on the hub type, three states (zero, one, many) of the number of children in the state, capped at two; it has one
	 * parent per child, the indicator, through an ordinary variable of the child type tied to the hub by the relation. "Many" is 1 when
	 * CARDINALITY is at least two, so the cap is exact for "any" and for "any other" (the entity itself is at most one). With no child the
	 * context fails and the default distribution, the else row, is zero.
	 */
	private ResidentNode addHubCount(MultiEntityBayesianNetwork mebn, String name, ResidentNode indicator, HubShape shape)
			throws JSONException {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode node = addResident(mebn, mfrag, name, entity(mebn, shape.hubType));
		node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		List<String> states = new ArrayList<String>();
		for (String suffix : HUB_COUNT_SUFFIXES) {
			String state = name + "_" + suffix;
			if (mebn.getNamesUsed().contains(state)) {
				throw new IllegalArgumentException("Duplicate name in the schema: " + state);
			}
			CategoricalStateEntity value = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state);
			mebn.getNamesUsed().add(state);
			node.addPossibleValueLink(value);
			value.addNodeToListIsPossibleValueOf(node);
			states.add(state);
		}
		OrdinaryVariable h = node.getOrdinaryVariableList().get(0);
		OrdinaryVariable y = new OrdinaryVariable(uniqueOvName(mfrag, "o" + shape.childType), entity(mebn, shape.childType).getType(), mfrag);
		mfrag.addOrdinaryVariable(y);
		addEqualToContext(mebn, mfrag, name, 0, h, residentOf(mebn, shape.fkB), y);
		addInput(mebn, mfrag, node, indicator, y, name + "_in");
		String many = "MIN(MAX(CARDINALITY(" + y.getName() + ") - 1; 0); 1)";
		node.setTableFunction("if any " + y.getName() + " have ( " + indicator.getName() + " = " + helperTrue(indicator) + " ) [\n   " + states.get(0) + " = 0,\n   "
				+ states.get(1) + " = (1 - " + many + "),\n   " + states.get(2) + " = " + many + "\n]\nelse " + LpdScript.table(states, new double[] { 1, 0, 0 }));
		String note = name + ": added by the exporter, deterministic, not learned: the number of children " + shape.fkB + " of the hub in the state of "
				+ indicator.getName() + ", zero, one or many (two or more), shared by every feature that asks (R28, #2175)";
		addedByExporter.add(note);
		node.setDescription(note);
		return node;
	}

	/**
	 * The own-in node, for a feature whose entity is one of the children of its own hub: Boolean on the entity, true when its own attribute
	 * is in the state, and only when the entity is in the group (the relation of the hub and the relation of the children give the same
	 * hub); otherwise the context fails and the default distribution is false.
	 */
	private ResidentNode addOwnIn(MultiEntityBayesianNetwork mebn, String name, ResidentNode attribute, String state, HubShape shape)
			throws JSONException {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode node = addResident(mebn, mfrag, name, entity(mebn, shape.childType));
		final List<String> bool = addTwoStates(mebn, node, false);
		OrdinaryVariable x = node.getOrdinaryVariableList().get(0);
		OrdinaryVariable h = new OrdinaryVariable(uniqueOvName(mfrag, "o" + shape.hubType), entity(mebn, shape.hubType).getType(), mfrag);
		mfrag.addOrdinaryVariable(h);
		addEqualToContext(mebn, mfrag, name, 0, h, residentOf(mebn, shape.fkA), x);
		addEqualToContext(mebn, mfrag, name, 1, h, residentOf(mebn, shape.fkB), x);
		addInput(mebn, mfrag, node, attribute, x, name + "_in");
		node.setTableFunction("if any " + x.getName() + " have ( " + attribute.getName() + " = " + state + " ) "
				+ helperTable(bool, 1, 0) + "\nelse " + helperTable(bool, 0, 1));
		String note = name + ": added by the exporter, deterministic, not learned: true when the entity is in the " + shape.fkA + "/" + shape.fkB
				+ " group of its hub and " + attribute.getName() + " is " + state + " (the learner does not count an entity as its own child), "
				+ "false otherwise (R28, #2175)";
		addedByExporter.add(note);
		node.setDescription(note);
		return node;
	}

	/**
	 * The helper of an ANY feature over a to-many slot: a boolean resident node on the entity type, in its own MFrag with the path's context
	 * nodes, "true" when any related instance of the parent is in state v and "false" otherwise (also when there is none).
	 */
	private ResidentNode addAnyHelper(MultiEntityBayesianNetwork mebn, JSONObject schema, Map<String, ResidentNode> residents,
			String family, int j, String ownType, JSONObject feature) throws JSONException {
		String name = family + "_any" + j;
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode helper = addResident(mebn, mfrag, name, entity(mebn, ownType));
		final List<String> boolStates = addTwoStates(mebn, helper, anyChain);
		OrdinaryVariable own = helper.getOrdinaryVariableList().get(0);
		Map<String, OrdinaryVariable> byPath = new HashMap<String, OrdinaryVariable>();
		byPath.put("", own);
		OrdinaryVariable end = walkPath(mebn, schema, mfrag, name, own, ownType, feature.getJSONArray("path"), byPath);
		ResidentNode parent = residents.get(feature.getString("attr"));
		if (parent == null) {
			throw new IllegalArgumentException(family + " has the parent " + feature.getString("attr") + ", which is not exported");
		}
		String state = stateNames(parent).get(feature.getJSONArray("agg").getInt(1));
		if (anyChain) {
			// the parent of the helper is a Boolean indicator of each related instance ("the parent is in the state"), so that the helper is
			// a Boolean OR of Boolean parents, which UnBBayes can build as a chain of two-parent nodes (cost linear in c, not r^c)
			ResidentNode indicator = addIndicator(mebn, name + "_ind", parent, state, ownerType(feature, schema, ownType), true);
			addInput(mebn, mfrag, helper, indicator, end, name + "_in");
			helper.setToLimitQuantityOfParentsInstances(true);
			helper.setTableFunction("if any " + end.getName() + " have ( " + indicator.getName() + " = " + helperTrue(indicator) + " ) "
					+ helperTable(boolStates, 1, 0) + "\nelse "
					+ helperTable(boolStates, 0, 1));
			String note = name + ": added by the exporter, deterministic, not learned: true when any related " + parent.getName() + " is " + state
					+ ", false otherwise; a chain of two-parent nodes, so c related instances cost c nodes, not " + parent.getPossibleValueList().size() + "^c cells (#1759)";
			addedByExporter.add(note);
			helper.setDescription(note);
			return helper;
		}
		addInput(mebn, mfrag, helper, parent, end, name + "_in");
		helper.setTableFunction("if any " + end.getName() + " have ( " + parent.getName() + " = " + state + " ) "
				+ helperTable(boolStates, 1, 0) + "\nelse "
				+ helperTable(boolStates, 0, 1));
		String note = name + ": added by the exporter, deterministic, not learned: true when any related " + parent.getName() + " is " + state
				+ ", false otherwise (also with no related instance; its default distribution is false), so that an entity with none keeps the other parents of "
				+ family + " (#1756)";
		addedByExporter.add(note);
		helper.setDescription(note);
		return helper;
	}

	/**
	 * The helper of a MODE feature (#3684): on the entity type, in its own MFrag with the path's context nodes, the state that most of the related
	 * instances have, as the learner's column has it. A tie gives the first state in the learner's order. With no related instance the state is "none",
	 * which is the last arm, so also the default distribution.
	 */
	private ResidentNode addModeHelper(MultiEntityBayesianNetwork mebn, JSONObject schema, Map<String, ResidentNode> residents,
			String family, int j, String ownType, JSONObject feature) throws JSONException {
		String name = family + "_mode" + j;
		ResidentNode parent = residents.get(feature.getString("attr"));
		if (parent == null) {
			throw new IllegalArgumentException(family + " has the parent " + feature.getString("attr") + ", which is not exported");
		}
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode helper = addResident(mebn, mfrag, name, entity(mebn, ownType));
		helper.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		List<String> parentStates = stateNames(parent);
		int r = parentStates.size();
		List<String> states = new ArrayList<String>();
		for (int s = 0; s <= r; s++) {
			String state = s == r ? name + "_none" : namedStates.containsKey(parent.getName()) ? parentStates.get(s) : name + "_s" + s;
			if ((s == r || !namedStates.containsKey(parent.getName())) && mebn.getNamesUsed().contains(state)) {
				throw new IllegalArgumentException("Duplicate name in the schema: " + state);
			}
			states.add(state);
		}
		addStates(mebn, helper, name, r + 1, states);
		OrdinaryVariable own = helper.getOrdinaryVariableList().get(0);
		Map<String, OrdinaryVariable> byPath = new HashMap<String, OrdinaryVariable>();
		byPath.put("", own);
		OrdinaryVariable end = walkPath(mebn, schema, mfrag, name, own, ownType, feature.getJSONArray("path"), byPath);
		addInput(mebn, mfrag, helper, parent, end, name + "_in");
		helper.setTableFunction(LpdScript.mostCommon(parent.getName(), end.getName(), parentStates, states));
		String note = name + ": added by the exporter, deterministic, not learned: the most common " + parent.getName()
				+ " of the related instances, the first in the column's order when several are equally common, and " + states.get(r)
				+ " when there is no related instance (#3684)";
		addedByExporter.add(note);
		helper.setDescription(note);
		return helper;
	}

	/**
	 * A deterministic copy of the parent's state for the child's entity: a categorical resident node with the parent's states, in its own MFrag
	 * with the path's context nodes (#2086). Used for a feature whose parent attribute an earlier feature of the family reads too.
	 */
	private ResidentNode addValueCopy(MultiEntityBayesianNetwork mebn, JSONObject schema, String family, int j, String ownType,
			JSONObject feature, ResidentNode parent) throws JSONException {
		String name = family + "_v" + j;
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode copy = addResident(mebn, mfrag, name, entity(mebn, ownType));
		copy.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		int n = parent.getPossibleValueList().size();
		List<String> own = addStates(mebn, copy, name, n, namedStates.get(parent.getName()));
		OrdinaryVariable ov = copy.getOrdinaryVariableList().get(0);
		Map<String, OrdinaryVariable> byPath = new HashMap<String, OrdinaryVariable>();
		byPath.put("", ov);
		OrdinaryVariable end = walkPath(mebn, schema, mfrag, name, ov, ownType, feature.getJSONArray("path"), byPath);
		addInput(mebn, mfrag, copy, parent, end, name + "_in");
		// The last block is also the default distribution: it is what UnBBayes uses when the path context fails. It is not reached from the
		// learner's exports today: the learner has no null key, and a relation with no finding is read by UnBBayes as unknown, not as absent (#2118). A finding
		// that a relation is ABSENT does not exist in the export yet. The learner reads state 0 of an empty slot (VALUE), so state 0 is the last block, and the tests go from state n-1 down to 1 (#2090).
		StringBuilder sb = new StringBuilder();
		List<String> parentStates = stateNames(parent);
		for (int s = n - 1; s >= 1; s--) {
			double[] row = new double[n];
			row[s] = 1;
			sb.append(s == n - 1 ? "if" : "else if").append(" any ").append(end.getName()).append(" have ( ").append(parent.getName())
					.append(" = ").append(parentStates.get(s)).append(" ) ").append(LpdScript.table(own, row)).append("\n");
		}
		double[] first = new double[n];
		first[0] = 1;
		sb.append(n > 1 ? "else " : "").append(LpdScript.table(own, first)).append("\n");
		copy.setTableFunction(sb.toString());
		String note = name + ": added by the exporter, deterministic, not learned: a copy of " + parent.getName() + " reached by the same path as the feature, so that two features on one attribute stay apart in the SSBN (#2086)";
		addedByExporter.add(note);
		copy.setDescription(note);
		return copy;
	}

	private static String ownerType(JSONObject feature, JSONObject schema, String ownType) throws JSONException {
		String type = ownType;
		JSONArray path = feature.getJSONArray("path");
		for (int k = 0; k < path.length(); k++) {
			type = stepEnd(schema, path.getJSONObject(k).getString("fk"), path.getJSONObject(k).getBoolean("fwd"), type);
		}
		return type;
	}

	/** A Boolean resident node on the type of the parent: true when the parent is in the state, false otherwise. Deterministic. */
	private ResidentNode addIndicator(MultiEntityBayesianNetwork mebn, String name, ResidentNode parent, String state, String type, boolean legacy) {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode ind = addResident(mebn, mfrag, name, entity(mebn, type));
		final List<String> boolStates = addTwoStates(mebn, ind, legacy);
		OrdinaryVariable ov = ind.getOrdinaryVariableList().get(0);
		addInput(mebn, mfrag, ind, parent, ov, name + "_in");
		ind.setTableFunction("if any " + ov.getName() + " have ( " + parent.getName() + " = " + state + " ) " + helperTable(boolStates, 1, 0)
				+ "\nelse " + helperTable(boolStates, 0, 1));
		ind.setDescription(name + ": added by the exporter, deterministic, not learned: true when " + parent.getName() + " is " + state);
		return ind;
	}

	/**
	 * A subclass given as data: a boolean resident node without parents on the entity type (MEBN's own subtypes are
	 * not used; the learner's gate is a data column). Its table is the share of entities in the subclass.
	 */
	private ResidentNode addSubclass(MultiEntityBayesianNetwork mebn, String name, String type, JSONObject shares) {
		MFrag mfrag = addMFrag(mebn, name + "_MFrag");
		ResidentNode node = addResident(mebn, mfrag, name, entity(mebn, type));
		double share = 0.5;
		String note;
		if (shares != null && shares.has(name)) {
			share = shares.getDouble(name);
			if (!(share > 0.0 && share < 1.0)) {
				throw new IllegalArgumentException("subclass_shares of " + name + " must be a number between 0 and 1: " + share);
			}
			note = name + ": P(true) = " + share + ", the share of the class among the training entities; added by the exporter, not learned";
		} else {
			note = name + ": P(true) = 0.5, assumed (the theory has no subclass_shares); added by the exporter, not learned";
		}
		addedByExporter.add(note);
		node.setDescription(note);
		node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
		node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
		node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
		node.setTableFunction(LpdScript.table(java.util.Arrays.asList("true", "false", "absurd"),
				new double[] { share, 1.0 - share, 0.0 }));
		return node;
	}

	/**
	 * The script with the default distribution as the last block of the outermost chain: the first feature (a VALUE
	 * one) gets an explicit "if" for every state and the gate-false row as the final else.
	 */
	private String defaultLastScript(List<String> childStates, JSONArray table, List<ResidentNode> parents,
			List<String> kinds, List<Integer> values, List<OrdinaryVariable> vars, String dflt) throws JSONException {
		ResidentNode parent = parents.get(0);
		List<String> states = stateNames(parent);
		int stride = 1;
		for (int d = 1; d < parents.size(); d++) {
			stride *= "ANY".equals(kinds.get(d)) ? 2 : parents.get(d).getPossibleValueList().size();
		}
		StringBuilder sb = new StringBuilder();
		for (int st = 0; st < states.size(); st++) {
			String inner = familyScript(childStates, table, vars, parents, kinds, values, 1, st * stride);
			sb.append(st == 0 ? "if" : "else if").append(" any ").append(vars.get(0).getName()).append(" have ( ")
					.append(parent.getName()).append(" = ").append(states.get(st)).append(" ) ").append(then(inner)).append("\n");
		}
		return sb.append("else ").append(dflt).toString();
	}

	/** The context node <code>Sub(own)</code>, or <code>not(Sub(own))</code> for a negative gate. */
	private void addGateContext(MultiEntityBayesianNetwork mebn, MFrag mfrag, String owner, ResidentNode sub,
			OrdinaryVariable own, boolean positive) {
		String name = owner + "_gate";
		if (mebn.getNamesUsed().contains(name)) {
			throw new IllegalArgumentException("Duplicate name in the schema: " + name);
		}
		ContextNode ctx = new ContextNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		ResidentNodePointer pointer = new ResidentNodePointer(sub, ctx);
		try {
			pointer.addOrdinaryVariable(own, 0);
		} catch (Exception e) {
			throw new IllegalStateException("Cannot bind " + own.getName() + " in " + name, e);
		}
		NodeFormulaTree operand = new NodeFormulaTree(sub.getName(), EnumType.OPERAND, EnumSubType.NODE, pointer);
		if (positive) {
			ctx.setFormulaTree(operand);
		} else {
			BuiltInRV not = new BuiltInRVNot();
			NodeFormulaTree root = new NodeFormulaTree(not.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, not);
			root.setMnemonic(not.getMnemonic());
			root.addChild(operand);
			ctx.setFormulaTree(root);
		}
		mfrag.addContextNode(ctx);
	}

	/** The "then" part of an if: the grammar wants a statement, "[ ... ]", so a nested if goes inside brackets. */
	private static String then(String script) {
		return script.startsWith("if") ? "[ " + script + " ]" : script;
	}

	private static String rowScript(List<String> states, JSONArray row) throws JSONException {
		double[] p = new double[row.length()];
		for (int k = 0; k < p.length; k++) {
			p[k] = row.getDouble(k);
		}
		return LpdScript.table(states, p);
	}

	/** Gives {@code node} its states: {@code named}, which can be shared with other nodes, or the learner's {@code <name>_s<k>}. */
	private List<String> addStates(MultiEntityBayesianNetwork mebn, ResidentNode node, String name, int states, List<String> named) {
		List<String> stateNames = new ArrayList<String>();
		for (int k = 0; k < states; k++) {
			// not name_<number>: PR-OWL names the argument relationships of a node that way (Age_1), and the
			// individuals of one ontology must have distinct names
			String state = named == null ? name + "_s" + k : named.get(k);
			if (named == null && mebn.getNamesUsed().contains(state)) {
				throw new IllegalArgumentException("Duplicate name in the schema: " + state);
			}
			CategoricalStateEntity value = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state);
			mebn.getNamesUsed().add(state);
			node.addPossibleValueLink(value);
			value.addNodeToListIsPossibleValueOf(node);
			stateNames.add(state);
		}
		if (named != null) {
			StateNames.remember(mebn, name, named);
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

	/** The context node <code>not(equalTo(a, b))</code>: two ordinary variables of the same type are two entities. */
	private void addNotEqualContext(MultiEntityBayesianNetwork mebn, MFrag mfrag, String owner, int index,
			OrdinaryVariable a, OrdinaryVariable b) {
		String name = owner + "_ctx" + index;
		if (mebn.getNamesUsed().contains(name)) {
			throw new IllegalArgumentException("Duplicate name in the schema: " + name);
		}
		BuiltInRV not = new BuiltInRVNot();
		BuiltInRV equalTo = new BuiltInRVEqualTo();
		ContextNode ctx = new ContextNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		NodeFormulaTree root = new NodeFormulaTree(not.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, not);
		root.setMnemonic(not.getMnemonic());
		NodeFormulaTree eq = new NodeFormulaTree(equalTo.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, equalTo);
		eq.setMnemonic(equalTo.getMnemonic());
		eq.addChild(new NodeFormulaTree(a.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, a));
		eq.addChild(new NodeFormulaTree(b.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, b));
		root.addChild(eq);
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

	/**
	 * The script of the rows of a table. For feature {@code depth}: a <code>VALUE</code> one gets one "if any o have
	 * (P = state)" per state of the parent, the last as the else; an <code>ANY(v)</code> one gets one branch,
	 * "if any o have (P = v)" for true, and the else for false. Inside each, the script of the next feature.
	 */
	private String familyScript(List<String> childStates, JSONArray table, List<OrdinaryVariable> vars,
			List<ResidentNode> parents, List<String> kinds, List<Integer> values, int depth, int rowOffset)
			throws JSONException {
		if (depth == parents.size()) {
			return rowScript(childStates, table.getJSONArray(rowOffset));
		}
		ResidentNode parent = parents.get(depth);
		boolean any = "ANY".equals(kinds.get(depth));
		List<String> states = stateNames(parent);
		int stride = 1;
		for (int d = depth + 1; d < parents.size(); d++) {
			stride *= "ANY".equals(kinds.get(d)) ? 2 : parents.get(d).getPossibleValueList().size();
		}
		String o = vars.get(depth).getName();
		if (any) {
			String yes = familyScript(childStates, table, vars, parents, kinds, values, depth + 1, rowOffset + stride);
			String no = familyScript(childStates, table, vars, parents, kinds, values, depth + 1, rowOffset);
			return "if any " + o + " have ( " + parent.getName() + " = " + states.get(values.get(depth)) + " ) " + then(yes)
					+ "\nelse " + no;
		}
		StringBuilder sb = new StringBuilder();
		for (int s = 0; s < states.size(); s++) {
			String inner = familyScript(childStates, table, vars, parents, kinds, values, depth + 1, rowOffset + s * stride);
			if (s + 1 < states.size()) {
				sb.append(s == 0 ? "if" : "else if").append(" any ").append(o).append(" have ( ")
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
	 *
	 * <p>The {@code .repository} file that Protege writes beside them is removed: it holds the absolute path of this computer's copy of the PR-OWL
	 * file, so the user's home folder, and nothing needs it to open the MTheory (#2712).
	 */
	public void save(MultiEntityBayesianNetwork mebn, File ubf) throws IOException {
		File file = ubf.getCanonicalFile();
		UbfIO.getInstance().saveMebn(file, mebn);
		String name = file.getName();
		int dot = name.lastIndexOf('.');
		java.nio.file.Files.deleteIfExists(new File(file.getParentFile(), (dot > 0 ? name.substring(0, dot) : name) + ".repository").toPath());
	}
}
