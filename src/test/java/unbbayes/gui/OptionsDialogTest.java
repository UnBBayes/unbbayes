package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.text.AbstractDocument;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.NetworkController;
import unbbayes.draw.NamesPreference;
import unbbayes.draw.NamesPreferenceTestSupport;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/** The options of Core 5.0's window (#3000): four pages, what is valid, and that nothing changes before <i>OK</i>. */
public class OptionsDialogTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private final ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private final Map<String, String> defaults = FlatLaf.getGlobalExtraDefaults();
	private final String style = System.getProperty(WindowStyle.PROPERTY);
	private LookAndFeel look;
	private JFrame frame;
	private NetworkWindow window;
	private NetworkController controller;
	private NetworkOptions options;

	/** An algorithm of a plug-in; two classes, because the same class is the same algorithm. */
	public static class Sampling extends JunctionTreeAlgorithm {
		int samples = 1000;

		@Override
		public String getName() {
			return "Sampling";
		}

		@Override
		public String getDescription() {
			return "Counts samples";
		}
	}

	public static class Silent extends Sampling {
		@Override
		public String getName() {
			return "Arc strength";
		}

		@Override
		public String getDescription() {
			return null;
		}
	}

	/** The settings of a plug-in, as Gibbs sampling has them: a number in a text field. */
	public static class SamplingPanel extends InferenceAlgorithmOptionPanel {
		private static final long serialVersionUID = 1L;
		final Sampling algorithm = algorithm();
		final JTextField samples = new JTextField("1000", 8);

		public SamplingPanel() {
			setLayout(new GridLayout(0, 1));
			add(new JLabel("Sample size"));
			samples.setName("samples");
			add(samples);
		}

		Sampling algorithm() {
			return new Sampling();
		}

		@Override
		public IInferenceAlgorithm getInferenceAlgorithm() {
			return algorithm;
		}

		@Override
		public void commitChanges() {
			int wanted = Integer.parseInt(samples.getText());
			if (wanted < 1) {
				throw new IllegalArgumentException("too few samples");
			}
			algorithm.samples = wanted;
		}

		@Override
		public void revertChanges() {
			samples.setText(String.valueOf(algorithm.samples));
		}
	}

	public static class SilentPanel extends SamplingPanel {
		private static final long serialVersionUID = 1L;

		@Override
		Sampling algorithm() {
			return new Silent();
		}
	}

	public static class Explaining extends Sampling {
		final java.util.Set<unbbayes.prs.Node> ignored = new java.util.HashSet<unbbayes.prs.Node>();
		Object main;

		@Override
		public String getName() {
			return "Explaining";
		}
	}

	/** Settings that list the nodes: by name in a list, as Maximum a Posteriori, and in a choice, as the Bayes factor. */
	public static class NodesPanel extends SamplingPanel {
		private static final long serialVersionUID = 1L;
		final javax.swing.DefaultListModel<JCheckBox> names = new javax.swing.DefaultListModel<JCheckBox>();
		final javax.swing.JComboBox<Object> main = new javax.swing.JComboBox<Object>();
		final javax.swing.JComboBox<Object> other = new javax.swing.JComboBox<Object>(new Object[] {"fast", "exact"});

		@Override
		Sampling algorithm() {
			return new Explaining();
		}

		@Override
		public void setMediator(unbbayes.controller.INetworkMediator mediator) {
			super.setMediator(mediator);
			JList<JCheckBox> list = new JList<JCheckBox>(names);
			list.setName("nodes");
			main.setName("main");
			other.setName("other");
			add(list);
			add(main);
			add(other);
			for (unbbayes.prs.Node each : mediator.getNetwork().getNodes()) {
				main.addItem(each);
			}
			readNodes();
		}

		private void readNodes() {
			names.clear();
			for (unbbayes.prs.Node each : getMediator().getNetwork().getNodes()) {
				names.addElement(new JCheckBox(each.getName(), !((Explaining) algorithm).ignored.contains(each)));
			}
		}

		@Override
		public void commitChanges() {
			super.commitChanges();
			Explaining explaining = (Explaining) algorithm;
			explaining.ignored.clear();
			explaining.main = main.getSelectedItem();
			for (int i = 0; i < names.size(); i++) {
				unbbayes.prs.Node node = getMediator().getNetwork().getNode(names.get(i).getText());
				if (node == null) {
					throw new IllegalStateException("no node " + names.get(i).getText());
				}
				if (!names.get(i).isSelected()) {
					explaining.ignored.add(node);
				}
			}
		}

		@Override
		public void revertChanges() {
			super.revertChanges();
			readNodes();
		}
	}

	@Before
	public void needsADisplay() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		NamesPreferenceTestSupport.useScratchNode();
		EdtTestSupport.runOnEdt(() -> look = UIManager.getLookAndFeel());
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
			window = null;
		}
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
			FlatLaf.setGlobalExtraDefaults(defaults);
			if (look != null) {
				UIManager.setLookAndFeel(look);
			}
		});
		EdtTestSupport.settle();
		NamesPreferenceTestSupport.restore();
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	private void open(FlatLaf laf) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, "new");
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(laf.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(laf);
			frame = new JFrame();
			window = new NetworkWindow((ProbabilisticNetwork) new NetIO()
					.load(new File(getClass().getResource("/testCases/asia.net").toURI())));
			controller = window.getController();
			options = new NetworkOptions(controller);
			options.add(SamplingPanel.class, true);
			options.add(SilentPanel.class, true);
		});
		EdtTestSupport.settle();
	}

	private OptionsDialog dialog() {
		return new OptionsDialog(frame, window, options);
	}

	private static <T extends Component> List<T> all(Container in, Class<T> kind) {
		List<T> found = new ArrayList<T>();
		for (Component each : in.getComponents()) {
			if (kind.isInstance(each)) {
				found.add(kind.cast(each));
			}
			if (each instanceof Container) {
				found.addAll(all((Container) each, kind));
			}
		}
		return found;
	}

	private static <T extends Component> T find(OptionsDialog in, Class<T> kind, String name) {
		for (T each : all(in.getContentPane(), kind)) {
			if (name.equals(each.getName())) {
				return each;
			}
		}
		throw new AssertionError("no " + name);
	}

	private static AbstractButton button(OptionsDialog in, String name) {
		return find(in, AbstractButton.class, name);
	}

	private static JTextComponent text(OptionsDialog in, String name) {
		return find(in, JTextComponent.class, name);
	}

	private static JRadioButton algorithm(OptionsDialog in, String name) {
		for (JRadioButton each : all(in.getContentPane(), JRadioButton.class)) {
			if (each.getText().equals(name)) {
				return each;
			}
		}
		throw new AssertionError("no algorithm " + name);
	}

	private String junctionTree() {
		return new JunctionTreeAlgorithm().getName();
	}

	private JCheckBox box(OptionsDialog in, String key) {
		for (JCheckBox each : all(in.getContentPane(), JCheckBox.class)) {
			if (each.getText().equals(words.getString(key))) {
				return each;
			}
		}
		throw new AssertionError("no " + key);
	}

	@Test
	public void fourPagesAndALineForEachAlgorithm() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			OptionsDialog dialog = dialog();
			JList<?> pages = find(dialog, JList.class, "pages");
			String[] keys = {"optionsCalculation", "optionsTables", "optionsNames", "optionsLog"};
			String[] onIt = {null, "paged", "decimals", "log"};
			assertEquals(keys.length, pages.getModel().getSize());
			for (int i = 0; i < keys.length; i++) {
				assertEquals(words.getString(keys[i]), pages.getModel().getElementAt(i));
				pages.setSelectedIndex(i);
				if (onIt[i] != null) {
					Component c = find(dialog, Component.class, onIt[i]);
					while (!(c instanceof javax.swing.JScrollPane)) {
						c = c.getParent();
					}
					assertTrue(keys[i] + " shows its page", c.isVisible());
				}
			}
			pages.clearSelection();
			assertEquals("one page always shows", 3, pages.getSelectedIndex());

			List<String> texts = new ArrayList<String>();
			for (JLabel each : all(dialog.getContentPane(), JLabel.class)) {
				texts.add(each.getText());
			}
			assertTrue(texts.contains(words.getString("optionsLine.unbbayes.prs.bn.JunctionTreeAlgorithm")));
			assertTrue(texts.contains("Counts samples. " + words.getString("optionsFromPlugIn")));
			assertNull("without a line it shows only its name",
					algorithm(dialog, "Arc strength").getAccessibleContext().getAccessibleDescription());
			assertEquals("Core's come first", junctionTree(), all(dialog.getContentPane(), JRadioButton.class).get(0).getText());
			assertTrue(algorithm(dialog, junctionTree()).isSelected());
			box(dialog, "optionsSoftEvidence");
			box(dialog, "optionsShowJunctionTree");
			button(dialog, "cancel").doClick(0);
		});
	}

	@Test
	public void decimalsGoFromZeroToFour() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			char sign = DecimalFormatSymbols.getInstance().getDecimalSeparator();
			assertEquals("55" + sign + "6%", window.getPercentText().format(0.55557));

			OptionsDialog dialog = dialog();
			for (String wrong : new String[] {"", "5", "-1", "1.5", "two", "10"}) {
				text(dialog, "decimals").setText(wrong);
				assertFalse(wrong, button(dialog, "ok").isEnabled());
				assertTrue(text(dialog, "decimalsProblem").isVisible());
				assertEquals(words.getString("optionsDecimalsWrong"), text(dialog, "decimalsProblem").getText());
				assertEquals(words.getString("optionsDecimalsWrong"), button(dialog, "ok").getToolTipText());
				assertEquals(words.getString("optionsDecimalsWrong"),
						text(dialog, "decimals").getAccessibleContext().getAccessibleDescription());
			}
			for (int right = 0; right <= 4; right++) {
				text(dialog, "decimals").setText(" " + right);
				assertTrue(button(dialog, "ok").isEnabled());
				assertFalse(text(dialog, "decimalsProblem").isVisible());
			}
			button(dialog, "cancel").doClick(0);
			window.setDecimals(3);
			assertEquals("55" + sign + "557%", window.getPercentText().format(0.55557));
		});
	}

	/** The window's own way, with what it keeps between two openings. */
	@Test
	public void theWindowKeepsTheDecimalsAndTellsItsListeners() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			List<Object> told = new ArrayList<Object>();
			window.addPropertyChangeListener(NetworkWindow.PERCENT_TEXT, e -> told.add(e.getNewValue()));
			answer(dialog -> {
				text(dialog, "decimals").setText("0");
				button(dialog, "ok").doClick(0);
			});
			assertEquals("56%", window.getPercentText().format(0.55557));
			assertEquals(1, told.size());
			answer(dialog -> {
				assertEquals("0", text(dialog, "decimals").getText());
				button(dialog, "ok").doClick(0);
			});
			assertEquals("the same decimals are no news", 1, told.size());
		});
	}

	private interface Answer {
		void to(OptionsDialog dialog);
	}

	/** Opens the options as the window does, and answers while they wait. */
	private void answer(Answer answer) {
		boolean[] answered = new boolean[1];
		javax.swing.SwingUtilities.invokeLater(() -> {
			for (java.awt.Window each : java.awt.Window.getWindows()) {
				if (each instanceof OptionsDialog && each.isShowing()) {
					try {
						answer.to((OptionsDialog) each);
						answered[0] = true;
					} finally {
						each.dispose(); // a failure must not leave a window that waits
					}
				}
			}
		});
		window.showOptions();
		assertTrue("the options opened", answered[0]);
	}

	@Test
	public void okUsesEveryOptionAndCancelNone() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			for (boolean accepted : new boolean[] {false, true}) {
				IInferenceAlgorithm algorithm = controller.getInferenceAlgorithm();
				OptionsDialog dialog = dialog();
				for (String name : new String[] {"grouped", "firstColumn", "fullNames", "log"}) {
					button(dialog, name).doClick(0);
				}
				algorithm(dialog, "Sampling").doClick(0);
				text(dialog, "samples").setText("77");
				button(dialog, accepted ? "ok" : "cancel").doClick(0);

				assertEquals(!accepted, controller.getSENController().isToGroupCPTHeaders());
				// on to begin with in this window (#2987), so the click that OK keeps turns it off
				assertEquals(!accepted, window.getNetWindowEdition().isUseFloatingColumn());
				assertEquals("full names at first", !accepted, NamesPreference.isFull());
				assertEquals(accepted, controller.getSingleEntityNetwork().isCreateLog());
				if (accepted) {
					assertEquals(77, ((Sampling) controller.getInferenceAlgorithm()).samples);
				} else {
					assertSame(algorithm, controller.getInferenceAlgorithm());
				}
			}
			OptionsDialog again = dialog();
			assertTrue(algorithm(again, "Sampling").isSelected());
			assertEquals("the settings stay", "77", text(again, "samples").getText());

			button(again, "restore").doClick(0);
			assertEquals("nothing changes before OK", 77, ((Sampling) controller.getInferenceAlgorithm()).samples);
			assertTrue(algorithm(again, junctionTree()).isSelected());
			assertTrue(button(again, "grouped").isSelected());
			assertFalse(button(again, "log").isSelected());
			button(again, "cancel").doClick(0);

			OptionsDialog third = dialog();
			assertTrue("Cancel takes Restore defaults back", algorithm(third, "Sampling").isSelected());
			assertEquals("77", text(third, "samples").getText());
			button(third, "restore").doClick(0);
			button(third, "ok").doClick(0);
			assertEquals(JunctionTreeAlgorithm.class, controller.getInferenceAlgorithm().getClass());
			assertTrue(controller.getSENController().isToGroupCPTHeaders());
			assertTrue(NamesPreference.isFull());
			OptionsDialog last = dialog();
			algorithm(last, "Sampling").doClick(0);
			assertEquals("1000", text(last, "samples").getText());
			button(last, "cancel").doClick(0);
		});
	}

	/** The nodes show it with OK, and the menu, built before, has it too. */
	@Test
	public void fullNamesAreTheSameChoiceAsInTheMenu() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			frame.add(window.getContentPane()); // the choice reaches the canvases of all windows
			JMenu menu = NamesMenu.create(words);
			OptionsDialog dialog = dialog();
			AbstractButton box = button(dialog, "fullNames");
			assertTrue(box.isSelected());
			String line = box.getAccessibleContext().getAccessibleDescription();
			assertTrue(line, line.endsWith(words.getString("viewMenu") + " \u203a " + words.getString("namesOnNodes") + "."));
			String full = window.getSingleEntityNetwork().getNode("X").getDescription();
			assertEquals(full, shown("X"));
			box.doClick(0);
			assertEquals("nothing changes before OK", full, shown("X"));
			button(dialog, "ok").doClick(0);
			assertEquals("X", shown("X"));
			assertFalse(window.hasUnsavedChanges());
			menu.setSelected(true); // opens it
			assertTrue(menu.getItem(1).isSelected());
			menu.setSelected(false);
			menu.getItem(0).doClick(0);
			OptionsDialog again = dialog();
			assertTrue(button(again, "fullNames").isSelected());
			button(again, "cancel").doClick(0);
		});
	}

	/** The choice belongs to all windows, not to the one whose options are open. */
	@Test
	public void fullNamesAreForEveryWindow() throws Throwable {
		open(new FlatLightLaf());
		NetworkWindow[] other = new NetworkWindow[1];
		try {
			EdtTestSupport.runOnEdt(() -> other[0] = new NetworkWindow((ProbabilisticNetwork) new NetIO()
					.load(new File(getClass().getResource("/testCases/asia.net").toURI()))));
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				JMenu menu = NamesMenu.create(words);
				String full = window.getSingleEntityNetwork().getNode("X").getDescription();

				OptionsDialog canceled = dialog();
				button(canceled, "fullNames").doClick(0);
				button(canceled, "cancel").doClick(0);
				assertEquals(full, shown("X"));
				assertEquals(full, shown(other[0], "X"));

				OptionsDialog accepted = dialog();
				button(accepted, "fullNames").doClick(0);
				button(accepted, "ok").doClick(0);
				assertEquals("X", shown("X"));
				assertEquals("X", shown(other[0], "X"));

				menu.getItem(0).doClick(0);
				options = new NetworkOptions(controller);
				menu.getItem(1).doClick(0); // short names, from the menu, also when these options open first
				OptionsDialog unchanged = dialog();
				assertFalse("what the menu says", button(unchanged, "fullNames").isSelected());
				button(unchanged, "ok").doClick(0);
				assertFalse("OK without a change leaves the names", NamesPreference.isFull());

				OptionsDialog restored = dialog();
				button(restored, "restore").doClick(0);
				assertTrue("the default, not what it was at the first opening", button(restored, "fullNames").isSelected());
				assertFalse("nothing changes before OK", NamesPreference.isFull());
				button(restored, "ok").doClick(0);
				assertEquals(full, shown("X"));
				assertEquals(full, shown(other[0], "X"));
			});
		} finally {
			EdtTestSupport.disposeAndSettle(other[0]);
		}
	}

	private String shown(String name) {
		return shown(window, name);
	}

	private static String shown(NetworkWindow window, String name) {
		return NamesPreferenceTestSupport.shownName(window.getGraphPane().getNodeUShape(window.getSingleEntityNetwork().getNode(name)));
	}

	@Test
	public void pagedTablesTurnTheOtherTwoOff() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			Object factory = controller.getSENController().getGUIPotentialTableFactory();
			OptionsDialog dialog = dialog();
			button(dialog, "ok").doClick(0);
			assertSame("without a change it stays", factory, controller.getSENController().getGUIPotentialTableFactory());
			dialog = dialog();
			button(dialog, "firstColumn").doClick(0);
			button(dialog, "paged").doClick(0);
			assertFalse(button(dialog, "grouped").isEnabled());
			assertFalse(button(dialog, "firstColumn").isEnabled());
			button(dialog, "ok").doClick(0);
			assertTrue(options.isPaged());
			assertFalse(window.getNetWindowEdition().isUseFloatingColumn());
			dialog = dialog();
			assertFalse("also when it opens", button(dialog, "grouped").isEnabled());
			button(dialog, "restore").doClick(0);
			button(dialog, "ok").doClick(0);
			assertFalse(options.isPaged());
		});
	}

	@Test
	public void theFirstColumnOptionComesBackAfterPagedTables() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			window.getNetWindowEdition().setUseFloatingColumn(true);
			OptionsDialog dialog = dialog();
			button(dialog, "paged").doClick(0);
			button(dialog, "ok").doClick(0);
			dialog = dialog();
			button(dialog, "paged").doClick(0);
			button(dialog, "ok").doClick(0);
			assertFalse(options.isPaged());
			assertTrue(window.getNetWindowEdition().isUseFloatingColumn());
		});
	}

	@Test
	public void aPlugInsSettingThatIsNoNumberTurnsOkOff() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			IInferenceAlgorithm before = controller.getInferenceAlgorithm();
			OptionsDialog dialog = dialog();
			algorithm(dialog, "Sampling").doClick(0);
			text(dialog, "samples").setText("");
			assertFalse(button(dialog, "ok").isEnabled());
			assertEquals(words.getString("optionsNumberWrong"), text(dialog, "settingsProblem").getText());
			assertTrue(text(dialog, "settingsProblem").isVisible());
			algorithm(dialog, junctionTree()).doClick(0);
			assertTrue("only the settings of what is chosen count", button(dialog, "ok").isEnabled());
			algorithm(dialog, "Sampling").doClick(0);
			assertFalse(button(dialog, "ok").isEnabled());

			text(dialog, "samples").setText("0"); // a number, but the plug-in refuses it
			assertTrue(button(dialog, "ok").isEnabled());
			button(dialog, "log").doClick(0);
			button(dialog, "ok").doClick(0);
			assertTrue(text(dialog, "settingsProblem").getText().contains("too few samples"));
			assertTrue("still open", dialog.isDisplayable());
			assertSame(before, controller.getInferenceAlgorithm());
			assertFalse("nothing changes", controller.getSingleEntityNetwork().isCreateLog());
			button(dialog, "cancel").doClick(0);
			assertFalse(dialog.isDisplayable());
		});
	}

	/** The settings are kept between two openings, and the network may change in between. */
	@Test
	public void settingsThatListTheNodesFollowTheNetwork() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			options.add(NodesPanel.class, true);
			ProbabilisticNetwork net = (ProbabilisticNetwork) controller.getNetwork();
			unbbayes.prs.Node renamed = net.getNodeAt(0), kept = net.getNodeAt(1), gone = net.getNodeAt(2);
			OptionsDialog dialog = dialog();
			algorithm(dialog, "Explaining").doClick(0);
			((JCheckBox) find(dialog, JList.class, "nodes").getModel().getElementAt(1)).setSelected(false);
			find(dialog, javax.swing.JComboBox.class, "main").setSelectedItem(kept);
			find(dialog, javax.swing.JComboBox.class, "other").setSelectedItem("exact");
			text(dialog, "samples").setText("88");
			button(dialog, "ok").doClick(0);
			Explaining used = (Explaining) controller.getInferenceAlgorithm();
			assertEquals(java.util.Collections.singleton(kept), used.ignored);

			renamed.setName("Renamed");
			net.removeNode(gone);
			unbbayes.prs.bn.ProbabilisticNode added = new unbbayes.prs.bn.ProbabilisticNode();
			added.setName("Added");
			added.appendState("yes");
			added.initMarginalList();
			added.getProbabilityFunction().addVariable(added);
			net.addNode(added);

			dialog = dialog();
			List<String> names = new ArrayList<String>(), wanted = new ArrayList<String>();
			javax.swing.ListModel<?> listed = find(dialog, JList.class, "nodes").getModel();
			for (int i = 0; i < listed.getSize(); i++) {
				names.add(((JCheckBox) listed.getElementAt(i)).getText());
			}
			List<Object> offered = new ArrayList<Object>();
			javax.swing.JComboBox<?> main = find(dialog, javax.swing.JComboBox.class, "main");
			for (int i = 0; i < main.getItemCount(); i++) {
				offered.add(main.getItemAt(i));
			}
			for (unbbayes.prs.Node each : net.getNodes()) {
				wanted.add(each.getName());
			}
			assertEquals(wanted, names);
			assertEquals(net.getNodes(), offered);
			assertSame("the chosen node stays", kept, main.getSelectedItem());
			assertFalse("and so does the one that was left out", ((JCheckBox) listed.getElementAt(1)).isSelected());
			assertEquals("a choice of something else stays", "exact",
					find(dialog, javax.swing.JComboBox.class, "other").getSelectedItem());
			assertEquals("88", text(dialog, "samples").getText());
			button(dialog, "ok").doClick(0);
			assertFalse("the settings can be used", dialog.isDisplayable());

			net.removeNode(kept);
			dialog = dialog();
			assertSame("the chosen node is gone", net.getNodeAt(0), find(dialog, javax.swing.JComboBox.class, "main").getSelectedItem());
			button(dialog, "cancel").doClick(0);
		});
	}

	/** <i>Restore defaults</i> fills in the settings of every algorithm, so <i>Cancel</i> must take all of them back. */
	@Test
	public void cancelTakesTheDefaultsOfHiddenSettingsBack() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			OptionsDialog dialog = dialog();
			algorithm(dialog, "Sampling").doClick(0);
			text(dialog, "samples").setText("77");
			button(dialog, "ok").doClick(0);
			dialog = dialog();
			algorithm(dialog, junctionTree()).doClick(0);
			button(dialog, "ok").doClick(0);

			dialog = dialog(); // the settings of Sampling never show in this one
			button(dialog, "restore").doClick(0);
			button(dialog, "cancel").doClick(0);
			dialog = dialog();
			algorithm(dialog, "Sampling").doClick(0);
			assertEquals("77", text(dialog, "samples").getText());
			button(dialog, "cancel").doClick(0);
		});
	}

	@Test
	public void aNumberMayHaveAPointOrAComma() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			OptionsDialog dialog = dialog();
			algorithm(dialog, "Sampling").doClick(0);
			for (String right : new String[] {"0,01", "0.01", ",5", "5,0E-5", "-3"}) {
				text(dialog, "samples").setText(right);
				assertTrue(right, button(dialog, "ok").isEnabled());
			}
			for (String wrong : new String[] {"", ",", "1,2,3", "1.000,5", "0,01x"}) {
				text(dialog, "samples").setText(wrong);
				assertFalse(wrong, button(dialog, "ok").isEnabled());
			}
			button(dialog, "cancel").doClick(0);
		});
	}

	/** A compiled network is compiled again only if the calculation changes. */
	/** Another algorithm would calculate a section of an MSBN alone, and give wrong numbers. */
	@Test
	public void aSectionOfALargerNetworkHasNoChoice() throws Throwable {
		aSectionHasNoChoice(new FlatDarkLaf());
		close();
		aSectionHasNoChoice(new FlatLightLaf());
	}

	private void aSectionHasNoChoice(FlatLaf laf) throws Throwable {
		open(laf);
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(options.isSection());
			options = new NetworkOptions(controller) {
				@Override
				boolean isSection() {
					return true; // by the name of a class that only the plug-in has: SectionNameTest is there
				}
			};
			Object before = controller.getInferenceAlgorithm();
			OptionsDialog dialog = dialog();
			assertTrue(all(dialog.getContentPane(), JRadioButton.class).isEmpty());
			assertEquals(junctionTree(), text(dialog, "sectionAlgorithm").getText());
			assertEquals(words.getString("optionsSection"), text(dialog, "sectionTogether").getText());
			dialog.addNotify();
			paint(dialog, laf, "section");
			button(dialog, "restore").doClick(0);
			assertTrue(button(dialog, "ok").isEnabled());
			button(dialog, "ok").doClick(0);
			assertSame(before, controller.getInferenceAlgorithm());
		});
	}

	private IInferenceAlgorithm algorithmBefore;

	@Test
	public void withoutAChangeTheAlgorithmStays() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(controller.compileNetwork());
			window.changeToPNCompilationPane();
			IInferenceAlgorithm before = controller.getInferenceAlgorithm();
			OptionsDialog dialog = dialog();
			button(dialog, "grouped").doClick(0);
			button(dialog, "ok").doClick(0);
			assertSame(before, controller.getInferenceAlgorithm());

			dialog = dialog();
			box(dialog, "optionsSoftEvidence").doClick(0);
			button(dialog, "cancel").doClick(0);
			dialog = dialog();
			assertFalse("Cancel takes it back", box(dialog, "optionsSoftEvidence").isSelected());
			box(dialog, "optionsSoftEvidence").doClick(0);
			button(dialog, "ok").doClick(0);
			assertTrue("Beliefs is open, so it compiles in the background", window.isCompiling());
			algorithmBefore = before;
		});
		long deadline = System.currentTimeMillis() + 60000;
		boolean[] compiling = {true};
		while (compiling[0]) {
			assertTrue("in time", System.currentTimeMillis() < deadline);
			EdtTestSupport.runOnEdt(() -> compiling[0] = window.isCompiling());
			Thread.sleep(5);
		}
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertNotSame(algorithmBefore, controller.getInferenceAlgorithm());
			assertTrue(((JunctionTreeAlgorithm) controller.getInferenceAlgorithm())
					.getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor);
			assertTrue("still compiled", window.isCompiled());
		});
	}

	/** The settings live as long as the network's window, so a closed dialog must leave nothing in them. */
	@Test
	public void theSettingsForgetAClosedDialog() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			int[] listeners = new int[2];
			for (int i = 0; i < 2; i++) {
				OptionsDialog dialog = dialog();
				algorithm(dialog, "Sampling").doClick(0);
				JTextComponent samples = text(dialog, "samples");
				button(dialog, i == 0 ? "cancel" : "ok").doClick(0);
				listeners[i] = ((AbstractDocument) samples.getDocument()).getDocumentListeners().length;
				assertNull(samples.getParent().getParent());
			}
			assertEquals(listeners[0], listeners[1]);
		});
	}

	@Test
	public void notWhileItCalculates() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(OptionsDialog.canOpen(window));
			window.setUpdating(true);
			assertFalse(OptionsDialog.canOpen(window));
			window.showOptions(); // would wait here for ever
			window.setUpdating(false);
			assertFalse(OptionsDialog.canOpen(new javax.swing.JInternalFrame()));
		});
	}

	@Test
	public void pictures() throws Throwable {
		for (FlatLaf laf : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open(laf);
			EdtTestSupport.runOnEdt(() -> {
				OptionsDialog dialog = dialog();
				dialog.addNotify();
				for (int page = 0; page < 4; page++) {
					find(dialog, JList.class, "pages").setSelectedIndex(page);
					paint(dialog, laf, String.valueOf(page + 1));
				}
				text(dialog, "decimals").setText("7");
				find(dialog, JList.class, "pages").setSelectedIndex(2);
				paint(dialog, laf, "wrong");
				text(dialog, "decimals").setText("1");
				find(dialog, JList.class, "pages").setSelectedIndex(0);
				algorithm(dialog, "Sampling").doClick(0);
				text(dialog, "samples").setText("");
				paint(dialog, laf, "plug-in");
				button(dialog, "cancel").doClick(0);
			});
			close();
		}
	}

	private static void paint(OptionsDialog dialog, FlatLaf laf, String what) throws Exception {
		dialog.validate();
		Container root = dialog.getRootPane();
		BufferedImage image = new BufferedImage(root.getWidth() * 2, root.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		root.printAll(g);
		g.dispose();
		File folder = new File("target/screenshots");
		folder.mkdirs();
		ImageIO.write(image, "png", new File(folder, "options-" + Locale.getDefault().getLanguage()
				+ (laf.isDark() ? "-dark-" : "-light-") + what + ".png"));
	}
}
