package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * PR-OWL 2 models of this module's tests, saved as .ubf (#3764). The file beside a .ubf needs a name of its own for everything, so
 * many of them couldn't be saved.
 */
public class Prowl2ModelsSaveAsUbfTest {

	private static final String[] SAVED = { "DefaultDistributionTest.owl", "EmptyArgumentContext.owl",
			"GoalAchievementPolymorphismLPDScript.owl", "ManualFindingsTest.owl", "SimpleContextUncertainty.owl",
			"SimpleContextUncertainty2.owl", "SingleNodeWithFindings.owl", "VehicleIdentification/VehicleIdentification.owl",
			"VehicleIdentificationTBox/VehicleIdentificationTBox.owl", "childAndParentExample.owl", "conditions/OldConditions.owl",
			"explanationTest.owl", "forward_comp/test.owl", "simple_polymorphism.owl" };

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork open(String name) throws Exception {
		File owl = new File(getClass().getResource("/" + name).toURI());
		return OWLAPICompatiblePROWL2IO.newInstance().loadMebn(owl);
	}

	private MultiEntityBayesianNetwork saveAndOpen(MultiEntityBayesianNetwork mebn) throws Exception {
		File ubf = new File(folder.newFolder(), "model.ubf");
		UbfIO.getInstance().saveMebn(ubf, mebn);
		return UbfIO.getInstance().loadMebn(ubf);
	}

	@Test
	public void theyAreSavedAndOpenWithTheSameContent() throws Exception {
		List<String> wrong = new ArrayList<String>();
		for (String name : SAVED) {
			try {
				MultiEntityBayesianNetwork mebn = open(name);
				List<String> before = content(mebn);
				List<String> after = content(saveAndOpen(mebn));
				if (!before.equals(after)) {
					List<String> lost = new ArrayList<String>(before);
					lost.removeAll(after);
					after.removeAll(before);
					wrong.add(name + " lost " + lost + " got " + after);
				}
			} catch (Exception e) {
				wrong.add(name + " " + e);
			}
		}
		assertEquals(String.join("\n", wrong), 0, wrong.size());
	}

	/** A question about a model that had an entity and a state of one name has the same answer after it. */
	@Test
	public void aQuestionHasTheSameAnswer() throws Exception {
		String name = "VehicleIdentification/VehicleIdentification.owl";
		String before = answer(open(name));
		assertTrue(before, before.contains("="));
		assertEquals(before, answer(saveAndOpen(open(name))));
	}

	/** An entity that is only of Thing can't be in the file: the message says so, and nothing is written. */
	@Test
	public void theOneThatCannotBeSavedSaysWhy() throws Exception {
		MultiEntityBayesianNetwork mebn = open("EntityContextExample.owl");
		File ubf = new File(folder.getRoot(), "model.ubf");
		try {
			UbfIO.getInstance().saveMebn(ubf, mebn);
			fail("saved");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Thing") && e.getMessage().contains("Maybe"));
		}
		assertTrue(!ubf.exists());
	}

	/** The entities, but for those of the root (Thing has everything in a PR-OWL 2 file), the states and the nodes. */
	private static List<String> content(MultiEntityBayesianNetwork mebn) {
		List<String> lines = new ArrayList<String>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			if (entity != mebn.getObjectEntityContainer().getRootObjectEntity()
					&& !entity.getName().equals(mebn.getObjectEntityContainer().getRootObjectEntity().getName())) {
				for (ObjectEntityInstance instance : entity.getInstanceList()) {
					lines.add("entity " + entity.getName() + " " + instance.getName());
				}
			}
		}
		for (CategoricalStateEntity state : mebn.getCategoricalStatesEntityContainer().getListEntity()) {
			lines.add("state " + state.getName());
		}
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			List<String> values = new ArrayList<String>();
			for (Entity value : resident.getPossibleValueList()) {
				values.add(value.getName());
			}
			Collections.sort(values);
			lines.add("node " + resident.getName() + " " + values + " "
					+ String.valueOf(resident.getTableFunction()).replaceAll("\\s+", ""));
		}
		for (unbbayes.prs.mebn.MFrag mFrag : mebn.getMFragList()) {
			for (unbbayes.prs.mebn.ContextNode context : mFrag.getContextNodeList()) {
				lines.add("condition " + mFrag.getName() + " " + context.getLabel());
			}
		}
		Collections.sort(lines);
		return lines;
	}

	private static String answer(MultiEntityBayesianNetwork mebn) throws Exception {
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		kb.createGenerativeKnowledgeBase(mebn);
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				kb.insertEntityInstance(instance);
			}
		}
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		MEBNQueryService service = new MEBNQueryService();
		SSBN ssbn = service.executeQuery(mebn, kb, new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(mebn, "ObjectType", "Obj1")));
		ProbabilisticNetwork net = ssbn.getProbabilisticNetwork();
		net.compile();
		StringBuilder line = new StringBuilder();
		for (Node node : net.getNodes()) {
			if (node.getName().equals("ObjectType__Obj1")) {
				TreeVariable variable = (TreeVariable) node;
				for (int i = 0; i < variable.getStatesSize(); i++) {
					line.append(String.format(" %s=%.4f", variable.getStateAt(i), variable.getMarginalAt(i)));
				}
			}
		}
		return line.toString();
	}
}
