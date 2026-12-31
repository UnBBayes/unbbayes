package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.gui.Theme;
import unbbayes.prs.Node;
import unbbayes.gui.ViewSwitch;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.util.PercentText;
import unbbayes.util.ResourceController;

/**
 * Follows <i>Your first model in the new MEBN editor</i> (docs/tutorials/mebn-editor.md and docs/pt/mebn-editor.md) with the
 * editor's own tools: from an empty model to the answer 64 %. The two scripts it types are read from the page.
 * <p>
 * Its last section loads evidence of the Star Trek example from the list, and asks.
 * <p>
 * With {@code -Dtutorial.pictures=<folder>} it also paints the page's pictures there, in light and dark, with
 * {@code printAll}.
 */
public class MebnEditorTutorialTest {

	/** The names a reader types, in one language. */
	private static final class Page {
		final String file, folder, mfrag, type, flu, fever;
		final Locale locale;

		Page(String file, String folder, Locale locale, String mfrag, String type, String flu, String fever) {
			this.file = file;
			this.folder = folder;
			this.locale = locale;
			this.mfrag = mfrag;
			this.type = type;
			this.flu = flu;
			this.fever = fever;
		}

		/** @return a probability of the answer as this language writes it, with one decimal */
		String written(double probability) {
			return String.format(locale, "%.1f%%", probability * 100);
		}
	}

	private static final Page ENGLISH = new Page("tutorials/mebn-editor.md", "", Locale.ENGLISH, "Flu", "Patient", "HasFlu", "Fever");
	private static final Page PORTUGUESE = new Page("pt/mebn-editor.md", "-pt", new Locale("pt", "BR"), "Gripe", "Paciente",
			"TemGripe", "Febre");

	private final Locale before = Locale.getDefault();
	/** The program's own language, which it keeps from its first use: each page sets it, or the second one gets the first's. */
	private final Locale programs = ResourceController.newInstance().getDefaultLocale();
	private final String theme = System.getProperty(Theme.PROPERTY);
	/** The look of the tests that run after this one in the same process: the page's theme must not stay. */
	private final LookAndFeel look = UIManager.getLookAndFeel();
	private MEBNEditorWindow window;
	private MEBNEditor editor;
	private JFrame frame;

	@Before
	public void needsADisplay() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

	@After
	public void close() throws Exception {
		Locale.setDefault(before);
		ResourceController.newInstance().setDefaultLocale(programs);
		if (theme == null) {
			System.clearProperty(Theme.PROPERTY);
		} else {
			System.setProperty(Theme.PROPERTY, theme);
		}
		if (window != null) {
			on(() -> {
				frame.dispose();
				window.dispose();
				UIManager.setLookAndFeel(look);
				return null;
			});
		}
	}

	@Test
	public void theEnglishPageGivesTheAnswerItSays() throws Exception {
		follow(ENGLISH, "light");
		if (System.getProperty("tutorial.pictures") != null) {
			close();
			follow(ENGLISH, "dark");
		}
	}

	@Test
	public void thePortuguesePageGivesTheAnswerItSays() throws Exception {
		follow(PORTUGUESE, "light");
		if (System.getProperty("tutorial.pictures") != null) {
			close();
			follow(PORTUGUESE, "dark");
		}
	}

	/** The page's pictures of a larger model, since its own has one MFrag. */
	@Test
	public void theFullMTheoryOfStarTrekIsPainted() throws Exception {
		Assume.assumeNotNull(System.getProperty("tutorial.pictures"));
		for (String look : new String[] {"light", "dark"}) {
			Locale.setDefault(Locale.ENGLISH);
			ResourceController.newInstance().setDefaultLocale(Locale.ENGLISH);
			System.setProperty(Theme.PROPERTY, look);
			MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
			on(() -> {
				Theme.installAtStartup();
				window = new MEBNEditorWindow(starTrek);
				editor = window.getEditor();
				frame = new JFrame();
				frame.setFocusableWindowState(false);
				frame.add(editor);
				frame.setSize(1280, 820);
				frame.setVisible(true);
				return null;
			});
			press("viewMap");
			on(() -> {
				((ViewSwitch) find(editor, "mapKind")).setSelectedIndex(1);
				return null;
			});
			picture(ENGLISH, look, "6-star-trek");
			menuPicture(look, "7-star-trek-show");
			close();
		}
	}

