package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;

/**
 * A node can be the parent of a child through two input nodes of one MFrag, e.g. Z(oP) and
 * Z(oP2) with oP and oP2 bound to the same entity. It then has one naming of its arguments per
 * input node, and the CPT compiler must see each of them (issue #2086). These tests cover the
 * bookkeeping: {@link SimpleSSBNNode} keeps every OV array per MFrag, {@link SSBNNode} keeps every
 * argument list per MFrag, and the parent lookup by OV name finds a node under any of them.
 */
public class ArgumentNamingsTest {

	private ResidentNode resident;
	private MFrag mfrag;
	private OrdinaryVariable first;
	private OrdinaryVariable second;

	@Before
	public void load() throws Exception {
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(new File("src/test/resources/mebn/StarTrek.ubf"));
		resident = mebn.getDomainResidentNode("HarmPotential");
		assertNotNull(resident);
		mfrag = resident.getMFrag();
		// two different OVs of one MFrag stand for the two namings
		first = resident.getOrdinaryVariableList().get(0);
		second = resident.getOrdinaryVariableList().get(1);
	}

	/** The last array set is still the one returned; every distinct array is also kept, once. */
	@Test
	public void simpleNodeKeepsEveryOvArrayOfAnMFrag() {
		SimpleSSBNNode node = SimpleSSBNNode.getInstance(resident);
		assertTrue(node.getAllOvArraysForMFrag(mfrag).isEmpty());
		node.setOVArrayForMFrag(mfrag, new OrdinaryVariable[] { first });
		node.setOVArrayForMFrag(mfrag, new OrdinaryVariable[] { second });
		node.setOVArrayForMFrag(mfrag, new OrdinaryVariable[] { second });
		assertArrayEquals(new OrdinaryVariable[] { second }, node.getOvArrayForMFrag(mfrag));
		List<OrdinaryVariable[]> all = node.getAllOvArraysForMFrag(mfrag);
		assertEquals(2, all.size());
		assertArrayEquals(new OrdinaryVariable[] { first }, all.get(0));
		assertArrayEquals(new OrdinaryVariable[] { second }, all.get(1));
		// replacing the whole map keeps the two in step
		node.setMapOvArrayForMFrag(new HashMap<MFrag, OrdinaryVariable[]>(
				Collections.singletonMap(mfrag, new OrdinaryVariable[] { first })));
		assertEquals(1, node.getAllOvArraysForMFrag(mfrag).size());
	}

	/** Every argument list of an MFrag is kept; the selected one stays the last given. */
	@Test
	public void ssbnNodeKeepsEveryNamingAndFindsAnOvInAny() throws Exception {
		SSBNNode node = SSBNNode.getInstance(resident);
		List<OVInstance> byFirst = Collections.singletonList(OVInstance.getInstance(first, entity("ST4", first)));
		List<OVInstance> bySecond = Collections.singletonList(OVInstance.getInstance(second, entity("ST4", second)));
		node.addAlternativeArgumentsForMFrag(mfrag, byFirst);
		// one naming only: nothing to find elsewhere
		assertFalse(node.hasAllOVsInAnotherNaming(mfrag, first.getName()));
		node.addAlternativeArgumentsForMFrag(mfrag, bySecond);
		node.addAlternativeArgumentsForMFrag(mfrag, bySecond);
		assertEquals(2, node.getAllArgumentsForMFrag(mfrag).size());
		assertTrue(node.hasAllOVsInAnotherNaming(mfrag, first.getName()));
		assertTrue(node.hasAllOVsInAnotherNaming(mfrag, second.getName().toUpperCase()));
		assertFalse(node.hasAllOVsInAnotherNaming(mfrag, first.getName(), second.getName()));
		assertFalse(node.hasAllOVsInAnotherNaming(mfrag, "noSuchOV"));
		node.clearArgumentsForMFrag();
		assertTrue(node.getAllArgumentsForMFrag(mfrag).isEmpty());
	}

	private static ILiteralEntityInstance entity(String name, OrdinaryVariable ov) {
		return LiteralEntityInstance.getInstance(name, ov.getValueType());
	}
}
