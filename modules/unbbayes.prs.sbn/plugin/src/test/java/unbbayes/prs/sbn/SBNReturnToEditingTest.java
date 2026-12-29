package unbbayes.prs.sbn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;

import org.junit.jupiter.api.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Both SBN algorithms add a state "uncertainty" to the nodes and take it off again through returnToEditing() (#54). */
public class SBNReturnToEditingTest {

	private ProbabilisticNetwork load() throws Exception {
		return (ProbabilisticNetwork) new CountCompatibleNetIO()
				.load(new File(getClass().getResource("/DEF.net").toURI()));
	}

	/** States and tables, as text. */
	private static String entered(ProbabilisticNetwork net) {
		StringBuilder text = new StringBuilder();
		for (Node node : net.getNodes()) {
			text.append(node.getName());
			for (int i = 0; i < node.getStatesSize(); i++) {
				text.append(' ').append(node.getStateAt(i));
			}
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int i = 0; i < table.tableSize(); i++) {
				text.append(' ').append(table.getValue(i));
			}
			text.append('\n');
		}
		return text.toString();
	}

	@Test
	public void theStateIsTakenOffOnce() throws Exception {
		for (IterativeSecondOrderJunctionTreeAlgorithm algorithm : new IterativeSecondOrderJunctionTreeAlgorithm[] {
				new IterativeJunctionTreeSBNAlgorithm(), new IterativeJunctionTreeStateAppendSBNAlgorithm() }) {
			ProbabilisticNetwork net = load();
			String entered = entered(net);
			algorithm.setNetwork(net);
			algorithm.returnToEditing(); // nothing was compiled
			assertEquals(entered, entered(net));
			for (int round = 0; round < 2; round++) {
				algorithm.run();
				if (algorithm instanceof IterativeJunctionTreeStateAppendSBNAlgorithm) {
					algorithm.propagate(); // this one adds the state only after a propagation
				}
				assertEquals(3, net.getNodeAt(0).getStatesSize());
				algorithm.returnToEditing();
				assertEquals(entered, entered(net));
			}

			// a second call must not put old tables over what the user changes
			((ProbabilisticNode) net.getNode("D")).getProbabilityFunction().setValue(0, .25f);
			((ProbabilisticNode) net.getNode("D")).getProbabilityFunction().setValue(1, .75f);
			String changed = entered(net);
			algorithm.returnToEditing();
			assertEquals(changed, entered(net));
		}
	}

	@Test
	public void aCompileThatFailsIsUndone() throws Exception {
		ProbabilisticNetwork net = load();
		String entered = entered(net);
		IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm(
				new IterativeSecondOrderJunctionTreeAlgorithm() {
					@Override
					public void run() {
						throw new IllegalStateException("stop here");
					}
				});
		algorithm.setNetwork(net);
		assertThrows(IllegalStateException.class, algorithm::run);
		algorithm.returnToEditing();
		assertEquals(entered, entered(net));
	}

}
