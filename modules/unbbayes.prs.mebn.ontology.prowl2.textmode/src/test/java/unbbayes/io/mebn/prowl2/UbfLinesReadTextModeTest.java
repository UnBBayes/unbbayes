package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.rules.Timeout;

import unbbayes.io.mebn.PrOwlIO;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * The text mode's reader of .ubf files stops at the end of the file, also inside a line, reads names that start with a digit, and gives
 * the states the order of the file (#3502).
 */
public class UbfLinesReadTextModeTest {

	private static final File STAR_TREK = new File("../../examples/mebn/StarTrek/StarTrek.ubf");

	@ClassRule
	public static final TemporaryFolder FOLDER = new TemporaryFolder();

	/** A loop that never ends fails here instead of stopping the whole Build. */
	@Rule
	public Timeout limit = new Timeout(60, TimeUnit.SECONDS);

	private static File saved;
	private static String text;

	@BeforeClass
	public static void save() throws Exception {
		saved = new File(FOLDER.getRoot(), "My.ubf");
		UbfIO2Simple.getInstance().saveMebn(saved, starTrek());
		text = read(saved);
	}

	private static MultiEntityBayesianNetwork starTrek() throws Exception {
		return UbfIO.getInstance().loadMebn(STAR_TREK);
	}

	private static String read(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
	}

	/** Opens a .ubf file with this text, beside the saved .owl. */
	private static MultiEntityBayesianNetwork open(UbfIO io, String ubf) throws IOException {
		File file = new File(FOLDER.getRoot(), "Changed.ubf");
		Files.write(file.toPath(), ubf.getBytes(StandardCharsets.ISO_8859_1));
		return io.loadMebn(file);
	}

	/** @return a reader that takes this model for the content of any .owl file, because reading one takes long */
	private static UbfIO withModel(MultiEntityBayesianNetwork model) {
		UbfIO2Simple io = (UbfIO2Simple) UbfIO2Simple.getInstance();
		io.setProwlIO(new PrOwlIO() {
			@Override
			public MultiEntityBayesianNetwork loadMebn(File file) {
				return model;
			}
		});
		return io;
	}

	@Test
	public void aFileWithoutItsLastLineBreakIsTheSameModel() throws Exception {
		String without = text.replaceAll("\\s+$", "");
		assertTrue("the last line has the steps", without.endsWith("=T0,T1,T2,T3"));
		String opened = describe(open(UbfIO2Simple.getInstance(), without));
		assertEquals(describe(open(UbfIO2Simple.getInstance(), text)), opened);
		assertTrue(opened, opened.contains("TimeStep T0<null T1<T0 T2<T1 T3<T2"));
	}

	/** The first line of each kind, cut after its word, after the sign, inside the value and before the line break. */
	@Test
	public void aFileThatEndsInsideAnyLineOpensOrFails() throws Exception {
		Set<String> words = new LinkedHashSet<String>();
		Set<Integer> cuts = new TreeSet<Integer>();
		cuts.add(0);
		int at = 0;
		for (String line : text.split("(?<=\n)")) {
			int sign = line.indexOf('=');
			if (sign > 0 && words.add(line.substring(0, sign))) {
				int end = line.replaceAll("[\r\n]+$", "").length();
				cuts.addAll(Arrays.asList(at + sign, at + sign + 1, at + (sign + 1 + end) / 2, at + end));
			}
			at += line.length();
		}
		assertTrue("kinds of lines: " + words, words.contains("Color") && words.contains("Instances") && words.contains("NextEntity"));
		UbfIO io = withModel(starTrek());
		int opened = 0;
		for (int cut : cuts) {
			try {
				assertNotNull(open(io, text.substring(0, cut)));
				opened++;
			} catch (IOException e) {
				assertNotNull("cut at " + cut, e.getMessage());
			}
		}
		assertTrue(opened + " of " + cuts.size(), opened > cuts.size() / 2);
	}

	/** Older editors took such names (#3243). Each kind of name is in the .owl and the .ubf. */
	@Test
	public void namesThatStartWithADigitOpenAgain() throws Exception {
		MultiEntityBayesianNetwork model = starTrek();
		model.setName("1Voyager");
		model.getMFragByName("Starship_MFrag").setName("1Zone_MFrag"); // there is a Zone_MFrag, too
		model.getDomainResidentNode("StarshipClass").setName("1abc");
		model.getDomainResidentNode("StarshipZone").getOrdinaryVariableList().get(0).setName("2st");
		model.getObjectEntityContainer().renameEntity(model.getObjectEntityContainer().getObjectEntityByName("TimeStep"), "3Step");
		for (MFrag mfrag : model.getMFragList()) { // setName leaves the labels as they were
			mfrag.getOrdinaryVariableList().forEach(OrdinaryVariable::updateLabel);
			mfrag.getResidentNodeList().forEach(ResidentNode::updateLabel);
			mfrag.getInputNodeList().forEach(InputNode::updateLabel);
			mfrag.getContextNodeList().forEach(ContextNode::updateLabel);
		}
		File file = new File(FOLDER.getRoot(), "Digits.ubf");
		UbfIO2Simple.getInstance().saveMebn(file, model);
		assertEquals(withoutBuiltIns(describe(model)), withoutBuiltIns(describe(UbfIO2Simple.getInstance().loadMebn(file))));
	}

	/** The file names an MFrag and a node that the .owl doesn't have: the rest of the model has its places. */
	@Test
	public void whatTheOwlDoesNotHaveIsSkipped() throws Exception {
		String lines = "\nNode=Gone\nType=DomainResidentNode\nPosition=1.0,2.0\nSize=300,400\nColor=-1\nPossibleValuesOrder=a,b\n\n";
		int node = text.indexOf("Node=");
		int mFrag = text.indexOf("MFrag=", text.indexOf("\nMFrag=") + 7);
		String changed = text.substring(0, node) + lines.trim() + "\n\n" + text.substring(node, mFrag) + "MFrag=GoneToo\nNextOrdinaryVar=9\n"
				+ lines + text.substring(mFrag);
		assertEquals(describe(open(withModel(starTrek()), text)), describe(open(withModel(starTrek()), changed)));
	}

	/** In every order: an exchange that asks for a state's place in the alphabet moved the wrong ones (#3293). */
	@Test
	public void theStatesHaveTheOrderOfTheFile() throws Exception {
		MultiEntityBayesianNetwork model = starTrek();
		List<String> names = states(model);
		Collections.sort(names);
		Collections.reverse(names);
		int from = text.indexOf("PossibleValuesOrder=", text.indexOf("Node=StarshipClass")) + "PossibleValuesOrder=".length();
		int to = from + text.substring(from).replaceAll("(?s)[\r\n].*", "").length();
		for (int distance = 0; distance < names.size(); distance++) {
			Collections.rotate(names, 1);
			String changed = text.substring(0, from) + String.join(",", names) + text.substring(to);
			assertEquals(names, states(open(withModel(model), changed)));
		}
	}

	private static List<String> states(MultiEntityBayesianNetwork model) {
		List<String> states = new ArrayList<String>();
		for (StateLink link : model.getDomainResidentNode("StarshipClass").getPossibleValueLinkList()) {
			states.add(link.getState().getName());
		}
		return states;
	}

	/** PR-OWL 2 has its own spelling and place for the state absurd, and an entity Thing above the others. */
	private static String withoutBuiltIns(String description) {
		return description.replaceAll("(?i)absurd, |, absurd", "").replaceAll("\n(Thing|ObjectEntity)[^\n]*", "");
	}

	/** The names, places and states of a model, and the order of its entities' instances. */
	private static String describe(MultiEntityBayesianNetwork mebn) {
		StringBuilder text = new StringBuilder(mebn.getName());
		for (MFrag mfrag : mebn.getMFragList()) {
			text.append("\nMFrag ").append(mfrag.getName()).append(' ').append(mfrag.getOrdinaryVariableNum());
			TreeSet<String> nodes = new TreeSet<String>();
			for (Node node : mfrag.getNodes()) {
				nodes.add("\n " + node.getName() + " " + node.getLabel() + " " + node.getPosition() + " " + node.getColor()
						+ (node instanceof ResidentNode ? ((ResidentNode) node).getPossibleValueLinkList() : ""));
			}
			text.append(nodes);
		}
		TreeSet<String> entities = new TreeSet<String>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			TreeSet<String> instances = new TreeSet<String>();
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				ObjectEntityInstance before = instance instanceof ObjectEntityInstanceOrdereable
						? ((ObjectEntityInstanceOrdereable) instance).getPrev() : null;
				instances.add(instance.getName() + "<" + (before == null ? null : before.getName()));
			}
			entities.add("\n" + entity.getName() + " " + String.join(" ", instances));
		}
		return text.append(entities).toString();
	}
}
