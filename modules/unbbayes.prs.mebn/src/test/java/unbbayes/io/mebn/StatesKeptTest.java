package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.StateLink;

/** A node's states come back from a file with their "globally exclusive" mark and in the order of the file (#3293). */
public class StatesKeptTest {

	private static final File STAR_TREK = new File("../../examples/mebn/StarTrek/StarTrek.ubf");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static MultiEntityBayesianNetwork open(File file) throws Exception {
		return UbfIO.getInstance().loadMebn(file);
	}

	private File save(MultiEntityBayesianNetwork model, String name) throws Exception {
		File file = new File(folder.getRoot(), name);
		UbfIO.getInstance().saveMebn(file, model);
		return file;
	}

	/** @return the states in their order; one with the mark has a star */
	private static List<String> states(MultiEntityBayesianNetwork model, String node) {
		List<String> states = new ArrayList<String>();
		for (StateLink link : model.getDomainResidentNode(node).getPossibleValueLinkList()) {
			states.add(link.getState().getName() + (link.isGloballyExclusive() ? "*" : ""));
		}
		return states;
	}

	private static StateLink state(MultiEntityBayesianNetwork model, String node, String state) {
		for (StateLink link : model.getDomainResidentNode(node).getPossibleValueLinkList()) {
			if (link.getState().getName().equals(state)) {
				return link;
			}
		}
		throw new AssertionError(node + " has no state " + state);
	}

	/** The example's file names the node without a prefix; ours, like those of earlier versions, has "Domain_Res." before it. */
	@Test
	public void aBooleanStateKeepsItsMark() throws Exception {
		MultiEntityBayesianNetwork model = open(STAR_TREK);
		assertTrue(state(model, "IsOwnStarship", "true").isGloballyExclusive());
		File saved = save(model, "Marked.ubf");
		String owl = new String(Files.readAllBytes(new File(folder.getRoot(), "Marked.owl").toPath()), StandardCharsets.UTF_8);
		assertTrue("the prefix that earlier versions write", owl.contains("<isGloballyExclusive rdf:resource=\"#Domain_Res.IsOwnStarship\"/>"));
		MultiEntityBayesianNetwork again = open(saved);
		assertEquals(states(model, "IsOwnStarship"), states(again, "IsOwnStarship"));
		assertEquals("once more", states(model, "IsOwnStarship"), states(open(save(again, "Again.ubf")), "IsOwnStarship"));
	}

	/** Only the node that has the mark gets it back, although other nodes have the same state. */
	@Test
	public void categoricalAndEntityStatesKeepTheirMark() throws Exception {
		MultiEntityBayesianNetwork model = open(STAR_TREK);
		state(model, "StarshipClass", "WarBird").setGloballyExclusive(true);
		ResidentNode entityNode = null;
		for (ResidentNode node : model.getDomainResidentNodes()) {
			if (!node.getPossibleValueLinkList().isEmpty() && node.getPossibleValueLinkList().get(0).getState() instanceof ObjectEntity) {
				entityNode = node;
			}
		}
		assertTrue("StarTrek has a node whose states are an entity's", entityNode != null);
		entityNode.getPossibleValueLinkList().get(0).setGloballyExclusive(true);

		MultiEntityBayesianNetwork again = open(save(model, "Marked.ubf"));
		for (ResidentNode node : model.getDomainResidentNodes()) {
			assertEquals(node.getName(), states(model, node.getName()), states(again, node.getName()));
		}
	}

	@Test
	public void theStatesHaveTheOrderOfTheFile() throws Exception {
		MultiEntityBayesianNetwork model = open(STAR_TREK);
		List<StateLink> links = model.getDomainResidentNode("StarshipClass").getPossibleValueLinkList();
		List<String> names = new ArrayList<String>();
		for (StateLink link : links) {
			names.add(link.getState().getName());
		}
		Collections.sort(names);
		// orders that no single exchange, and no alphabetical list, gives
		for (int distance = 0; distance < names.size(); distance++) {
			List<String> order = new ArrayList<String>(names);
			Collections.reverse(order);
			Collections.rotate(order, distance);
			List<StateLink> sorted = new ArrayList<StateLink>();
			for (String name : order) {
				sorted.add(state(model, "StarshipClass", name));
			}
			links.clear();
			links.addAll(sorted);
			assertEquals(order, states(open(save(model, "Order" + distance + ".ubf")), "StarshipClass"));
		}
	}

	/** A line edited by hand can leave states out, or name one that the model doesn't have. */
	@Test
	public void statesThatTheLineLeavesOutComeLast() throws Exception {
		File saved = save(open(STAR_TREK), "Edited.ubf");
		String text = new String(Files.readAllBytes(saved.toPath()), StandardCharsets.UTF_8);
		int node = text.indexOf("Node=StarshipClass");
		int from = text.indexOf("PossibleValuesOrder=", node);
		int to = text.indexOf('\n', from);
		String edited = text.substring(0, from) + "PossibleValuesOrder=WarBird,9Lives,Cruiser" + text.substring(to);
		Files.write(saved.toPath(), edited.getBytes(StandardCharsets.UTF_8));
		MultiEntityBayesianNetwork model = open(saved);
		List<String> states = states(model, "StarshipClass");
		assertEquals(Arrays.asList("WarBird", "Cruiser"), states.subList(0, 2));
		assertEquals(6, states.size());
		assertEquals("the lines after it are read as before", states(open(STAR_TREK), "IsOwnStarship"), states(model, "IsOwnStarship"));
	}
}
