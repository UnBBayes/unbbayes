package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.resources.IoUbfResources;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * PR-OWL 2 in text mode keeps the order that the user gave the states, also when the model is saved and opened again and again, and says that it
 * can't keep the mark <i>Globally exclusive</i> (#3837).
 */
public class StatesKeptTextModeTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** Two nodes, with states in an order that isn't the alphabetical one, forwards or backwards. */
	private static MultiEntityBayesianNetwork model() throws Exception {
		MultiEntityBayesianNetwork model = new MultiEntityBayesianNetwork("Ships");
		ModelController edits = new ModelController(model);
		MFrag mFrag = new MFrag("Ship_MFrag", model);
		model.addDomainMFrag(mFrag);
		OrdinaryVariable ship = new OrdinaryVariable("s", model.getObjectEntityContainer().createObjectEntity("Starship").getType(), mFrag);
		mFrag.addOrdinaryVariable(ship);
		for (String name : new String[] {"DangerLevel", "Speed"}) {
			ResidentNode node = new ResidentNode(name, mFrag);
			mFrag.addResidentNode(node);
			node.addArgument(ship, true);
			for (String state : new String[] {"Low", "Medium", "High", "VeryHigh"}) {
				edits.addPossibleValue(node, name + state);
			}
			order(node, name.equals("Speed") ? new int[] {2, 0, 3, 1} : new int[] {1, 2, 0, 3});
		}
		return model;
	}

	private static void order(ResidentNode node, int[] places) {
		List<StateLink> links = new ArrayList<StateLink>(node.getPossibleValueLinkList());
		for (int i = 0; i < places.length; i++) {
			node.getPossibleValueLinkList().set(i, links.get(places[i]));
		}
	}

	private final UbfIO io = UbfIO2Simple.getInstance();

	/** In English, also if a test before this one in the same process chose another language. */
	@Before
	public void english() {
		io.setResource(new IoUbfResources());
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

	@Test
	public void theOrderOfTheStatesStays() throws Exception {
		MultiEntityBayesianNetwork model = model();
		Map<String, List<String>> own = states(model);
		assertEquals("[SpeedMedium, SpeedHigh, SpeedVeryHigh, SpeedLow]", own.get("Speed").toString()); // in the alphabet: High, Low, Medium, VeryHigh
		for (int time = 1; time <= 2; time++) {
			File file = new File(folder.newFolder(), "My.ubf");
			io.save(file, model);
			model = (MultiEntityBayesianNetwork) io.load(file);
			assertEquals("save " + time, own, states(model));
		}
	}

	/** Needs MEBN 1.27.0, whose UbfIO has the message; the plug-in is also built with older versions. */
	@Test
	public void theSaveSaysThatTheMarkIsNotKept() throws Exception {
		assumeTrue("this MEBN has no message", Arrays.stream(UbfIO.class.getDeclaredMethods()).anyMatch(m -> m.getName().equals("keepsGloballyExclusive")));
		MultiEntityBayesianNetwork model = model();
		List<String> told = new ArrayList<String>();
		model.setSaveNotices(told::add);
		File file = new File(folder.getRoot(), "Marks.ubf");
		mark(model, "Speed", "SpeedLow", true);
		io.save(file, model);
		String one = "This format can't keep the mark \"Globally exclusive\". The saved file doesn't have it for: SpeedLow of Speed.";
		assertEquals(Collections.singletonList(one), told);
		io.save(file, model);
		assertEquals("not at each save", Collections.singletonList(one), told);

		mark(model, "DangerLevel", "DangerLevelHigh", true);
		io.save(file, model);
		assertEquals("another state has it now", 2, told.size());
		assertTrue(told.get(1), told.get(1).contains("SpeedLow of Speed") && told.get(1).contains("DangerLevelHigh of DangerLevel"));

		mark(model, "DangerLevel", "DangerLevelHigh", false);
		mark(model, "Speed", "SpeedLow", false);
		io.save(file, model);
		assertEquals("nothing is lost", 2, told.size());
	}

	private static void mark(MultiEntityBayesianNetwork model, String node, String state, boolean on) {
		model.getDomainResidentNode(node).getPossibleValueLinkList().stream().filter(link -> state.equals(link.getState().getName())).findFirst()
				.get().setGloballyExclusive(on);
	}
}