	/** The Star Trek example's sets of evidence, as <i>Open example…</i> gives them to the window, in the order of examples.json. */
	private static final String[][] SETS = {
			{"KnowledgeBase_Situation1", "Four starships around ours", "Quatro naves ao redor da nossa",
					"Two are cloaked. Sensors report on three.", "Duas camufladas, três com relatórios."},
			{"KnowledgeBase_Simple_HP_ST4_T1", "One starship, distance unknown", "Uma nave, distância desconhecida",
					"ST4 and a friendly ship are in our zone.", "ST4 e uma nave amiga estão na nossa zona."},
			{"KnowledgeBase_Simple_HP_ST1_T1", "One starship at phaser range", "Uma nave ao alcance do phaser",
					"ST1 is in our zone, with no friendly ship.", "ST1 na nossa zona, sem nave amiga."}};

	@Test
	public void theEnglishPagesEvidenceFromTheListGivesTheAnswerItSays() throws Exception {
		fromTheList(ENGLISH, "light");
		if (System.getProperty("tutorial.pictures") != null) {
			close();
			fromTheList(ENGLISH, "dark");
		}
	}

	@Test
	public void thePortuguesePagesEvidenceFromTheListGivesTheAnswerItSays() throws Exception {
		fromTheList(PORTUGUESE, "light");
		if (System.getProperty("tutorial.pictures") != null) {
			close();
			fromTheList(PORTUGUESE, "dark");
		}
	}

	/** Section 8: loads a set of the Star Trek example from the <i>Knowledge base</i> menu and asks HarmPotential(ST4, T1). */
	private void fromTheList(Page page, String look) throws Exception {
		boolean portuguese = page == PORTUGUESE;
		String name = SETS[1][portuguese ? 2 : 1]; // the one the page loads
		String text = new String(Files.readAllBytes(new File("../../docs/" + page.file).toPath()), StandardCharsets.UTF_8);
		assertTrue("the page names the set", text.contains(name));
		String examples = new String(Files.readAllBytes(new File("examples/examples.json").toPath()), StandardCharsets.UTF_8);
		for (String[] set : SETS) {
			assertTrue("the example has this set", examples.contains(set[0]) && examples.contains(set[portuguese ? 2 : 1]));
		}
		Locale.setDefault(page.locale);
		ResourceController.newInstance().setDefaultLocale(page.locale);
		System.setProperty(Theme.PROPERTY, look);
		MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		on(() -> {
			Theme.installAtStartup();
			window = new MEBNEditorWindow(starTrek);
			editor = window.getEditor();
			List<KnowledgeBaseMenu.ExampleSet> sets = new ArrayList<>();
			for (String[] set : SETS) {
				sets.add(new KnowledgeBaseMenu.ExampleSet(new File("examples/mebn/StarTrek/" + set[0] + ".plm"),
						set[portuguese ? 2 : 1], set[portuguese ? 4 : 3]));
			}
			editor.getKnowledgeBase().setExampleSets(sets);
			frame = new JFrame();
			frame.setFocusableWindowState(false);
			frame.add(editor);
			frame.setSize(1280, 820);
			frame.setVisible(true);
			return null;
		});
		evidenceMenuPicture(page, look, "8-evidence-list");
		on(() -> {
			Component item = find(editor.knowledgeBaseMenu(), "exampleEvidence1");
			assertNotNull("the set in the menu", item);
			((AbstractButton) item).doClick(0);
			return null;
		});
		on(() -> {
			editor.openAsk();
			editor.getQueryPanel().setQuestion(starTrek.getDomainResidentNode("HarmPotential"), Arrays.asList("ST4", "T1"));
			editor.getQueryPanel().askNow();
			return null;
		});
		long end = System.nanoTime() + 60_000_000_000L;
		while (on(() -> QueryRun.getCurrent() != null || editor.getBeliefs().getAnswer() == null)) {
			assertTrue("no answer about HarmPotential(ST4, T1)", System.nanoTime() < end);
			Thread.sleep(20);
		}
		on(() -> {
			Answer answer = editor.getBeliefs().getAnswer();
			TreeVariable node = (TreeVariable) answer.getAsked();
			int yes = 0;
			while (!"true".equalsIgnoreCase(node.getStateAt(yes))) {
				yes++;
			}
			assertEquals(0.595, answer.beliefIn(node, yes), 0.0005);
			assertEquals("written as the page writes it", page.written(0.595),
					new PercentText(1, page.locale).format(answer.beliefIn(node, yes)));
			return null;
		});
		picture(page, look, "9-star-trek-answer");
	}

