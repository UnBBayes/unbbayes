package unbbayes.prs.mebn.compiler.lpd;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.After;
import org.junit.Before;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/** One MFrag with the variables s, st and st2 (ships) and p (a place), and the nodes that {@link #model} makes: a base for tests of scripts. */
abstract class ScriptTestModel {

	Locale locale;
	MultiEntityBayesianNetwork mebn;
	MFrag mfrag;
	final Map<String, OrdinaryVariable> variables = new LinkedHashMap<String, OrdinaryVariable>();
	List<String> warnings;

	@Before
	public void model() throws Exception {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		mebn = new MultiEntityBayesianNetwork("Ships");
		mfrag = new MFrag("Danger_MFrag", mebn);
		mebn.addDomainMFrag(mfrag);
		ObjectEntity ship = type("Ship", "ST0", "ST1", "ST2", "ST3");
		ObjectEntity place = type("Place", "L2", "L3");
		for (String name : new String[] { "s", "st", "st2", "p" }) {
			OrdinaryVariable variable = new OrdinaryVariable(name, (name.equals("p") ? place : ship).getType(), mfrag);
			mfrag.addOrdinaryVariable(variable);
			variables.put(name, variable);
		}
		List<ResidentNode> parents = new ArrayList<ResidentNode>();
		parents.add(node("Alert", null, "s"));
		parents.add(node("Location", place, "s"));
		parents.add(node("A", null, "st"));
		parents.add(node("B", null, "st"));
		parents.add(node("At", place, "st"));
		parents.add(node("Near", null, "st", "st2"));
		parents.add(node("Watched", null, "p"));
		ResidentNode danger = node("Danger", null, "s");
		danger.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		danger.removeAllPossibleValues();
		for (String state : new String[] { "Low", "Medium", "High" }) {
			danger.addPossibleValueLink(mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state));
		}
		ResidentNode next = node("Next", place, "s");
		for (ResidentNode parent : parents) {
			mfrag.addEdge(new Edge(parent, danger));
			mfrag.addEdge(new Edge(parent, next));
		}
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	ObjectEntity type(String name, String... entities) throws Exception {
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity(name);
		for (String entity : entities) {
			add(name, entity);
		}
		return type;
	}

	void add(String type, String entity) throws Exception {
		mebn.getObjectEntityContainer().addEntityInstance(mebn.getObjectEntityContainer().getObjectEntityByName(type).addInstance(entity));
	}

	/** @param place its type; null for a Boolean node without "absurd" */
	ResidentNode node(String name, ObjectEntity place, String... arguments) throws Exception {
		ResidentNode node = new ResidentNode(name, mfrag);
		mfrag.addResidentNode(node);
		for (String argument : arguments) {
			node.addArgument(variables.get(argument), true);
		}
		if (place != null) {
			node.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
			node.addPossibleValueLink(place);
		} else {
			node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		}
		return node;
	}

	// ---- helpers

	SSBNNode ground(ProbabilisticNetwork net, String text) {
		ResidentNode resident = mebn.getDomainResidentNode(text.substring(0, text.indexOf('(')));
		SSBNNode node = SSBNNode.getInstance(net, resident);
		String[] entities = text.substring(text.indexOf('(') + 1, text.length() - 1).split(", *");
		List<OVInstance> arguments = new ArrayList<OVInstance>();
		for (int i = 0; i < entities.length; i++) {
			OrdinaryVariable variable = resident.getOrdinaryVariableList().get(i);
			OVInstance argument = OVInstance.getInstance(variable, LiteralEntityInstance.getInstance(entities[i], variable.getValueType()));
			arguments.add(argument);
			node.addArgument(argument);
		}
		node.addArgumentsForMFrag(mfrag, arguments);
		node.getProbNode().setName(text.replace(", ", ","));
		return node;
	}

	SSBNNode child(String name, String script, String... parents) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");
		SSBNNode child = ground(net, name + "(ST0)");
		child.getResident().setTableFunction(script);
		for (String parent : parents) {
			child.addParent(ground(net, parent), false);
		}
		return child;
	}

	double[] fill(SSBNNode child) throws Exception {
		PotentialTable table = Compiler.getInstance(child.getResident(), child).generateCPT(child);
		warnings = LpdTableWarning.texts(child.getTableWarnings());
		double[] cells = new double[table.tableSize()];
		INode node = child.getProbNode();
		List<String> order = Arrays.asList("Low", "Medium", "High"); // the model sorts the states by name; the tests don't
		for (int i = 0; i < cells.length; i++) {
			int state = i % node.getStatesSize();
			int place = order.contains(node.getStateAt(state)) ? order.indexOf(node.getStateAt(state)) : state;
			cells[i - state + place] = table.getValue(i);
		}
		return cells;
	}

	double[] table(String body, String... parents) throws Exception {
		return fill(child("Danger", "lpd2\n" + body, parents));
	}
}
