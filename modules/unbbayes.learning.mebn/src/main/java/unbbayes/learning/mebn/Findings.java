package unbbayes.learning.mebn;

import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** Puts the entities, relations, subclass flags and attribute states of a findings file into an MTheory (#1756). */
public final class Findings {

	private Findings() {
	}

	/**
	 * Loads the data as findings: every entity and relation, every subclass, and the states of the attributes in {@code observed}
	 * (the findings file is the one {@code mebn_learning.roundtrip} writes). For a column that is a number in the model, the file can have the numbers
	 * themselves, in {@code numbers}: column -> one for each entity (#3398). They go before its states. A state that is {@code null} isn't known: it gets no finding (#3015).
	 */
	public static void load(MultiEntityBayesianNetwork mebn, JSONObject fx, List<String> observed) throws Exception {
		fx = written(fx);
		JSONObject entities = fx.getJSONObject("entities");
		for (String type : entities.keySet()) {
			JSONArray names = entities.getJSONArray(type);
			for (int i = 0; i < names.length(); i++) {
				ObjectEntityInstance e = mebn.getObjectEntityContainer().getObjectEntityByName(type).addInstance(names.getString(i));
				mebn.getObjectEntityContainer().addEntityInstance(e);
			}
		}
		JSONObject relations = fx.getJSONObject("relations");
		for (String fk : relations.keySet()) {
			ResidentNode node = mebn.getDomainResidentNode(fk);
			JSONArray pairs = relations.getJSONArray(fk);
			for (int i = 0; i < pairs.length(); i++) {
				ObjectEntityInstance src = instance(mebn, pairs.getJSONArray(i).getString(0));
				ObjectEntityInstance dst = instance(mebn, pairs.getJSONArray(i).getString(1));
				node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { src }, dst, mebn));
			}
		}
		JSONObject subs = fx.getJSONObject("subclasses");
		for (String sub : subs.keySet()) {
			ResidentNode node = mebn.getDomainResidentNode(sub);
			if (node == null) {
				continue; // a subclass no exported family is gated by
			}
			String type = typeOf(mebn, node);
			JSONArray flags = subs.getJSONArray(sub);
			JSONArray names = entities.getJSONArray(type);
			for (int i = 0; i < flags.length(); i++) {
				Entity truth = flags.getBoolean(i) ? mebn.getBooleanStatesEntityContainer().getTrueStateEntity()
						: mebn.getBooleanStatesEntityContainer().getFalseStateEntity();
				node.addRandomVariableFinding(new RandomVariableFinding(node,
						new ObjectEntityInstance[] { instance(mebn, names.getString(i)) }, truth, mebn));
			}
		}
		JSONObject values = fx.getJSONObject("states").getJSONObject("values");
		JSONObject numbers = fx.has("numbers") ? fx.getJSONObject("numbers") : new JSONObject();
		for (String learned : observed) {
			String attr = Identifiers.of(learned);
			ResidentNode node = NumberNodes.learned(mebn, attr);
			if (node == null) {
				continue; // not exported
			}
			JSONArray names = entities.getJSONArray(typeOf(mebn, node));
			ResidentNode number = mebn.getDomainResidentNode(attr);
			if (number.getNumber() != null && numbers.has(attr)) {
				JSONArray known = numbers.getJSONArray(attr);
				for (int i = 0; i < known.length(); i++) {
					if (!known.isNull(i)) {
						number.addRandomVariableFinding(new RandomVariableFinding(number, new ObjectEntityInstance[] { instance(mebn, names.getString(i)) },
								NumberEntity.of(known.getDouble(i)), mebn));
					}
				}
				continue;
			}
			JSONArray states = values.getJSONArray(attr);
			for (int i = 0; i < states.length(); i++) {
				if (states.isNull(i)) {
					continue;
				}
				Entity state = state(node, states.getInt(i));
				if (state == null) {
					throw noState(node, states.getInt(i));
				}
				node.addRandomVariableFinding(new RandomVariableFinding(node,
						new ObjectEntityInstance[] { instance(mebn, names.getString(i)) }, state, mebn));
			}
		}
	}

	/**
	 * The findings file with its names as the MTheory writes them (#2700): the entity types, relations, subclasses and
	 * attributes may be given in the learner's names ({@code Table.Column}) or as identifiers ({@code Table__Column}).
	 */
	static JSONObject written(JSONObject fx) throws org.json.JSONException {
		JSONObject out = new JSONObject();
		for (String section : fx.keySet()) {
			out.put(section, fx.get(section));
		}
		for (String section : new String[] { "entities", "relations", "subclasses", "numbers" }) {
			if (fx.has(section)) {
				out.put(section, keysWritten(fx.getJSONObject(section)));
			}
		}
		if (fx.has("states") && fx.getJSONObject("states").has("values")) {
			JSONObject states = new JSONObject();
			for (String k : fx.getJSONObject("states").keySet()) {
				states.put(k, fx.getJSONObject("states").get(k));
			}
			states.put("values", keysWritten(fx.getJSONObject("states").getJSONObject("values")));
			out.put("states", states);
		}
		return out;
	}

	private static JSONObject keysWritten(JSONObject in) throws org.json.JSONException {
		JSONObject out = new JSONObject();
		for (String k : in.keySet()) {
			out.put(Identifiers.of(k), in.get(k));
		}
		return out;
	}

	/** Observes one node: {@code learned} (the learner's name or its identifier) of the entity named {@code entity} is in state index {@code state} (a query's own evidence, #1758). */
	public static void observe(MultiEntityBayesianNetwork mebn, String learned, String entity, int state) {
		String attr = Identifiers.of(learned); // the learner's name or the MTheory's (#2700)
		ResidentNode node = NumberNodes.learned(mebn, attr);
		if (node == null) {
			return; // not exported
		}
		Entity s = state(node, state);
		if (s == null) {
			throw noState(node, state);
		}
		try {
			node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { instance(mebn, entity) }, s, mebn));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** The learner's state k of a node, or null: by its name in the data (#3013) when the order is known, else {@code <node>_s<k>}. */
	private static Entity state(ResidentNode node, int k) {
		List<String> named = StateNames.of(node.getMFrag().getMultiEntityBayesianNetwork(), node.getName());
		if (named != null && (k < 0 || k >= named.size())) {
			return null;
		}
		String name = named == null ? NumberNodes.stateOwner(node) + "_s" + k : named.get(k);
		for (Entity s : node.getPossibleValueList()) {
			if (s.getName().equals(name)) {
				return s;
			}
		}
		return null;
	}

	private static IllegalArgumentException noState(ResidentNode node, int k) {
		boolean known = StateNames.of(node.getMFrag().getMultiEntityBayesianNetwork(), node.getName()) != null;
		List<String> names = new java.util.ArrayList<String>();
		for (Entity s : node.getPossibleValueList()) {
			names.add(s.getName());
		}
		boolean numbered = names.contains(node.getName() + "_s0");
		return new IllegalArgumentException(node.getName() + " has no state " + k + (known || numbered ? ""
				: " by number: its states are named after the data (" + String.join(", ", names) + "), so give the mapping that was written with the model (--mapping)"));
	}

	private static String typeOf(MultiEntityBayesianNetwork mebn, ResidentNode node) {
		String label = node.getOrdinaryVariableList().get(0).getValueType().getName();
		return label.substring(0, label.length() - "_label".length());
	}

	private static ObjectEntityInstance instance(MultiEntityBayesianNetwork mebn, String name) {
		for (ObjectEntityInstance e : mebn.getObjectEntityContainer().getListEntityInstances()) {
			if (e.getName().equals(name)) {
				return e;
			}
		}
		throw new IllegalArgumentException(name);
	}
}
