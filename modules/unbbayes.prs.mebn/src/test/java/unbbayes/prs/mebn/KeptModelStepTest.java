package unbbayes.prs.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;

/** A set whose element changed its hash finds it again after Undo and Redo (#4820). */
public class KeptModelStepTest {

	@Test
	public void aRenamedNodeIsFoundInItsSet() throws Exception {
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		ResidentNode node = model.getDomainMFragList().get(0).getResidentNodeList().get(0);
		String name = node.getName();
		Set<ResidentNode> set = new HashSet<ResidentNode>();
		set.add(node);
		model.addProperty("set", set);

		KeptModel before = KeptModel.of(model);
		set.remove(node);
		node.setName("Renamed");
		set.add(node); // the set reads the same, with the node in another place
		KeptModel after = before.again();
		before.restore();
		assertEquals(name, node.getName());
		assertTrue("after Undo", set.contains(node));
		after.restore();
		assertEquals("Renamed", node.getName());
		assertTrue("after Redo", set.contains(node));
	}
}
