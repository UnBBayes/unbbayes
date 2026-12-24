package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;

/** What counts as an unsaved change of a network (#2908). No display needed. */
public class NetworkContentTest {

	private static final Collection<INode> NO_HELPERS = Collections.emptyList();

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private interface Change {
		void on(ProbabilisticNetwork net) throws Exception;
	}

	private static ProbabilisticNetwork asia() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File(NetworkContentTest.class.getResource("/testCases/asia.net").toURI()));
		for (Node node : net.getNodes()) { // some have none in that file, and the NET reader moves nodes at 0 or less
			node.setPosition(node.getPosition().getX() + 50, node.getPosition().getY() + 50);
		}
		return net;
	}

	private static NetworkContent of(SingleEntityNetwork net) {
		return NetworkContent.of(net, NO_HELPERS);
	}

	private static BaseIO reader(File file) {
		String name = file.getName();
		return name.endsWith(".dne") ? new DneIO() : name.endsWith(".xml") ? new XMLBIFIO() : new CountCompatibleNetIO();
	}

	static List<File> examples() throws Exception {
		try (Stream<java.nio.file.Path> files = Files.walk(Paths.get("examples/bn"))) {
			return files.map(java.nio.file.Path::toFile).filter(f -> f.getName().matches(".*\\.(net|xml|dne)")).sorted()
					.collect(Collectors.toList());
		}
	}

	private static Map<String, Change> changes() {
		Map<String, Change> ret = new LinkedHashMap<String, Change>();
		ret.put("a probability", net -> table(net).setValue(0, 0.123f)); // its column no longer adds up to 1: a reader rescales it
		ret.put("a state's name", net -> net.getNodeAt(0).setStateAt("other", 0));
		ret.put("a new state", net -> net.getNodeAt(0).appendState("third"));
		ret.put("a node's name", net -> net.getNodeAt(0).setName("renamed"));
		ret.put("a node's description", net -> net.getNodeAt(0).setDescription("described"));
		ret.put("a node's position", net -> net.getNodeAt(0).setPosition(1, 2));
		ret.put("a node's colour", net -> net.getNodeAt(0).setColor(Color.MAGENTA));
		ret.put("a node's explanation", net -> {
			net.getNodeAt(0).setInformationType(Node.EXPLANATION_TYPE);
			net.getNodeAt(0).setExplanationDescription("because");
		});
		ret.put("an added node", net -> {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("added");
			node.setPosition(70, 80);
			node.appendState("a");
			PotentialTable table = (PotentialTable) node.getProbabilityFunction();
			table.addVariable(node);
			table.setValue(0, 1);
			net.addNode(node);
		});
		ret.put("a removed edge", net -> net.removeEdge(net.getEdges().get(0)));
		ret.put("the network's name", net -> net.setName("other"));
		return ret;
	}

	private static PotentialTable table(ProbabilisticNetwork net) {
		return (PotentialTable) ((ProbabilisticNode) net.getNodeAt(0)).getProbabilityFunction();
	}

	@Test
	public void everyChangeIsSeen() throws Exception {
		for (Map.Entry<String, Change> change : changes().entrySet()) {
			ProbabilisticNetwork net = asia();
			NetworkContent before = of(net);
			change.getValue().on(net);
			assertTrue(change.getKey(), !before.equals(of(net)));
		}
	}

	/** The comparison is of content, not a flag: what is changed and changed back is unchanged. */
	@Test
	public void changingBackIsNoChange() throws Exception {
		ProbabilisticNetwork net = asia();
		NetworkContent before = of(net);
		float old = table(net).getValue(0);
		table(net).setValue(0, 0.5f);
		table(net).setValue(0, old);
		assertEquals(Collections.emptySet(), before.differences(of(net)));
	}

	/** Compiling, evidence, uncertain evidence and beliefs are not in a file, so they are no change; for every example. */
	@Test
	public void compilingAndEvidenceAreNoChange() throws Exception {
		int compiled = 0;
		for (File file : examples()) {
			SingleEntityNetwork loaded = (SingleEntityNetwork) reader(file).load(file);
			if (!(loaded instanceof ProbabilisticNetwork) || file.getName().equals("CN.xml")) { // CN: continuous nodes
				continue;
			}
			ProbabilisticNetwork net = (ProbabilisticNetwork) loaded;
			NetworkContent opened = of(net);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			Set<String> differences = opened.differences(of(net));
			if (!file.getName().startsWith("car_buyer")) { // its table is written with 5 digits: compiling rescales it
				assertEquals(file + " compiled", Collections.emptySet(), differences);
			}
			NetworkContent before = of(net);
			TreeVariable node = null;
			for (Node candidate : net.getNodes()) {
				node = candidate instanceof ProbabilisticNode ? (TreeVariable) candidate : node;
			}
			node.addFinding(0);
			algorithm.propagate();
			assertEquals(file + " evidence", before, of(net));
			algorithm.reset();
			float[] likelihood = new float[node.getStatesSize()];
			Arrays.fill(likelihood, 0.5f);
			likelihood[0] = 0.7f;
			node.addLikeliHood(likelihood);
			algorithm.propagate();
			assertEquals(file + " uncertain evidence", Collections.emptySet(), before.differences(
					NetworkContent.of(net, algorithm.getVirtualNodesToCliquesAndSeparatorsMap().keySet())));
			compiled++;
		}
		assertTrue("checked only " + compiled, compiled > 50);
	}

	/** Each change that NET and XML-BIF write is kept by both: nothing is reported as lost, so closing does not ask. */
	@Test
	public void theFormatsKeepTheChanges() throws Exception {
		for (String extension : new String[] { ".net", ".xml" }) {
			for (Map.Entry<String, Change> change : changes().entrySet()) {
				ProbabilisticNetwork net = asia();
				NetworkContent before = of(net);
				change.getValue().on(net);
				File file = folder.newFile("kept" + System.nanoTime() + extension);
				reader(file).save(file, net);
				NetworkContent reopened = of((SingleEntityNetwork) reader(file).load(file));
				assertEquals(extension + ", " + change.getKey(), Collections.emptySet(), of(net).lost(before, reopened));
			}
		}
	}

	/** The NET format has one size for all nodes: a node's own size is lost, stays a change, and is no change once back. */
	@Test
	public void whatAFormatCannotKeepStaysAChange() throws Exception {
		ProbabilisticNetwork net = asia();
		NetworkContent before = of(net);
		String name = net.getNodeAt(0).getName();
		int width = net.getNodeAt(0).getWidth();
		int height = net.getNodeAt(0).getHeight();
		net.getNodeAt(0).setSize(width + 50, height + 20);
		table(net).setValue(0, 0.123f);
		File file = folder.newFile("size.net");
		reader(file).save(file, net);
		NetworkContent saved = of(net);
		Set<String> lost = saved.lost(before, of((SingleEntityNetwork) reader(file).load(file)));
		assertEquals(new TreeSet<String>(Arrays.asList("node/" + name + "/size")), lost);

		NetworkContent compareWith = saved.withPartsOf(before, lost);
		assertEquals("only the size is unsaved", lost, of(net).differences(compareWith));
		net.getNodeAt(0).setSize(width, height);
		assertEquals("size taken back", Collections.emptySet(), of(net).differences(compareWith));
	}

	/** The limit is 0.1 s added to opening or closing (#2908); it takes under a millisecond, so this has a wide margin. */
	@Test
	public void isQuickOnTheLargestExample() throws Exception {
		SingleEntityNetwork net = (SingleEntityNetwork) new NetIO().load(new File("examples/bn/net/Pathfinder.net"));
		List<Long> times = new ArrayList<Long>();
		for (int i = 0; i < 5; i++) {
			long start = System.nanoTime();
			of(net);
			times.add((System.nanoTime() - start) / 1000000);
		}
		assertTrue("milliseconds: " + times, Collections.min(times) < 100);
	}
}
