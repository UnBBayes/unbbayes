package unbbayes.prs.mebn;

import static org.junit.Assert.assertSame;

import org.junit.Test;

/** A formula holds the node that it names, and a node can be cut and pasted back, which makes another one (#37). */
public class ResidentNodePointerTest {

	private final MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("m");

	private MFrag mfrag(String name) {
		MFrag mfrag = new MFrag(name, mebn);
		mebn.addDomainMFrag(mfrag);
		return mfrag;
	}

	private static ResidentNode resident(MFrag mfrag) {
		ResidentNode node = new ResidentNode("R", mfrag);
		mfrag.addResidentNode(node);
		return node;
	}

	@Test
	public void thePointerOfACutNodeMeansTheModelsNodeOfThatName() {
		MFrag first = mfrag("First"), second = mfrag("Second");
		ResidentNode cut = resident(first);
		ResidentNodePointer pointer = new ResidentNodePointer(cut, new ContextNode("C", mfrag("Uses")));
		assertSame(cut, pointer.getResidentNode());

		first.removeResidentNode(cut);
		assertSame("nothing has its name: it is the one it was made with", cut, pointer.getResidentNode());

		ResidentNode pasted = resident(second);
		assertSame(pasted, pointer.getResidentNode());

		second.removeResidentNode(pasted);
		first.addResidentNode(cut);
		assertSame("an Undo brought it back", cut, pointer.getResidentNode());
	}
}
