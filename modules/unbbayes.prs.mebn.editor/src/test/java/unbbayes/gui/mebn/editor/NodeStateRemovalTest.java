package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** An observation that Undo takes out is removed by the user, and one that Undo puts back is not (#4947). */
public class NodeStateRemovalTest {

	@Test
	public void addAskUndo() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance()
				.loadMebn(new File("../unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf"));
		ResidentNode node = model.getDomainResidentNode("StarshipClass");
		ObjectEntityInstance ship = model.getObjectEntityContainer().getListEntity().stream()
				.filter(type -> type.getType() == node.getArgumentList().get(0).getOVariable().getValueType()).findFirst().get().addInstance("ST9");
		RandomVariableFinding added = new RandomVariableFinding(node, new ObjectEntityInstance[] { ship },
				node.getPossibleValueByName("Cruiser").getState(), model);
		NodeState before = new NodeState(node);
		node.addRandomVariableFinding(added);
		NodeState after = new NodeState(node);
		RemovedObservations record = RemovedObservations.of(model);

		before.restore(); // Undo
		assertEquals(Collections.singletonList(added), record.get());
		after.restore(); // Redo
		assertTrue(record.get().isEmpty());
		before.restore();
		assertEquals(Collections.singletonList(added), record.get());
	}
}