	/** The editor with the <i>Knowledge base</i> menu open at the top right, where its button is. */
	private void evidenceMenuPicture(Page page, String look, String name) throws Exception {
		String folder = System.getProperty("tutorial.pictures");
		if (folder == null) {
			return;
		}
		on(() -> {
			layOut(editor);
			layOut(editor);
			BufferedImage image = new BufferedImage(editor.getWidth(), editor.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			editor.printAll(g);
			JPopupMenu menu = editor.knowledgeBaseMenu();
			menu.setSize(menu.getPreferredSize());
			layOut(menu);
			g.translate(editor.getWidth() - menu.getWidth() - 8, 44);
			menu.printAll(g);
			g.dispose();
			File to = new File(folder, look + page.folder + "/" + name + ".png");
			to.getParentFile().mkdirs();
			ImageIO.write(image, "png", to);
			return null;
		});
	}

	/** The editor with the menu <i>Show</i> open below its button. */
	private void menuPicture(String look, String name) throws Exception {
		on(() -> {
			layOut(editor);
			layOut(editor);
			BufferedImage image = new BufferedImage(editor.getWidth(), editor.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			editor.printAll(g);
			Component button = find(editor, "mapShow");
			MapView view = (MapView) SwingUtilities.getAncestorOfClass(MapView.class, button);
			JPopupMenu menu = view.showMenu();
			menu.setSize(menu.getPreferredSize());
			layOut(menu);
			java.awt.Point at = SwingUtilities.convertPoint(button, 0, button.getHeight(), editor);
			g.translate(at.x, at.y);
			menu.printAll(g);
			g.dispose();
			ImageIO.write(image, "png", new File(System.getProperty("tutorial.pictures"), look + "/" + name + ".png"));
			return null;
		});
	}

	private void follow(Page page, String look) throws Exception {
		List<String> scripts = scripts(page);
		assertEquals("the page has a script for each node", 2, scripts.size());
		Locale.setDefault(page.locale);
		ResourceController.newInstance().setDefaultLocale(page.locale);
		System.setProperty(Theme.PROPERTY, look);
		on(() -> {
			Theme.installAtStartup();
			window = new MEBNEditorWindow();
			editor = window.getEditor();
			frame = new JFrame();
			frame.setFocusableWindowState(false); // a test never takes the keyboard
			frame.add(editor); // in a window, so that the trees and the status line lay out as on screen
			frame.setSize(1280, 820);
			frame.setVisible(true);
			return null;
		});

		// 1 and 2: the MFrag and the type
		press("toolMFrag");
		name("nodeName", page.mfrag);
		press("tabEntities");
		press("addType");
		enter("rename", page.type);

		// 3: the variable, the two residents and the arc
		press("tabModel");
		Node variable = draw("toolVariable", 150, 80);
		name("nodeName", "p");
		ResidentNode flu = (ResidentNode) draw("toolResident", 300, 180);
		name("nodeName", page.flu);
		argument(variable);
		press("tabModel");
		ResidentNode fever = (ResidentNode) draw("toolResident", 300, 340);
		name("nodeName", page.fever);
		argument(variable);
		press("toolArc");
		on(() -> {
			drag(flu, fever);
			return null;
		});
		assertTrue("the arc from the flu to the fever", fever.getResidentNodeFatherList().contains(flu));
		press("toolSelect");
		picture(page, look, "1-model");

		// 4: the tables
		table(flu, scripts.get(0));
		table(fever, scripts.get(1));
		picture(page, look, "2-table");
		press("cancelTable");

		// 5: the entity and the observation
		press("tabEntities");
		on(() -> {
			((JTree) find(editor, "entityTree")).setSelectionRow(0);
			return null;
		});
		press("addEntity");
		enter("newEntity", "Ana");
		press("tabEvidence");
		on(() -> {
			select((JTree) find(editor, "evidenceTree"), page.fever);
			return null;
		});
		on(() -> {
			JComboBox<?> value = (JComboBox<?>) find(editor, "value");
			for (int i = 0; i < value.getItemCount(); i++) {
				if (String.valueOf(value.getItemAt(i)).equals("true")) {
					value.setSelectedIndex(i);
				}
			}
			assertEquals("true", String.valueOf(value.getSelectedItem()));
			return null;
		});
		press("addObservation");
		picture(page, look, "3-evidence");

		// 6: the question
		ask(page, "Ana", 0.64);
		picture(page, look, "4-answer");

		// to try more: nothing was said about another patient
		press("viewModel");
		press("tabEntities");
		on(() -> {
			((JTree) find(editor, "entityTree")).setSelectionRow(0);
			return null;
		});
		press("addEntity");
		enter("newEntity", "Bia");
		ask(page, "Bia", 0.1);

		// 7: the whole model in one drawing
		press("viewMap");
		on(() -> {
			((ViewSwitch) find(editor, "mapKind")).setSelectedIndex(1);
			return null;
		});
		on(() -> {
			FullCanvas full = (FullCanvas) find(editor, "fullCanvas");
			assertNotNull("the frame of the MFrag", full.placeOf(flu.getMFrag()));
			return null;
		});
		picture(page, look, "5-full-mtheory");
	}

	/** Asks whether this patient has the flu, and checks the probability of <i>true</i>. */
	private void ask(Page page, String patient, double expected) throws Exception {
		press("ask");
		on(() -> {
			select((JTree) find(editor.getQueryPanel(), "queryNodes"), page.flu);
			return null;
		});
		on(() -> {
			JComboBox<?> who = (JComboBox<?>) find(editor.getQueryPanel(), "argument");
			who.setSelectedItem(patient);
			for (int i = 0; i < who.getItemCount(); i++) {
				if (String.valueOf(who.getItemAt(i)).startsWith(patient)) {
					who.setSelectedIndex(i);
				}
			}
			((AbstractButton) find(editor.getQueryPanel(), "askNow")).doClick(0);
			return null;
		});
		String asked = page.flu + "(" + patient + ")";
		long end = System.nanoTime() + 60_000_000_000L;
		while (on(() -> QueryRun.getCurrent() != null || editor.getBeliefs().getAnswer() == null
				|| !asked.equals(editor.getBeliefs().getAnswer().nameOf(editor.getBeliefs().getAnswer().getAsked())))) {
			assertTrue("no answer about " + asked, System.nanoTime() < end);
			Thread.sleep(20);
		}
		on(() -> {
			Answer answer = editor.getBeliefs().getAnswer();
			TreeVariable node = (TreeVariable) answer.getAsked();
			int yes = -1;
			for (int i = 0; i < node.getStatesSize(); i++) {
				if (node.getStateAt(i).equals("true")) {
					yes = i;
				}
			}
			assertEquals(expected, answer.beliefIn(node, yes), 1e-4);
			assertEquals("written as the page writes it", page.written(expected), new PercentText(1, ResourceController.newInstance()
					.getDefaultLocale()).format(answer.beliefIn(node, yes)));
			return null;
		});
	}

	/** @return the page's scripts, in its order */
	private static List<String> scripts(Page page) throws Exception {
		File file = new File("../../docs/" + page.file);
		String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).replace("\r\n", "\n");
		List<String> scripts = new ArrayList<>();
		Matcher block = Pattern.compile("```lpd\n(.*?)\n```", Pattern.DOTALL).matcher(text);
		while (block.find()) {
			scripts.add(block.group(1));
		}
		return scripts;
	}

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static <T> T on(Callable<T> step) throws Exception {
		List<T> result = new ArrayList<>();
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				result.add(step.call());
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		SwingUtilities.invokeAndWait(() -> { });
		if (failed[0] != null) {
			throw new AssertionError(failed[0]);
		}
		return result.get(0);
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			if (name.equals(child.getName())) {
				return child;
			}
			Component found = child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private void press(String name) throws Exception {
		on(() -> {
			AbstractButton button = (AbstractButton) find(editor, name);
			assertNotNull(name, button);
			assertTrue(name + " is off", button.isEnabled());
			button.doClick(0);
			return null;
		});
	}

	/** Types a name in the inspector's field and presses Enter. */
	private void name(String field, String text) throws Exception {
		on(() -> {
			NameField name = (NameField) SwingUtilities.getAncestorOfClass(NameField.class, find(editor, field));
			name.getField().setText(text);
			name.commit();
			return null;
		});
	}

	/** Types a text in a field of the side bar or the inspector and presses Enter. */
	private void enter(String field, String text) throws Exception {
		on(() -> {
			JTextField box = (JTextField) find(editor, field);
			box.setText(text);
			box.postActionEvent();
			return null;
		});
	}

	private void argument(Node variable) throws Exception {
		press("editArguments");
		on(() -> {
			JComboBox<?> choice = (JComboBox<?>) find(editor, "addArgument");
			for (int i = 0; i < choice.getItemCount(); i++) {
				Object one = choice.getItemAt(i);
				if (one instanceof Node && ((Node) one).getName().equals(variable.getName())) {
					choice.setSelectedIndex(i);
					return null;
				}
			}
			throw new AssertionError("no variable to choose");
		});
		press("back");
	}

	private Node draw(String tool, int x, int y) throws Exception {
		press(tool);
		return on(() -> {
			MFrag mfrag = editor.getController().getCurrentMFrag();
			List<Node> had = new ArrayList<>(mfrag.getNodes());
			send(editor.getCanvas(), MouseEvent.MOUSE_CLICKED, x, y);
			for (Node node : mfrag.getNodes()) {
				if (!had.contains(node)) {
					return node;
				}
			}
			throw new AssertionError(tool + " added nothing: " + editor.getStatus().getText());
		});
	}

	private static void send(Component to, int what, int x, int y) {
		to.dispatchEvent(new MouseEvent(to, what, 0, MouseEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
	}

	private void drag(Node from, Node to) {
		UShape start = editor.getCanvas().getNodeUShape(from);
		UShape end = editor.getCanvas().getNodeUShape(to);
		int x = start.getWidth() / 2, y = start.getHeight() / 2;
		int toX = end.getX() + end.getWidth() / 2 - start.getX(), toY = end.getY() + end.getHeight() / 2 - start.getY();
		send(start, MouseEvent.MOUSE_PRESSED, x, y);
		send(start, MouseEvent.MOUSE_DRAGGED, toX, toY);
		send(start, MouseEvent.MOUSE_RELEASED, toX, toY);
	}

	/** Opens a node's table, types the script and applies it. */
	private void table(ResidentNode node, String script) throws Exception {
		on(() -> {
			editor.openTable(node);
			return null;
		});
		on(() -> {
			editor.getDock().getTable().getScript().setText(script);
			return null;
		});
		press("applyTable");
		on(() -> {
			assertEquals("the script is in the model", script, node.getTableFunction().replace("\r\n", "\n").trim());
			return null;
		});
	}

	private static void select(JTree tree, String start) {
		for (int i = 0; i < tree.getRowCount(); i++) {
			if (tree.getPathForRow(i).getLastPathComponent().toString().startsWith(start)) {
				tree.setSelectionRow(i);
				return;
			}
		}
		throw new AssertionError("no row " + start);
	}

	private void picture(Page page, String look, String name) throws Exception {
		String folder = System.getProperty("tutorial.pictures");
		if (folder == null) {
			return;
		}
		on(() -> {
			layOut(editor);
			layOut(editor);
			BufferedImage image = new BufferedImage(editor.getWidth(), editor.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			editor.printAll(g);
			g.dispose();
			File to = new File(folder, look + page.folder + "/" + name + ".png");
			to.getParentFile().mkdirs();
			ImageIO.write(image, "png", to);
			return null;
		});
	}
}
