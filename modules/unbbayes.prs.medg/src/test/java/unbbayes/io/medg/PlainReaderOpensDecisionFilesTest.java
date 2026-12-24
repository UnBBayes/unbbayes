package unbbayes.io.medg;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.UbfIO2;
import unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.io.mebn.owlapi.ReadingWarnings;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;

/** The plain PR-OWL 2 reader and the files of MEDG: it used to freeze on them (#3333). */
public class PlainReaderOpensDecisionFilesTest {

	/** Without the fix the reader never ends. A model opens in a few seconds. */
	private static final long TIME_LIMIT = 120000;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The file opens, its decision and utility nodes are named, and the classes of PR-OWL 2 Decision aren't types. */
	@Test(timeout = TIME_LIMIT)
	public void aDecisionModel() throws Exception {
		UbfIO plain = plainReader();
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) plain.load(new File("examples/fisher/fisher.ubf"));
		assertNull(mebn.getObjectEntityContainer().getObjectEntityByName("DomainDecisionNode"));
		assertNull(mebn.getObjectEntityContainer().getObjectEntityByName("DomainUtilityNode"));
		assertEquals(1, plain.getLoadWarnings().size());
		assertEquals(ReadingWarnings.DECISION_NODES, plain.getLoadWarnings().get(0).getCode());
		String message = plain.getLoadWarnings().get(0).getMessage();
		assertTrue(message, message.contains("AllowableCatchVolume, UtilitySea"));
	}

	/** MEDG's own reader knows these nodes, so it has nothing to say. */
	@Test(timeout = TIME_LIMIT)
	public void theReaderOfMedgSaysNothing() throws Exception {
		PROWL2DecisionIO io = (PROWL2DecisionIO) PROWL2DecisionIO.getInstance();
		assertNotNull(io.load(new File("examples/fisher/fisher.owl")));
		assertEquals(Collections.emptyList(), io.getLoadWarnings());
	}

	/** An ordinary model that was saved as PR-OWL 2 Decision has all its parts with the plain reader. */
	@Test(timeout = TIME_LIMIT)
	public void anOrdinaryModelSavedAsPrOwl2Decision() throws Exception {
		File sample = new File("../unbbayes.gui.mebn.ontology.protege/src/test/resources/VehicleIdentification/VehicleIdentification.owl");
		MultiEntityBayesianNetwork before = (MultiEntityBayesianNetwork) plainReader().load(sample);
		File saved = new File(folder.getRoot(), "saved.owl");
		((PROWL2DecisionIO) PROWL2DecisionIO.getInstance()).save(saved, before);

		UbfIO plain = plainReader();
		MultiEntityBayesianNetwork after = (MultiEntityBayesianNetwork) plain.load(saved);
		assertEquals(Collections.emptyList(), plain.getLoadWarnings());
		assertEquals(parts((MultiEntityBayesianNetwork) plainReader().load(sample)), parts(after));
		assertTrue(parts(after).size() > 20);
	}

	private static UbfIO plainReader() {
		UbfIO2 ubf = UbfIO2.getInstance();
		OWLAPICompatiblePROWL2IO owl = PlainPrOwl2.create();
		ubf.setProwlIO(owl);
		return ubf;
	}

	/** The plain reader, which finds MEDG's ontology in the plug-in's folder, so that the test needs no network. */
	private static final class PlainPrOwl2 extends OWLAPICompatiblePROWL2IO {
		static PlainPrOwl2 create() {
			PlainPrOwl2 ret = new PlainPrOwl2();
			ret.initialize();
			return ret;
		}

		@Override
		protected void addLocalIRIMappers(org.semanticweb.owlapi.model.OWLOntologyManager manager) {
			super.addLocalIRIMappers(manager);
			((PROWL2DecisionIO) PROWL2DecisionIO.getInstance()).addLocalIRIMappers(manager);
		}
	}

	/** Types with their parents and individuals, nodes with their states, arguments, parents and tables, and conditions. */
	private static Map<String, String> parts(MultiEntityBayesianNetwork mebn) {
		Map<String, String> parts = new TreeMap<String, String>();
		for (ObjectEntity type : mebn.getObjectEntityContainer().getListEntity()) {
			if (type == mebn.getObjectEntityContainer().getRootObjectEntity()) {
				continue; // its individuals are the pieces of the file itself, such as Speed_Table, and saving names them anew
			}
			parts.put("type " + type.getName(), sorted(mebn.getObjectEntityContainer().getParentsOfObjectEntity(type)) + " "
					+ sorted(type.getInstanceList()));
		}
		for (MFrag mFrag : mebn.getMFragList()) {
			parts.put("MFrag " + mFrag.getName(), sorted(mFrag.getOrdinaryVariableList()) + " " + mFrag.getInputNodeList().size());
			for (ResidentNode node : mFrag.getResidentNodeList()) {
				parts.put("node " + node.getName(), sorted(node.getPossibleValueListIncludingEntityInstances()) + " "
						+ node.getOrdinaryVariablesInArgument() + " " + node.getTableFunction());
			}
			for (ContextNode node : mFrag.getContextNodeList()) {
				parts.put("condition " + mFrag.getName() + " " + node.getName(), node.getFormulaTree().getFormulaViewText());
			}
		}
		return parts;
	}

	private static java.util.List<String> sorted(java.util.Collection<?> items) {
		java.util.List<String> names = new java.util.ArrayList<String>();
		for (Object item : items) {
			names.add(String.valueOf(item));
		}
		Collections.sort(names);
		return names;
	}
}
