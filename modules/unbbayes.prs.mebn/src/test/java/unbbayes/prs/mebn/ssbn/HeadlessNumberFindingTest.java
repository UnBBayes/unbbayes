package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.File;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.NumberEntity;

/** A program gives a number as its text (#2595). */
public class HeadlessNumberFindingTest {

	private MultiEntityBayesianNetwork model;

	@Before
	public void open() throws Exception {
		model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		ResidentNode node = model.getDomainResidentNode("StarshipClass");
		node.removeAllPossibleValues();
		node.setNumber(new NodeNumber(NumericType.parse("Real[-50..150]")));
		model.getObjectEntityContainer().addEntityInstance(model.getObjectEntityContainer().getObjectEntityByName("Starship").addInstance("NS1"));
	}

	private NumberEntity number(String text) throws Exception {
		return (NumberEntity) HeadlessMebn.toFinding(model, new HeadlessMebn.Finding("StarshipClass", new String[] { "NS1" }, text)).getState();
	}

	@Test
	public void theTextIsTheNumber() throws Exception {
		assertEquals(28.4, number("28.4").getValue(), 0);
		assertEquals(-3, number("-3").getValue(), 0);
	}

	@Test
	public void whatTheNodeCannotHaveIsAnUnknownState() throws Exception {
		for (String[] one : new String[][] { { "warm", "Finding on StarshipClass: warm isn't a number" },
				{ "200", "Finding on StarshipClass: 200 doesn't fit Real[-50..150]" } }) {
			try {
				number(one[0]);
				fail(one[0]);
			} catch (HeadlessMebn.HeadlessMebnException e) {
				assertEquals(HeadlessMebn.ErrorCode.UNKNOWN_STATE, e.getCode());
				assertEquals(one[1], e.getMessage());
			}
		}
	}
}
