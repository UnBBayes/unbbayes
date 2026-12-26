package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.io.File;
import java.util.List;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;

/**
 * Two MFrags can have variables of the same name and type. After the model is saved and opened, every argument is still a
 * variable of its own MFrag, in its old place, also if the names of the MFrags have one hash code in Java (#3946).
 * The same test for PR-OWL 2 is in the plug-ins (#252).
 */
public class SameVariableNamesMebnTest {

	/** The second pair of names has one hash code in Java. The writer found the variables by it. */
	private static final String[][] MFRAGS = {{"Near_MFrag", "Far_MFrag"}, {"Aa_MFrag", "BB_MFrag"}};

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	/** Near(x, y) in the first MFrag. The second has other variables x and y, Far(y, x), its parent Near(y, x), and a condition. */
	private static MultiEntityBayesianNetwork model(String first, String second) throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Places");
		ObjectEntity place = mebn.getObjectEntityContainer().createObjectEntity("Place");
		MFrag one = mFrag(mebn, first, place);
		MFrag two = mFrag(mebn, second, place);
		ResidentNode near = resident(one, "Near", "x", "y");
		ResidentNode far = resident(two, "Far", "y", "x");
		InputNode input = new InputNode("Near_input", two);
		two.addInputNode(input);
		input.setInputInstanceOf(near);
		point(input.getResidentNodePointer(), two, "y", "x");
		input.addResidentNodeChild(far);
		ResidentNodePointer inCondition = new ResidentNodePointer(near, null);
		point(inCondition, two, "x", "y");
		NodeFormulaTree not = new NodeFormulaTree("not", EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, new BuiltInRVNot());
		not.addChild(new NodeFormulaTree("Near", EnumType.OPERAND, EnumSubType.NODE, inCondition));
		ContextNode condition = new ContextNode("Condition", two);
		two.addContextNode(condition);
		condition.setFormulaTree(not);
		return mebn;
	}

	private static MFrag mFrag(MultiEntityBayesianNetwork mebn, String name, ObjectEntity type) {
		MFrag mFrag = new MFrag(name, mebn);
		mebn.addDomainMFrag(mFrag);
		for (String variable : new String[] {"x", "y"}) {
			mFrag.addOrdinaryVariable(new OrdinaryVariable(variable, type.getType(), mFrag));
		}
		return mFrag;
	}

	private static ResidentNode resident(MFrag mFrag, String name, String... arguments) throws Exception {
		ResidentNode resident = new ResidentNode(name, mFrag);
		mFrag.addResidentNode(resident);
		for (String argument : arguments) {
			resident.addArgument(mFrag.getOrdinaryVariableByName(argument), true);
		}
		new ModelController(mFrag.getMultiEntityBayesianNetwork()).addBooleanAsPossibleValue(resident);
		return resident;
	}

	private static void point(ResidentNodePointer pointer, MFrag mFrag, String... arguments) throws Exception {
		for (int i = 0; i < arguments.length; i++) {
			pointer.addOrdinaryVariable(mFrag.getOrdinaryVariableByName(arguments[i]), i);
		}
	}

	/** Every argument in the model, with the MFrag of its variable. */
	private static String arguments(MultiEntityBayesianNetwork mebn) {
		TreeSet<String> all = new TreeSet<String>();
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			for (ResidentNode resident : mFrag.getResidentNodeList()) {
				all.add(line(mFrag, resident.getName(), resident.getOrdinaryVariableList()));
			}
			for (InputNode input : mFrag.getInputNodeList()) {
				all.add(line(mFrag, "input", input.getOrdinaryVariableList()));
			}
			for (ContextNode context : mFrag.getContextNodeList()) {
				ResidentNodePointer pointer = (ResidentNodePointer) context.getFormulaTree().getChildren().get(0).getNodeVariable();
				all.add(line(mFrag, "condition", pointer.getOrdinaryVariableList()));
			}
		}
		return all.toString();
	}

	private static String line(MFrag mFrag, String node, List<OrdinaryVariable> variables) {
		StringBuilder line = new StringBuilder(mFrag.getName() + " has " + node + "(");
		for (OrdinaryVariable variable : variables) {
			assertSame(line + " and " + variable, variable.getMFrag().getOrdinaryVariableByName(variable.getName()), variable);
			line.append(variable.getMFrag().getName()).append('.').append(variable.getName()).append(' ');
		}
		return line.toString().trim() + ")";
	}

	/** Saves both models, opens them again and compares the arguments. */
	private void check(String extension) throws Exception {
		for (String[] names : MFRAGS) {
			String first = names[0], second = names[1];
			TreeSet<String> expected = new TreeSet<String>();
			expected.add(first + " has Near(" + first + ".x " + first + ".y)");
			expected.add(second + " has Far(" + second + ".y " + second + ".x)");
			expected.add(second + " has input(" + second + ".y " + second + ".x)");
			expected.add(second + " has condition(" + second + ".x " + second + ".y)");
			MultiEntityBayesianNetwork mebn = model(first, second);
			assertEquals("before saving", expected.toString(), arguments(mebn));
			File file = new File(temporary.getRoot(), first + extension);
			MebnIO io = extension.equals(".ubf") ? UbfIO.getInstance() : new PrOwlIO();
			io.saveMebn(file, mebn);
			assertEquals(file.getName(), expected.toString(), arguments(io.loadMebn(file)));
		}
	}

	@Test
	public void eachArgumentStaysInItsMFragInTheOwl() throws Exception {
		check(".owl");
	}

	/** The .ubf has an .owl beside it, with the arguments. */
	@Test
	public void eachArgumentStaysInItsMFragInTheUbf() throws Exception {
		check(".ubf");
	}
}
