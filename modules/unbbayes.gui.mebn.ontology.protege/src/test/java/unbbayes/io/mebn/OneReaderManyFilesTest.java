package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.io.mebn.protege.Protege41CompatiblePROWL2IO;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.context.NodeFormulaTree;

/** One reader gives each file its own model, also after a save (#3263). */
public class OneReaderManyFilesTest {

	private static final File STAR_TREK = new File("../../examples/mebn/StarTrek/StarTrek.ubf");

	/** Tests run with Java's assertions on, and one in HermiT fails; the plug-in's reader turns it off before HermiT is loaded. */
	@BeforeClass
	public static void hermitWithoutItsAssertion() {
		Protege41CompatiblePROWL2IO.newInstance();
	}

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private static MultiEntityBayesianNetwork classic() throws Exception {
		return UbfIO.getInstance().loadMebn(STAR_TREK);
	}

	/** @return true if the formula, or a part of it, has nothing in it */
	private static boolean isEmpty(NodeFormulaTree formula) {
		return formula == null || formula.getNodeVariable() == null
				|| formula.getChildren().stream().anyMatch(OneReaderManyFilesTest::isEmpty);
	}

	/** @return each condition with its MFrag */
	private static List<String> conditions(MultiEntityBayesianNetwork model) {
		List<String> all = new ArrayList<String>();
		for (MFrag mfrag : model.getMFragList()) {
			for (ContextNode node : mfrag.getContextNodeList()) {
				assertFalse(node.getName() + " is empty or has an empty part", isEmpty(node.getFormulaTree()));
				all.add(mfrag.getName() + ": " + node.getFormulaTree().getFormulaViewText());
			}
		}
		Collections.sort(all);
		return all;
	}

	/** The steps of #3263: the earlier model had the content of the file saved just before, and 8 of 12 conditions were empty. */
	@Test
	public void aModelOpenedAfterASaveIsItsOwn() throws Exception {
		File earlier = new File(temporary.getRoot(), "Earlier.ubf");
		MultiEntityBayesianNetwork model = classic();
		model.getMFragByName("Starship_MFrag").setName("Renamed_MFrag");
		UbfIO2.getInstance().save(earlier, model);

		UbfIO2 io = UbfIO2.getInstance();
		File converted = new File(temporary.getRoot(), "Converted.ubf");
		io.save(converted, classic());
		MultiEntityBayesianNetwork opened = (MultiEntityBayesianNetwork) io.load(earlier);
		assertNotNull(opened.getMFragByName("Renamed_MFrag"));
		List<String> expected = conditions((MultiEntityBayesianNetwork) UbfIO2.getInstance().load(earlier));
		assertEquals(12, expected.size());
		assertEquals(expected, conditions(opened));

		MultiEntityBayesianNetwork other = (MultiEntityBayesianNetwork) io.load(converted); // and in the other order
		assertNotNull(other.getMFragByName("Starship_MFrag"));
		assertNull(other.getMFragByName("Renamed_MFrag"));
		assertEquals(12, conditions(other).size());
		assertNotNull(((MultiEntityBayesianNetwork) io.load(earlier)).getMFragByName("Renamed_MFrag"));
	}

	/** The same without Protege's part, where the reader kept its last ontology: each file opened as the model saved just before. */
	@Test
	public void eachOwlFileIsRead() throws Exception {
		File one = new File(temporary.getRoot(), "One.owl");
		File two = new File(temporary.getRoot(), "Two.owl");
		MultiEntityBayesianNetwork model = classic();
		model.getMFragByName("Starship_MFrag").setName("Renamed_MFrag");
		OWLAPICompatiblePROWL2IO.newInstance().saveMebn(two, model);

		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		io.setToInitializeReasoner(true);
		io.saveMebn(one, classic());
		MultiEntityBayesianNetwork afterTheSave = io.loadMebn(two);
		assertNotNull(afterTheSave.getMFragByName("Renamed_MFrag"));
		assertEquals(12, conditions(afterTheSave).size());
		assertNull(io.loadMebn(one).getMFragByName("Renamed_MFrag"));
		assertSame(io.getLastOWLOntology(), io.getLastOWLReasoner().getRootOntology());
		assertNotNull(io.loadMebn(two).getMFragByName("Renamed_MFrag"));
		assertSame("the first file's reasoner", io.getLastOWLOntology(), io.getLastOWLReasoner().getRootOntology());
		OWLReasoner own = io.getLastOWLReasoner();
		io.setLastOWLOntology(io.getLastOWLOntology());
		assertSame("the same ontology keeps it", own, io.getLastOWLReasoner());
	}
}
