package unbbayes.learning.mebn;

import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** Puts the entities, relations, subclass flags and attribute states of a findings file into an MTheory (#1756). */
public final class Findings {

	private Findings() {
	}

	/**
	 * Loads the data as findings: every entity and relation, every subclass, and the states of the attributes in {@code observed}
	 * (the findings file is the one {@code mebn_learning.roundtrip} writes).
	 */
	public static void load(MultiEntityBayesianNetwork mebn, JSONObject fx, List<String> observed) throws Exception {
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
		for (String attr : observed) {
			ResidentNode node = mebn.getDomainResidentNode(attr);
			if (node == null) {
				continue; // not exported
			}
			JSONArray names = entities.getJSONArray(typeOf(mebn, node));
			JSONArray states = values.getJSONArray(attr);
			for (int i = 0; i < states.length(); i++) {
				Entity state = null;
				for (Entity s : node.getPossibleValueList()) {
					if (s.getName().equals(attr + "_s" + states.getInt(i))) {
						state = s;
					}
				}
				node.addRandomVariableFinding(new RandomVariableFinding(node,
						new ObjectEntityInstance[] { instance(mebn, names.getString(i)) }, state, mebn));
			}
		}
	}

	/** Observes one node: {@code attr} of the entity named {@code entity} is in state index {@code state} (a query's own evidence, #1758). */
	public static void observe(MultiEntityBayesianNetwork mebn, String attr, String entity, int state) {
		ResidentNode node = mebn.getDomainResidentNode(attr);
		if (node == null) {
			return; // not exported
		}
		for (Entity s : node.getPossibleValueList()) {
			if (s.getName().equals(attr + "_s" + state)) {
				try {
					node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { instance(mebn, entity) }, s, mebn));
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
				return;
			}
		}
		throw new IllegalArgumentException(attr + " has no state " + state);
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
