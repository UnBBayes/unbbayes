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
			List<Object> all = new ArrayList<Object>(mfrag.getEdges());
			all.addAll(mfrag.getContextNodeList());
			all.addAll(mfrag.getInputNodeList());
			all.addAll(mfrag.getResidentNodeList());
			all.addAll(mfrag.getOrdinaryVariableList());
			KeptElements kept = KeptElements.keep(model, all);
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
