package unbbayes.prs.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.entity.Entity;

/** A resident node that stands for a number (#2595). */
public class NodeNumberTest {

	private static final NumericType TEMPERATURE = NumericType.parse("Real[-50..150]").withUnit("\u00b0C");

	private static void refuses(Class<? extends Exception> expected, Runnable action) {
		try {
			action.run();
		} catch (RuntimeException e) {
			assertEquals(expected, e.getClass());
			return;
		}
		fail("it was accepted");
	}

	@Test
	public void keepsWhatTheAuthorSaid() {
		NodeNumber number = new NodeNumber(TEMPERATURE, 24, Arrays.asList(25.0, 12.000000000000002));
		assertEquals(TEMPERATURE, number.getType());
		assertEquals(24, number.getWantedBins());
		assertEquals(Arrays.asList(25.0, 12.000000000000002), number.getOwnEdges());
		assertEquals(number, new NodeNumber(TEMPERATURE, 24, Arrays.asList(25.0, 12.000000000000002)));
		assertNotEquals(number, new NodeNumber(TEMPERATURE));
		assertEquals("Core's number of steps", 32, new NodeNumber(TEMPERATURE).getWantedBins());
		refuses(UnsupportedOperationException.class, () -> number.getOwnEdges().add(1.0));
	}

	@Test
	public void refusesWhatCoreCantUse() {
		refuses(NumericModelException.class, () -> new NodeNumber(null));
		refuses(NumericModelException.class, () -> new NodeNumber(TEMPERATURE, 0, Collections.<Double>emptyList()));
		refuses(NumericModelException.class, () -> new NodeNumber(TEMPERATURE, 32, Arrays.asList(200.0)));
	}

	@Test
	public void aNodeHasStatesOrIsANumber() {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("M");
		ResidentNode node = new ResidentNode("Temperature", new MFrag("F", mebn));
		Entity hot = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity("hot");
		assertNull(node.getNumber());
		node.addPossibleValueLink(hot);
		refuses(IllegalStateException.class, () -> node.setNumber(new NodeNumber(TEMPERATURE)));
		assertNull(node.getNumber());

		node.removeAllPossibleValues();
		node.setNumber(new NodeNumber(TEMPERATURE));
		refuses(IllegalStateException.class, () -> node.addPossibleValueLink(hot));
		assertTrue(node.getPossibleValueLinkList().isEmpty());
		assertEquals("a copy is the same number", node.getNumber(), node.clone().getNumber());

		node.setNumber(null);
		node.addPossibleValueLink(hot);
		assertEquals(1, node.getPossibleValueLinkList().size());
	}
}
