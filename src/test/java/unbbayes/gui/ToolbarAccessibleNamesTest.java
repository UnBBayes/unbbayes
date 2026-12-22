package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JToolBar;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.gui.util.AccessibleNames;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.clipboard.InternalClipboard;

/**
 * Issue #1853: every button of the network window's toolbars has an accessible name equal to its tooltip, so that
 * VoiceOver and UI automation do not meet blank buttons. The test walks the window in each of its three modes
 * (edit, compiled, evaluation) and fails on any icon button without a name.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class ToolbarAccessibleNamesTest {

	private NetworkWindow window;

	@BeforeClass
	public static void useFlatLaf() {
		FlatLightLaf.setup();
	}

	@Before
	public void loadNetwork() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
				ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
				window = new NetworkWindow(net);
				window.getGraphPane().update();
				InternalClipboard.getInstance().putToClipboard(null);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void closeWindow() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
	}

	/** Every toolbar button: its name is its tooltip; none is blank. */
	private void assertAllToolbarButtonsNamed(String mode) {
		List<String> blank = new ArrayList<String>();
		int checked = 0;
		for (AbstractButton button : AccessibleNames.buttons(window.getContentPane())) {
			if (!(button.getParent() instanceof JToolBar) && !(button.getParent() != null
					&& button.getParent().getParent() instanceof JToolBar)) {
				continue; // not a toolbar button
			}
			checked++;
			String name = button.getAccessibleContext().getAccessibleName();
			boolean hasText = button.getText() != null && !button.getText().trim().isEmpty();
			if (name == null || name.trim().isEmpty()) {
				blank.add(mode + ": " + button.getClass().getSimpleName() + " tooltip=" + button.getToolTipText());
			} else if (!hasText && button.getToolTipText() != null) {
				assertEquals(mode + ": the name of a button is its tooltip", button.getToolTipText(), name);
			}
		}
		assertTrue(mode + ": toolbar buttons found: " + checked, checked >= 4);
		assertEquals("buttons without an accessible name", new ArrayList<String>(), blank);
	}

	@Test
	public void everyToolbarButtonInEditModeHasANameEqualToItsTooltip() {
		assertAllToolbarButtonsNamed("edit");
	}

	@Test
	public void everyToolbarButtonInCompiledModeHasANameEqualToItsTooltip() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				window.changeToPNCompilationPane();
			}
		});
		EdtTestSupport.settle();
		assertAllToolbarButtonsNamed("compiled");
	}

	@Test
	public void theHelperNamesAnIconButtonAfterItsTooltipAndFollowsTheTooltip() {
		JPanel panel = new JPanel();
		JButton button = new JButton(new ImageIcon(new java.awt.image.BufferedImage(1, 1,
				java.awt.image.BufferedImage.TYPE_INT_ARGB)));
		button.setToolTipText("Compile");
		panel.add(button);
		assertEquals(1, AccessibleNames.unnamedButtons(panel).size());
		assertEquals(1, AccessibleNames.fromToolTips(panel));
		assertEquals("Compile", button.getAccessibleContext().getAccessibleName());
		assertEquals(0, AccessibleNames.unnamedButtons(panel).size());
		// a later tooltip is followed; calling it again does not add a second listener or rename
		AccessibleNames.fromToolTips(panel);
		button.setToolTipText("Compile the network");
		assertEquals("Compile the network", button.getAccessibleContext().getAccessibleName());
	}

	@Test
	public void aNameSetOnPurposeOrATextIsKept() {
		JPanel panel = new JPanel();
		JButton named = new JButton((Icon) null);
		named.getAccessibleContext().setAccessibleName("Assistant");
		named.setToolTipText("Open the assistant window");
		JButton text = new JButton("Print");
		text.setToolTipText("Print the network");
		panel.add(named);
		panel.add(text);
		assertEquals(0, AccessibleNames.fromToolTips(panel));
		assertEquals("Assistant", named.getAccessibleContext().getAccessibleName());
		assertEquals("Print", text.getAccessibleContext().getAccessibleName());
	}

	@Test
	public void aButtonWithNeitherTooltipNorTextIsReported() {
		JPanel panel = new JPanel();
		panel.add(new JButton((Icon) null));
		assertEquals(0, AccessibleNames.fromToolTips(panel));
		assertEquals(1, AccessibleNames.unnamedButtons(panel).size());
	}

	/** The plug-in node split button's two tooltips (and so its names) exist in English and in Portuguese. */
	@Test
	public void thePluginSplitButtonTextsAreInBothLanguages() {
		String bundle = "unbbayes.gui.resources.GuiResources";
		for (java.util.Locale locale : new java.util.Locale[] { java.util.Locale.ENGLISH, new java.util.Locale("pt") }) {
			java.util.ResourceBundle texts = java.util.ResourceBundle.getBundle(bundle, locale);
			assertTrue(locale + " pluginNodeToolTip", !texts.getString("pluginNodeToolTip").trim().isEmpty());
			assertTrue(locale + " pluginNodeMenuToolTip", !texts.getString("pluginNodeMenuToolTip").trim().isEmpty());
		}
		assertEquals("Inserir um nó de um tipo fornecido por um plug-in",
				java.util.ResourceBundle.getBundle(bundle, new java.util.Locale("pt")).getString("pluginNodeToolTip"));
	}

	/** The evaluation pane's "edit mode" button is named too. */
	@Test
	public void theEvaluationPaneButtonHasAName() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				window.changeToPNEvaluationPane(new JPanel());
			}
		});
		EdtTestSupport.settle();
		assertAllToolbarButtonsNamed("evaluation");
	}
}
