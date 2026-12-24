package unbbayes.prs.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** Moving an argument of a resident node moves it in all that names the node (#2878). */
public class ResidentNodeMoveArgumentTest {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private ResidentNode node;

	@Before
	public void open() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		node = model.getDomainResidentNode("HarmPotential");
	}

	private static List<String> names(List<OrdinaryVariable> variables) {
		return variables.stream().map(one -> one.getName()).collect(Collectors.toList());
	}

	private static List<InputNode> copiesOf(ResidentNode node, MultiEntityBayesianNetwork model) {
		return model.getDomainMFragList().stream().flatMap(mfrag -> mfrag.getInputNodeList().stream())
				.filter(input -> input.getInputInstanceOf() == node).collect(Collectors.toList());
	}

	private static List<String> arguments(InputNode input) {
		return names(Arrays.asList(input.getResidentNodePointer().getOrdinaryVariableArray()));
	}

	@Test
	public void theCopiesAndTheNumbersFollow() {
		assertEquals(Arrays.asList("st", "t"), names(node.getOrdinaryVariableList()));
		List<InputNode> copies = copiesOf(node, model);
		List<List<String>> before = copies.stream().map(one -> arguments(one)).collect(Collectors.toList());

		node.moveArgument(0, 1);
		assertEquals(Arrays.asList("t", "st"), names(node.getOrdinaryVariableList()));
		for (Argument argument : node.getArgumentList()) {
			assertSame(argument.getOVariable(), node.getOrdinaryVariableList().get(argument.getArgNumber() - 1));
		}
		for (int i = 0; i < copies.size(); i++) {
			assertEquals(Arrays.asList(before.get(i).get(1), before.get(i).get(0)), arguments(copies.get(i)));
		}

		node.moveArgument(1, 0);
		assertEquals(Arrays.asList("st", "t"), names(node.getOrdinaryVariableList()));
		assertEquals(before, copies.stream().map(one -> arguments(one)).collect(Collectors.toList()));
	}

	/** Of three, the ones between the two places move by one. */
	@Test
	public void aListMovesBothWays() {
		List<String> list = Arrays.asList("a", "b", "c", "d");
		ResidentNode.moveWithin(list, 0, 2);
		assertEquals(Arrays.asList("b", "c", "a", "d"), list);
		ResidentNode.moveWithin(list, 2, 0);
		assertEquals(Arrays.asList("a", "b", "c", "d"), list);
		ResidentNode.moveWithin(list, 1, 1);
		assertEquals(Arrays.asList("a", "b", "c", "d"), list);
	}

	@Test
	public void theObservationsFollow() {
		ObjectEntityInstance ship = new ObjectEntityInstance("Ship1", type("Starship")),
				time = new ObjectEntityInstance("Time1", type("TimeStep"));
		node.getRandomVariableFindingList().clear();
		node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] {ship, time},
				node.getPossibleValueList().get(0), model));
		node.moveArgument(0, 1);
		assertEquals(Arrays.asList(time, ship), Arrays.asList(node.getRandomVariableFindingList().get(0).getArguments()));
	}

	private ObjectEntity type(String name) {
		return model.getObjectEntityContainer().getObjectEntityByName(name);
	}

	@Test
	public void theFileKeepsTheOrder() throws Exception {
		node.moveArgument(0, 1);
		List<List<String>> copies = copiesOf(node, model).stream().map(one -> arguments(one)).collect(Collectors.toList());
		File file = new File(temporary.getRoot(), "moved.ubf");
		UbfIO.getInstance().saveMebn(file, model);
		MultiEntityBayesianNetwork again = UbfIO.getInstance().loadMebn(file);
		ResidentNode read = again.getDomainResidentNode("HarmPotential");
		assertEquals(Arrays.asList("t", "st"), names(read.getOrdinaryVariableList()));
		assertEquals(copies.stream().map(one -> one.toString()).sorted().collect(Collectors.toList()), copiesOf(read, again).stream()
				.map(one -> arguments(one).toString()).sorted().collect(Collectors.toList()));
	}

	@Test
	public void aWrongPlaceChangesNothing() {
		for (int[] places : new int[][] {{0, 2}, {-1, 0}}) {
			try {
				node.moveArgument(places[0], places[1]);
				fail(Arrays.toString(places));
			} catch (IndexOutOfBoundsException expected) {
				// as it should
			}
		}
		assertEquals(Arrays.asList("st", "t"), names(node.getOrdinaryVariableList()));
	}
}
