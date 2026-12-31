package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/** A selection is deleted and put back, and an added node is taken out and put in again (#4820). */
public class KeptElementsTest {

	private MultiEntityBayesianNetwork model;

	@Before
	public void openStarTrek() throws Exception {
		model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		model.startTrackingChanges();
	}

	@Test
	public void aWholeMFragsElementsGoAndComeBack() throws Exception {
		for (MFrag mfrag : model.getDomainMFragList()) {
			model.setCurrentMFrag(mfrag);
			KeptElements kept = KeptElements.keep(model, everythingIn(mfrag));
			assertTrue(kept.isRestorable());
			for (int turn = 0; turn < 3; turn++) {
				kept.delete();
				assertTrue(mfrag.getName(), mfrag.getResidentNodeList().isEmpty() && mfrag.getContextNodeList().isEmpty()
						&& mfrag.getEdges().isEmpty());
				kept.restore();
				assertFalse(mfrag.getName(), model.hasUnsavedChanges());
			}
		}
	}

	@Test
	public void noParentIsLost() throws Exception {
		// two input nodes of one resident node are equal until their arguments are back, in an order that differs by load
		for (int load = 0; load < 30; load++) {
			MultiEntityBayesianNetwork bombing = new UbfIO().loadMebn(new File("../../examples/mebn/LahoreBombing/LahoreBombing38.ubf"));
			for (MFrag mfrag : bombing.getDomainMFragList()) {
				bombing.setCurrentMFrag(mfrag);
				List<Object> parents = parentsIn(mfrag);
				KeptElements kept = KeptElements.keep(bombing, everythingIn(mfrag));
				kept.delete();
				kept.restore();
				assertEquals(mfrag.getName() + ", load " + load, parents, parentsIn(mfrag));
			}
		}
	}

	private static List<Object> everythingIn(MFrag mfrag) {
		List<Object> all = new ArrayList<Object>(mfrag.getEdges());
		all.addAll(mfrag.getContextNodeList());
		all.addAll(mfrag.getInputNodeList());
		all.addAll(mfrag.getResidentNodeList());
		all.addAll(mfrag.getOrdinaryVariableList());
		return all;
	}

	private static List<Object> parentsIn(MFrag mfrag) {
		List<Object> out = new ArrayList<Object>();
		for (ResidentNode node : mfrag.getResidentNodeList()) {
			out.add(node.getName() + " " + node.getParents().size());
		}
		return out;
	}

	@Test
	public void anAddedNodeIsTakenOutAndPutInAgain() throws Exception {
		ModelController controller = new ModelController(model);
		MFrag mfrag = model.getDomainMFragList().get(0);
		model.setCurrentMFrag(mfrag);
		int before = mfrag.getContextNodeList().size();
		ContextNode added = controller.insertContextNode(10, 10);
		KeptElements kept = KeptElements.added(model, Collections.singletonList(added));
		assertSame(added, mfrag.getContextNodeList().get(before));
		kept.delete();
		assertEquals("Undo", before, mfrag.getContextNodeList().size());
		kept.restore();
		assertSame("Redo", added, mfrag.getContextNodeList().get(before));
		assertFalse(KeptElements.keep(model, Collections.singletonList("something else")).isRestorable());
	}
}
