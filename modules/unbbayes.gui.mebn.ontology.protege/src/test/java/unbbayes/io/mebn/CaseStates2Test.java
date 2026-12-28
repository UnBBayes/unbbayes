package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.LoadWarning;
import unbbayes.io.mebn.owlapi.ReadingWarnings;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.StateLink;

/** PR-OWL 2 keeps states whose names differ only in upper and lower case, such as High and HIGH (#3869). */
public class CaseStates2Test {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UbfIO io = UbfIO2.getInstance();

	/** One node per list of states. */
	private static MultiEntityBayesianNetwork model(String[]... states) throws Exception {
		MultiEntityBayesianNetwork model = new MultiEntityBayesianNetwork("Ships");
		ModelController edits = new ModelController(model);
		MFrag mFrag = new MFrag("Ship_MFrag", model);
		model.addDomainMFrag(mFrag);
		OrdinaryVariable ship = new OrdinaryVariable("s", model.getObjectEntityContainer().createObjectEntity("Starship").getType(), mFrag);
		mFrag.addOrdinaryVariable(ship);
		for (int i = 0; i < states.length; i++) {
			ResidentNode node = new ResidentNode("Node" + i, mFrag);
			mFrag.addResidentNode(node);
			node.addArgument(ship, true);
			for (String state : states[i]) {
				edits.addPossibleValue(node, state);
			}
		}
		return model;
	}

	/** @return the states of each node, without the one that PR-OWL 2 adds by itself */
	private static Map<String, List<String>> states(MultiEntityBayesianNetwork model) {
		Map<String, List<String>> all = new TreeMap<String, List<String>>();
		for (MFrag mFrag : model.getMFragList()) {
			for (ResidentNode node : mFrag.getResidentNodeList()) {
				List<String> states = new ArrayList<String>();
				for (StateLink link : node.getPossibleValueLinkList()) {
					if (!"absurd".equalsIgnoreCase(link.getState().getName())) {
						states.add(link.getState().getName());
					}
				}
				all.put(node.getName(), states);
			}
		}
		return all;
	}

	private MultiEntityBayesianNetwork keepsEveryState(MultiEntityBayesianNetwork model) throws Exception {
		io = UbfIO2.getInstance(); // as for each file that a new window opens
		Map<String, List<String>> own = states(model);
		for (int time = 1; time <= 2; time++) {
			File file = new File(folder.newFolder(), "My.ubf");
			io.save(file, model);
			model = (MultiEntityBayesianNetwork) io.load(file);
			assertEquals("save " + time, own, states(model));
			assertEquals("nothing to tell", "[]", io.getLoadWarnings().toString());
		}
		return model;
	}

	@Test
	public void bothNamesStayInBothOrders() throws Exception {
		keepsEveryState(model(new String[] {"High", "Other1"}, new String[] {"HIGH", "Other2"}));
		keepsEveryState(model(new String[] {"HIGH", "Other1"}, new String[] {"High", "Other2"}));
	}

	@Test
	public void threeSpellingsStay() throws Exception {
		keepsEveryState(model(new String[] {"low", "Other1"}, new String[] {"LOW", "a10k"}, new String[] {"A10K", "Low"}));
	}

	/** A state and an entity whose names differ only in case don't disturb each other either. */
	@Test
	public void aStateNamedLikeAnEntityStays() throws Exception {
		MultiEntityBayesianNetwork model = model(new String[] {"alfa", "Other1"}, new String[] {"ALFA", "Other2"});
		ObjectEntity type = model.getObjectEntityContainer().getObjectEntityByName("Starship");
		model.getObjectEntityContainer().addEntityInstance(type.addInstance("Alfa"));
		MultiEntityBayesianNetwork read = keepsEveryState(model);
		assertEquals("[Alfa (Starship)]", read.getObjectEntityContainer().getObjectEntityByName("Starship").getInstanceList().toString());
	}

	/** A state that the file names but doesn't have: the user reads which one, and of which node. */
	@Test
	public void aStateThatCannotBeReadIsNamed() throws Exception {
		File file = new File(folder.getRoot(), "Lost.ubf");
		io.save(file, model(new String[] {"High", "Other1"}, new String[] {"HIGH", "Other2"}));
		Path owl = new File(folder.getRoot(), "Lost.owl").toPath();
		String text = new String(Files.readAllBytes(owl), StandardCharsets.UTF_8);
		assertTrue(text, text.contains("#Other1</"));
		Files.write(owl, text.replace("#Other1</", "#Gone</").getBytes(StandardCharsets.UTF_8));
		MultiEntityBayesianNetwork read = (MultiEntityBayesianNetwork) io.load(file);
		assertEquals("[High]", states(read).get("Node0").toString());
		assertEquals(1, io.getLoadWarnings().size());
		LoadWarning warning = io.getLoadWarnings().get(0);
		assertEquals(ReadingWarnings.STATE_LOST, warning.getCode());
		assertTrue(warning.getMessage(), warning.getMessage().contains(" Gone ") && warning.getMessage().contains(" Node0 "));
	}

	/** The file of a decision model marks its utility node with "utility". That is no lost state, and another message explains the model. */
	@Test
	public void theMarkOfAUtilityNodeIsNoLostState() throws Exception {
		File example = new File("../unbbayes.prs.medg/release-examples/fisher/fisher.ubf");
		File file = new File(folder.getRoot(), "fisher.ubf");
		Files.copy(example.toPath(), file.toPath());
		String text = new String(Files.readAllBytes(new File(example.getParentFile(), "fisher.owl").toPath()), StandardCharsets.UTF_8);
		assertTrue(text.contains("pr-owl-decision.owl#utility</"));
		// without this import the test needs no network
		String alone = text.replace("<Import>http://www.pr-owl.org/pr-owl-decision.owl</Import>", "");
		Files.write(new File(folder.getRoot(), "fisher.owl").toPath(), alone.getBytes(StandardCharsets.UTF_8));
		io.load(file);
		List<String> codes = new ArrayList<String>();
		for (LoadWarning warning : io.getLoadWarnings()) {
			codes.add(warning.getCode());
		}
		assertEquals(Collections.singletonList(ReadingWarnings.DECISION_NODES), codes);
	}

	/** A state that the author named "utility" is a state like any other. */
	@Test
	public void aLostStateNamedUtilityIsNamed() {
		ReadingWarnings warnings = new ReadingWarnings();
		warnings.addLostState(new ResidentNode("Node0", new MFrag("Ship_MFrag", new MultiEntityBayesianNetwork("Ships"))), "http://www.example.org/My.owl#utility");
		assertEquals(1, warnings.getAll().size());
		assertEquals(ReadingWarnings.STATE_LOST, warnings.getAll().get(0).getCode());
	}
}
