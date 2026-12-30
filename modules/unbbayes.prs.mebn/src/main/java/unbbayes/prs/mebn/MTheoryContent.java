package unbbayes.prs.mebn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * What a model holds that its files keep, at one moment (#3068). Two of these tell whether the user would lose something:
 * the one taken when the model was opened, created or saved, and the one taken when its window closes.
 * <p>
 * It has what the <code>.ubf</code> and <code>.owl</code> writers write, read from the model in memory, so it is quick and
 * the same for every format. How the nodes are drawn is in it too, although only a .ubf file keeps that. Findings, the knowledge base and generated networks aren't in it: those files don't have them.
 * The entities' instances are in it, because the files do.
 */
final class MTheoryContent {

	/** Name of a part (such as "MFrag Speed_MFrag/resident Speed") to its value, which has a value-based equals. */
	private final Map<String, Object> parts = new HashMap<String, Object>();

	private MTheoryContent() {
	}

	/** @return what the model holds now */
	static MTheoryContent of(MultiEntityBayesianNetwork model) {
		MTheoryContent content = new MTheoryContent();
		Map<String, Object> parts = content.parts;
		parts.put("name", text(model.getName()));
		parts.put("description", text(model.getDescription()));
		parts.put("label", text(model.getLabel()));
		Object format = model.getFormatContent();
		if (format != null) {
			parts.put("format", format);
		}
		for (MFrag mfrag : model.getDomainMFragList()) {
			content.addMFrag(mfrag);
		}
		for (ObjectEntity entity : model.getObjectEntityContainer().getListEntity()) {
			content.addEntity(model, entity);
		}
		return content;
	}

	/** @return the content of a model that can't be read; it isn't equal to that of one that can, so it counts as changed */
	static MTheoryContent unknown() {
		return new MTheoryContent();
	}

	/** @return the content that no model ever has, not even one that can't be read */
	static MTheoryContent neverSaved() {
		MTheoryContent content = new MTheoryContent();
		content.parts.put("never saved", Boolean.TRUE);
		return content;
	}

	/** Many places write an empty text where there was none; that is no change. */
	private static String text(String text) {
		return text == null ? "" : text;
	}

	/**
	 * Adds a part. The names of a model's elements are unique, and their order isn't in here, because a file that is opened has
	 * an order of its own. Should two have one name, both are kept.
	 */
	private void put(String key, Object value) {
		String free = key;
		while (parts.containsKey(free)) {
			free += "'";
		}
		parts.put(free, value);
	}

	private void addMFrag(MFrag mfrag) {
		String key = "MFrag " + mfrag.getName();
		put(key, Arrays.asList(text(mfrag.getDescription()), text(mfrag.getLabel())));
		put("drawn/" + key, mfrag.getMapPosition() == null ? ""
				: Arrays.asList(mfrag.getMapPosition().getX(), mfrag.getMapPosition().getY()));
		for (OrdinaryVariable variable : mfrag.getOrdinaryVariableList()) {
			addNode(key + "/variable ", variable,
					variable.getValueType() == null ? "" : variable.getValueType().getName());
		}
		for (ResidentNode node : mfrag.getResidentNodeList()) {
			addNode(key + "/resident ", node, arguments(node.getOrdinaryVariableList()), states(node),
					text(node.getTableFunction()), parents(node));
		}
		for (InputNode node : mfrag.getInputNodeList()) {
			addNode(key + "/input ", node, term(node.getInputInstanceOf() instanceof ResidentNode
					? node.getResidentNodePointer() : node.getInputInstanceOf()));
		}
		for (ContextNode node : mfrag.getContextNodeList()) {
			addNode(key + "/context ", node, formula(node.getFormulaTree()));
		}
	}

	private void addNode(String key, Node node, Object... values) {
		List<Object> value = new ArrayList<Object>(Arrays.asList(node.getClass().getName(), text(node.getDescription()),
				text(node.getLabel())));
		value.addAll(Arrays.asList(values));
		put(key + node.getName(), value);
		put("drawn/" + key + node.getName(), Arrays.<Object>asList(node.getPosition() == null ? "" : node.getPosition().getX(),
				node.getPosition() == null ? "" : node.getPosition().getY(), node.getWidth(), node.getHeight(),
				node.getColor() == null ? "" : node.getColor().getRGB()));
	}

	private static List<Object> arguments(List<OrdinaryVariable> variables) {
		List<Object> names = new ArrayList<Object>();
		for (OrdinaryVariable variable : variables) {
			names.add(variable == null ? "" : variable.getName());
		}
		return names;
	}

	private static List<Object> states(ResidentNode node) {
		List<Object> states = new ArrayList<Object>();
		if (node.getNumber() != null || node.isNumberWithoutType()) {
			states.add(Arrays.<Object>asList("number", node.getNumber())); // it can't change, and equals looks at its unit too
		}
		for (StateLink link : node.getPossibleValueLinkList()) {
			Entity state = link.getState();
			states.add(Arrays.<Object>asList(state.getName(), link.isGloballyExclusive(),
					// the file keeps these for a state of the user's; the others are described where they are defined
					state instanceof CategoricalStateEntity ? text(state.getDescription()) + "\n" + text(state.getLabel()) : ""));
		}
		return states;
	}

	/** Their order isn't in it: a file doesn't keep it. */
	private static Set<String> parents(ResidentNode node) {
		Set<String> parents = new TreeSet<String>();
		for (ResidentNode parent : node.getResidentNodeFatherList()) {
			parents.add("resident " + parent.getName());
		}
		for (InputNode parent : node.getParentInputNodesList()) {
			parents.add("input " + parent.getName());
		}
		return parents;
	}

	/** @param term what an input node or a formula names: a resident node with arguments, or something with only a name */
	private static Object term(Object term) {
		if (term instanceof ResidentNodePointer) {
			ResidentNodePointer pointer = (ResidentNodePointer) term;
			return Arrays.<Object>asList(pointer.getResidentNode().getName(),
					arguments(Arrays.asList(pointer.getOrdinaryVariableArray())));
		} else if (term instanceof Node) {
			return text(((Node) term).getName());
		} else if (term instanceof Entity) {
			return text(((Entity) term).getName());
		} else if (term instanceof BuiltInRV) {
			return text(((BuiltInRV) term).getName());
		}
		return "";
	}

	private static List<Object> formula(NodeFormulaTree formula) {
		if (formula == null) {
			return Collections.emptyList();
		}
		List<Object> ret = new ArrayList<Object>();
		ret.add(term(formula.getNodeVariable()));
		for (NodeFormulaTree child : formula.getChildren()) {
			ret.add(formula(child));
		}
		return ret;
	}

	private void addEntity(MultiEntityBayesianNetwork model, ObjectEntity entity) {
		Set<String> parents = new TreeSet<String>();
		for (ObjectEntity parent : model.getObjectEntityContainer().getParentsOfObjectEntity(entity)) {
			parents.add(parent.getName());
		}
		Map<String, Object> instances = new HashMap<String, Object>();
		for (ObjectEntityInstance instance : entity.getInstanceList()) {
			ObjectEntityInstance before = instance instanceof ObjectEntityInstanceOrdereable
					? ((ObjectEntityInstanceOrdereable) instance).getPrev() : null;
			instances.put(instance.getName(), Arrays.asList(text(instance.getDescription()), text(instance.getLabel()),
					before == null ? "" : before.getName()));
		}
		parts.put("entity " + entity.getName(), Arrays.<Object>asList(text(entity.getDescription()), text(entity.getLabel()),
				entity.getType() == null ? "" : entity.getType().getName(), entity.isOrdereable(), parents, instances));
	}

	/** @return the names of the parts that aren't the same here and there, also those that only one of them has */
	Set<String> differences(MTheoryContent other) {
		Set<String> names = new TreeSet<String>(parts.keySet());
		names.addAll(other.parts.keySet());
		Set<String> ret = new TreeSet<String>();
		for (String name : names) {
			Object here = parts.get(name);
			if (here == null || !here.equals(other.parts.get(name))) {
				ret.add(name);
			}
		}
		return ret;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof MTheoryContent && parts.equals(((MTheoryContent) other).parts);
	}

	@Override
	public int hashCode() {
		return parts.keySet().hashCode();
	}
}
