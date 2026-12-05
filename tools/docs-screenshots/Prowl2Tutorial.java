import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JRadioButton;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JTabbedPane;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot scenario for "A PR-OWL 2 ontology in the MEBN editor" ({@code docs/tutorials/prowl2.md} and
 * {@code docs/pt/prowl2.md}, issue #421). Run it with {@code UNBBAYES_HOME} set to the PR-OWL 2 text-mode
 * plug-in's installed download (it includes the MEBN plug-in) and the {@code VehicleIdentification.ubf} that
 * the text-mode zip ships in {@code resources/VehicleIdentification/}.
 * <p>
 * It drives the real GUI: File &gt; Open, the "I/O extension conflict" question (the PR-OWL 2 reader), the
 * MTheory tree (Object_MFrag), MEBN Options &gt; Knowledge Base (the PR-OWL 2 reasoner), and the Execute Query dialog
 * for ObjectType(Obj1). Like {@link MebnTutorial}, it finds the icon-only MEBN buttons by their place.
 * <p>
 * Usage: {@code Prowl2Tutorial <image-folder> <ubf-file>}, as {@code capture.sh} calls it.
 */
public class Prowl2Tutorial {

	/** The reader the page chooses in the I/O question. */
	static final String READER = "PR-OWL 2 and structural reasoner";

	/** The knowledge base the page selects in MEBN Options. */
	static final String KNOWLEDGE_BASE = "PR-OWL 2";

	/**
	 * Runs the scenario and exits; exits with 1 if a step fails, so the capture script stops.
	 *
	 * @param args the folder of the images and the {@code .ubf} file
	 */
	public static void main(String[] args) {
		try {
			run(new File(args[1]), new File(args[0]));
			Shots.quit();
		} catch (Throwable t) {
			t.printStackTrace();
			System.exit(1);
		}
	}

	private static void run(File ubf, File out) throws Exception {
		out.mkdirs();
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open asks which reader to use: the PR-OWL 2 one
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), ubf);
		JDialog question = waitForReaderQuestion();
		JComboBox<?> readers = Dialogs.component(question, JComboBox.class);
		Shots.onEdt(() -> {
			for (int i = 0; i < readers.getItemCount(); i++) {
				if (String.valueOf(readers.getItemAt(i)).contains(READER)) {
					readers.setSelectedIndex(i);
				}
			}
		});
		Dialogs.shootWithDialog(frame, question, out, "01-reader.png");
		Dialogs.clickLater(Dialogs.button(question, "OK"));

		// 2. The MTheory, with Object_MFrag (where ObjectType is defined) shown
		JInternalFrame window = MebnTutorial.waitForWindow(frame, "MEBNNetworkWindow");
		Shots.onEdt(() -> {
			try {
				window.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.settle();
		// the plug-in tabs (Property2Node, Imports) come after the window shows; wait for them first
		topTabs(window, "Property2Node");
		MebnTutorial.selectInTree(window, "MTheoryTree", "Object_MFrag");
		Shots.settle();
		Shots.shoot(frame, out, "02-mtheory.png");

		// 3. MEBN Options > Knowledge Base: the PR-OWL 2 reasoner
		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "ToolBarGlobalOptions")).get(4));
		JDialog options = Dialogs.waitForDialogOfClass("OptionsDialog");
		AbstractButton reasoner = null;
		for (AbstractButton b : MebnTutorial.buttons(options)) {
			if ((b instanceof JRadioButton || b instanceof JRadioButtonMenuItem) && b.getText() != null
					&& b.getText().contains(KNOWLEDGE_BASE)) {
				reasoner = b;
			}
		}
		if (reasoner == null) {
			throw new IllegalStateException("No knowledge base named " + KNOWLEDGE_BASE + " in MEBN Options");
		}
		AbstractButton chosen = reasoner;
		Shots.onEdt(() -> {
			chosen.doClick();
			// the list of knowledge bases is short: show the chosen one
			chosen.scrollRectToVisible(new java.awt.Rectangle(chosen.getSize()));
		});
		Shots.settle();
		Dialogs.shootWithDialog(frame, options, out, "03-knowledge-base.png");
		AbstractButton confirm = Dialogs.button(options, "Confirm");
		Dialogs.clickLater(confirm != null ? confirm : Dialogs.button(options, "Confirmar"));
		Shots.settle();

		// 4. Execute Query: ObjectType(Obj1)
		MebnTutorial.query(frame, window, out, null, "04-query.png", "ObjectType", "Obj1");
		MebnTutorial.waitForSsbn(window);
		Shots.shoot(frame, out, "05-ssbn.png");
	}

	/** Waits for the "I/O extension conflict" question: a dialog whose list offers the PR-OWL 2 reader. */
	private static JDialog waitForReaderQuestion() throws Exception {
		long end = System.currentTimeMillis() + 60000;
		while (System.currentTimeMillis() < end) {
			for (Window w : Window.getWindows()) {
				if (w instanceof JDialog && w.isShowing()) {
					JComboBox<?> combo = Dialogs.component((JDialog) w, JComboBox.class);
					if (combo != null) {
						for (int i = 0; i < combo.getItemCount(); i++) {
							if (String.valueOf(combo.getItemAt(i)).contains(READER)) {
								return (JDialog) w;
							}
						}
					}
				}
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("No question about the reader of the file");
	}

	/** @return the index of the tab whose title contains this text (titles may be padded), or -1 */
	private static int tabIndex(JTabbedPane tabs, String title) {
		for (int i = 0; i < tabs.getTabCount(); i++) {
			String t = tabs.getTitleAt(i);
			if (t != null && t.contains(title)) {
				return i;
			}
			Component tab = tabs.getTabComponentAt(i);
			if (tab != null && String.valueOf(tab).contains(title)) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * @return the MEBN window's top tabbed pane ({@code getTopTabbedPane()}), once it has a tab with this title:
	 *         the plug-in tabs are added after the window shows
	 */
	private static JTabbedPane topTabs(JInternalFrame window, String title) throws Exception {
		JTabbedPane tabs = (JTabbedPane) window.getClass().getMethod("getTopTabbedPane").invoke(window);
		long end = System.currentTimeMillis() + 30000;
		while (tabIndex(tabs, title) < 0 && System.currentTimeMillis() < end) {
			Thread.sleep(200);
		}
		if (tabIndex(tabs, title) < 0) {
			List<String> titles = new ArrayList<String>();
			for (int i = 0; i < tabs.getTabCount(); i++) {
				titles.add(tabs.getTitleAt(i));
			}
			throw new IllegalStateException("No tab " + title + " in " + titles);
		}
		return tabs;
	}
}
