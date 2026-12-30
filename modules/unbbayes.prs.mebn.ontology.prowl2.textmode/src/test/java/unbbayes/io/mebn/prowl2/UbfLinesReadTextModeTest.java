package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Proxy;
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

import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.io.mebn.prowl2.owlapi.ReadingNotes;
import unbbayes.io.mebn.PrOwlIO;
import unbbayes.io.mebn.UbfIO;
import unbbayes.io.LoadWarning;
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
	/** The same as an earlier version wrote it, without the two lines about the end (#3817). */
	private static String older;

	@BeforeClass
	public static void save() throws Exception {
		saved = new File(FOLDER.getRoot(), "My.ubf");
		UbfIO2Simple.getInstance().saveMebn(saved, starTrek());
		text = read(saved);
		older = withoutEndLines(text);
	}

	private static String withoutEndLines(String ubf) {
		String without = ubf.replaceFirst("% This file is complete only if it has the line: % End of file\\R", "").replaceFirst("\\R% End of file\\R$", "");
		assertEquals("both lines are there", ubf.split("\\R").length - 3, without.split("\\R").length);
		return without;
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
		return withModel(model, (UbfIO) UbfIO2Simple.getInstance());
	}

	private static UbfIO withModel(MultiEntityBayesianNetwork model, UbfIO io) {
		io.setProwlIO(new PrOwlIO() {
			@Override
			public MultiEntityBayesianNetwork loadMebn(File file) {
				return model;
			}
		});
		return io;
	}

	/** Opening the file as a window does keeps what the reader says for the page of the model (#4794). */
	@Test
	public void theNewEditorsPageSaysWhatTheReaderLeftOut() throws Exception {
		File file = new File(FOLDER.getRoot(), "Changed.ubf");
		Files.write(file.toPath(), text.substring(0, text.length() / 2).getBytes(StandardCharsets.ISO_8859_1));
		MultiEntityBayesianNetwork model = (MultiEntityBayesianNetwork) withModel(starTrek()).load(file);
		EditorContext editor = (EditorContext) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] {EditorContext.class}, (proxy, method, args) -> model);
		assertTrue(new ReadingNotes().notes(editor).toString(), new ReadingNotes().notes(editor).size() > 0);
	}

	@Test
	public void aFileWithoutItsLastLineBreakIsTheSameModel() throws Exception {
		String without = text.replaceAll("\\s+$", "");
		assertTrue("the last line", without.endsWith("% End of file"));
		assertTrue("the last line has the steps", older.trim().endsWith("=T0,T1,T2,T3"));
		String opened = describe(open(UbfIO2Simple.getInstance(), without));
		assertEquals(describe(open(UbfIO2Simple.getInstance(), text)), opened);
		assertEquals(opened, describe(open(UbfIO2Simple.getInstance(), older.trim())));
		assertTrue(opened, opened.contains("TimeStep T0<null T1<T0 T2<T1 T3<T2"));
	}

	/** The first line of each kind, cut after its word, after the sign, inside the value and before the line break. */
	@Test
	public void aFileThatEndsInsideAnyLineOpensOrFails() throws Exception {
		Set<String> words = new LinkedHashSet<String>();
		Set<Integer> cuts = new TreeSet<Integer>();
		cuts.addAll(Arrays.asList(0, text.trim().length()));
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
				MultiEntityBayesianNetwork model = open(io, text.substring(0, cut));
				assertEquals("cut at " + cut, "[T0, T1, T2, T3]", steps(model).toString());
				assertEquals("cut at " + cut, cut >= text.trim().length(), io.getLoadWarnings().isEmpty());
				opened++;
			} catch (IOException e) {
				assertNotNull("cut at " + cut, e.getMessage());
			}
		}
		assertTrue(opened + " of " + cuts.size(), opened > cuts.size() / 2);
	}

	/** The steps that a cut file doesn't name stay in the model, and the user hears it: saving the model used to lose them. */
	@Test
	public void aCutInTheLastPartKeepsEveryStepAndSaysSo() throws Exception {
		String[][] ends = { // the end of the file, the steps in order, the warnings
				{ "ObjEntity=TimeStep", "T0", "UbfIncomplete UbfOrderIncomplete" },
				{ "ObjEntity=TimeStep\nInst", "T0", "UbfIncomplete UbfOrderIncomplete" },
				{ "ObjEntity=TimeStep\nInstances=", "T0", "UbfOrderIncomplete" },
				{ "ObjEntity=TimeStep\nInstances=T0,T1", "T0 T1", "UbfOrderIncomplete" },
				{ "ObjEntity=TimeStep\nInstances=T0,T1,T2,T", "T0 T1 T2", "UbfOrderIncomplete" },
				{ "ObjEntity=TimeStep\nInstances=T0,T1,T2,T3", "T0 T1 T2 T3", "" } };
		for (int i = 0; i < 2 * ends.length; i++) {
			String[] end = ends[i / 2];
			String file = i % 2 == 0 ? text : older;
			MultiEntityBayesianNetwork model = starTrek();
			UbfIO io = withModel(model);
			open(io, file.substring(0, file.indexOf("ObjEntity=TimeStep")) + end[0]);
			assertEquals(end[0], "[T0, T1, T2, T3]", steps(model).toString());
			assertEquals(end[0], end[1], inOrder(model));
			StringBuilder codes = new StringBuilder();
			for (LoadWarning warning : io.getLoadWarnings()) {
				codes.append(' ').append(warning.getCode());
			}
			// without its end line, a file that announces it is incomplete, even after the complete line of an entity (#3817)
			String expected = file == older || end[2].startsWith("UbfIncomplete") ? end[2] : ("UbfIncomplete " + end[2]).trim();
			assertEquals(end[0], expected, codes.toString().trim());
		}
	}

	/** Both warnings name what is concerned, and a last name that can be a part of a longer one gets no place. */
	@Test
	public void theWarningsNameTheFilesAndTheSteps() throws Exception {
		MultiEntityBayesianNetwork model = starTrek();
		ObjectEntity type = model.getObjectEntityContainer().getObjectEntityByName("TimeStep");
		for (int i = 4; i <= 15; i++) {
			model.getObjectEntityContainer().addEntityInstance(type.addInstance("T" + i));
		}
		UbfIO io = withModel(model);
		String start = older.substring(0, older.indexOf("Instances=", older.indexOf("ObjEntity=TimeStep")));
		open(io, start + "Instances=T0,T1");
		assertEquals("T1 has no place", "T0", inOrder(model));
		String message = io.getLoadWarnings().get(0).getMessage();
		assertTrue(message, message.contains("TimeStep") && message.contains("T1, T10, T11, T12, T13, T14, T15, T2, T3, T4, T5 and 4 more"));
		open(io, text.substring(0, text.indexOf("MFrag=")));
		message = io.getLoadWarnings().get(0).getMessage();
		assertTrue(message, message.contains("Changed.ubf is incomplete") && message.contains("My.owl"));
		assertEquals(16, steps(model).size());
	}

	/**
	 * MEBN writes and looks for the same two lines, character by character. Its files have another version, which decides who reads
	 * them, so each reader gets the other's file with its own version.
	 */
	@Test
	public void mebnAndThisReaderAgreeAboutTheEnd() throws Exception {
		File saved = new File(FOLDER.getRoot(), "Mebn.ubf");
		UbfIO.getInstance().saveMebn(saved, starTrek());
		String mebns = read(saved);
		withoutEndLines(mebns); // both lines are there
		String mebnVersion = "Version=" + UbfIO.ubfVersion;
		assertTrue(mebns.contains(mebnVersion) && text.contains("Version=2.0"));

		UbfIO io = withModel(starTrek());
		String asOurs = mebns.replace(mebnVersion, "Version=2.0");
		open(io, asOurs);
		assertEquals("[]", io.getLoadWarnings().toString());
		open(io, withoutLastLine(asOurs));
		assertEquals("UbfIncomplete", io.getLoadWarnings().get(0).getCode());

		assertNoticeOnlyWhenCut(withModel(starTrek(), (UbfIO) UbfIO.getInstance()), text.replace("Version=2.0", mebnVersion));
		assertNoticeOnlyWhenCut(withModel(starTrek(), (UbfIO) UbfIO.getInstance()), mebns);
		assertNoticeOnlyWhenCut((UbfIO) UbfIO2Simple.getInstance(), mebns); // it hands the file to MEBN's reader, with MEBN's .owl
	}

	/** MEBN's reader puts its notices into the model. */
	private static void assertNoticeOnlyWhenCut(UbfIO reader, String file) throws IOException {
		assertEquals("[]", open(reader, file).getOpeningNotices().toString());
		String notices = open(reader, withoutLastLine(file)).getOpeningNotices().toString();
		assertTrue(notices, notices.contains("Changed.ubf"));
	}

	private static String withoutLastLine(String ubf) {
		return ubf.substring(0, ubf.lastIndexOf("% End of file"));
	}

	private static Set<String> steps(MultiEntityBayesianNetwork model) {
		Set<String> steps = new TreeSet<String>();
		for (ObjectEntityInstance step : model.getObjectEntityContainer().getObjectEntityByName("TimeStep").getInstanceList()) {
			steps.add(step.getName());
			assertTrue("the container has it too", model.getObjectEntityContainer().getListEntityInstances().contains(step));
		}
		return steps;
	}

	/** @return the steps that are linked to T0, from there on */
	private static String inOrder(MultiEntityBayesianNetwork model) {
		StringBuilder names = new StringBuilder();
		for (ObjectEntityInstance step : model.getObjectEntityContainer().getObjectEntityByName("TimeStep").getInstanceList()) {
			if (step.getName().equals("T0")) {
				ObjectEntityInstanceOrdereable next = (ObjectEntityInstanceOrdereable) step;
				for (; next != null; next = next.getProc()) {
					names.append(' ').append(next.getName());
				}
			}
		}
		return names.toString().trim();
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
