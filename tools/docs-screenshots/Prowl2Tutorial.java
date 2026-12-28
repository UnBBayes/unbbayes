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
import javax.swing.JTextField;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot scenario for "A PR-OWL 2 ontology in the MEBN editor" ({@code docs/tutorials/prowl2.md} and
 * {@code docs/pt/prowl2.md}, issue #421). Run it with {@code UNBBAYES_HOME} set to the PR-OWL 2 text-mode
 * plug-in's installed download (it includes the MEBN plug-in) and the {@code VehicleIdentification.ubf} that
 * the text-mode zip ships in {@code resources/VehicleIdentification/}.
 * <p>
 * It drives the real GUI: File &gt; Open, the "I/O extension conflict" question if one comes (#2620), the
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
			run(new File(args[1]), new File(args[0]), new Steps());
			Shots.quit();
		} catch (Throwable t) {
			t.printStackTrace();
			System.exit(1);
		}
	}

	/**
	 * What one run opens, chooses and shoots. The defaults are the page's main path: the text-mode plug-in's
	 * reader and knowledge base. An image name that is {@code null} is not taken.
	 */
	static class Steps {
		/** Part of the reader's name in the I/O question. */
		String reader = READER;
		/** Part of the knowledge base's name in MEBN Options. */
		String knowledgeBase = KNOWLEDGE_BASE;
		/** A tab the plug-in adds to the MEBN window: the run waits for it. */
		String pluginTab = "Property2Node";
		/** The MFrag shown in the MTheory image. */
		String mfrag = "Object_MFrag";
		/** The random variable of the query. */
		String randomVariable = "ObjectType";
		/** The arguments of the query. */
		String[] arguments = { "Obj1" };
		/** {@code false}: stop at MEBN Options and cancel it, without a query. */
		boolean query = true;
		/**
		 * For the Triplestore Reasoner (PR-OWL 2 RL): the Database URL and the Repository Name to type in MEBN
		 * Options before clicking Connect, or null for knowledge bases with nothing to connect.
		 */
		String databaseUrl, repository;
		/** The images. */
		String readerImage = "01-reader.png", mtheoryImage = "02-mtheory.png",
				knowledgeBaseImage = "03-knowledge-base.png", queryImage = "04-query.png", ssbnImage = "05-ssbn.png";
	}

	static void run(File ubf, File out, Steps steps) throws Exception {
		out.mkdirs();
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open. Each .ubf reader claims only the files of its own version (#2620), so with one PR-OWL 2
		// reader installed the file opens at once; only when two readers of that version are installed does
		// UnBBayes ask which one to use, and the scenario then chooses the page's reader.
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), ubf);
		JDialog question = waitForReaderQuestionOrWindow(frame, steps.reader);
		if (question != null) {
			JComboBox<?> readers = Dialogs.component(question, JComboBox.class);
			Shots.onEdt(() -> {
				for (int i = 0; i < readers.getItemCount(); i++) {
					if (isReader(readers.getItemAt(i), steps.reader)) {
						readers.setSelectedIndex(i);
					}
				}
			});
			if (steps.readerImage != null) {
				Dialogs.shootWithDialog(frame, question, out, steps.readerImage);
			}
			Dialogs.clickLater(Dialogs.button(question, "OK"));
		} else {
			System.out.println("[Prowl2Tutorial] no reader question: the file opened with its only reader");
		}

		// 2. The MTheory, with the MFrag that defines the query's random variable shown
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
		topTabs(window, steps.pluginTab);
		MebnTutorial.selectInTree(window, "MTheoryTree", steps.mfrag);
		Shots.settle();
		if (steps.mtheoryImage != null) {
			Shots.shoot(frame, out, steps.mtheoryImage);
		}

		// 3. MEBN Options > Knowledge Base: the reasoner
		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "ToolBarGlobalOptions")).get(4));
		JDialog options = Dialogs.waitForDialogOfClass("OptionsDialog");
		AbstractButton reasoner = null;
		for (AbstractButton b : MebnTutorial.buttons(options)) {
			if ((b instanceof JRadioButton || b instanceof JRadioButtonMenuItem) && b.getText() != null
					&& b.getText().contains(steps.knowledgeBase)) {
				reasoner = b;
			}
		}
		if (reasoner == null) {
			throw new IllegalStateException("No knowledge base named " + steps.knowledgeBase + " in MEBN Options");
		}
		AbstractButton chosen = reasoner;
		Shots.onEdt(() -> {
			chosen.doClick();
			// the list of knowledge bases is short: show the chosen one
			chosen.scrollRectToVisible(new java.awt.Rectangle(chosen.getSize()));
		});
		Shots.settle();
		if (steps.databaseUrl != null) {
			connect(options, steps.databaseUrl, steps.repository);
		}
		if (steps.knowledgeBaseImage != null) {
			Dialogs.shootWithDialog(frame, options, out, steps.knowledgeBaseImage);
		}
		if (!steps.query) {
			AbstractButton cancel = Dialogs.button(options, "Cancel");
			Dialogs.clickLater(cancel != null ? cancel : Dialogs.button(options, "Cancelar"));
			Shots.settle();
			return;
		}
		AbstractButton confirm = Dialogs.button(options, "Confirm");
		Dialogs.clickLater(confirm != null ? confirm : Dialogs.button(options, "Confirmar"));
		Shots.settle();

		// 4. Execute Query
		MebnTutorial.query(frame, window, out, null, steps.queryImage, steps.randomVariable, steps.arguments);
		MebnTutorial.waitForSsbn(window);
		printSsbn(window);
		Shots.shoot(frame, out, steps.ssbnImage);
	}

	/**
	 * Prints the SSBN's probabilities as one line per state, {@code ssbn <node> <state>=<percent>}, so the
	 * first-use run ({@code tools/first-use}, #1850) can compare them with the answer the page gives.
	 *
	 * @param window the MTheory window whose query has just finished
	 * @throws Exception if the SSBN cannot be read
	 */
	static void printSsbn(JInternalFrame window) throws Exception {
		Object controller = window.getClass().getMethod("getController").invoke(window);
		Object network = controller.getClass().getMethod("getSpecificSituationBayesianNetwork").invoke(controller);
		@SuppressWarnings("unchecked")
		List<unbbayes.prs.Node> nodes = (List<unbbayes.prs.Node>) network.getClass().getMethod("getNodes").invoke(network);
		for (unbbayes.prs.Node node : nodes) {
			for (int i = 0; i < node.getStatesSize(); i++) {
				System.out.println("ssbn " + node.getName() + " " + node.getStateAt(i) + "=" + String.format(
						java.util.Locale.ROOT, "%.2f", 100 * ((unbbayes.prs.bn.TreeVariable) node).getMarginalAt(i)));
			}
		}
	}

	/**
	 * Fills the Triplestore Reasoner's Connection Configuration (its two text fields: Database URL, then
	 * Repository Name), clicks Connect and closes the "Connected." message (#606).
	 *
	 * @param options the MEBN Options dialog, with the Triplestore Reasoner selected
	 * @param url the server's address, e.g. {@code http://localhost:7200/}
	 * @param repository the repository's ID
	 */
	private static void connect(JDialog options, String url, String repository) throws Exception {
		List<JTextField> fields = new ArrayList<JTextField>();
		collect(options.getContentPane(), JTextField.class, fields);
		if (fields.size() < 2) {
			throw new IllegalStateException("No Database URL and Repository Name fields in MEBN Options");
		}
		Shots.onEdt(() -> {
			fields.get(0).setText(url);
			fields.get(1).setText(repository);
		});
		Dialogs.clickLater(Dialogs.button(options, "pt".equals(java.util.Locale.getDefault().getLanguage()) ? "Conectar" : "Connect"));
		JDialog message;
		try {
			message = MebnTutorial.waitForMessage("Connected.", "Conexão feita com sucesso.");
		} catch (IllegalStateException e) {
			// say what showed instead (an error message from the server, usually)
			List<javax.swing.JLabel> labels = new ArrayList<javax.swing.JLabel>();
			for (Window w : Window.getWindows()) {
				if (w instanceof JDialog && w.isShowing()) {
					collect(((JDialog) w).getContentPane(), javax.swing.JLabel.class, labels);
				}
			}
			StringBuilder texts = new StringBuilder();
			for (javax.swing.JLabel l : labels) {
				texts.append(" | ").append(l.getText());
			}
			throw new IllegalStateException("Connect gave no success message; dialogs show:" + texts, e);
		}
		Dialogs.clickLater(Dialogs.button(message, "OK"));
		Shots.settle();
	}

	/** Adds every showing component of that class under {@code root} to {@code found}, in layout order. */
	private static <T> void collect(Container root, Class<T> type, List<T> found) {
		for (Component c : root.getComponents()) {
			if (type.isInstance(c) && c.isShowing()) {
				found.add(type.cast(c));
			}
			if (c instanceof Container) {
				collect((Container) c, type, found);
			}
		}
	}

	/**
	 * Whether a list entry of the I/O conflict question is this reader, by its English name or by the Portuguese one
	 * ("UnBBayes File with PR-OWL 2.0" is "Arquivo UnBBayes com PR-OWL 2.0" in the PT run, #2368).
	 */
	static boolean isReader(Object item, String reader) {
		String text = String.valueOf(item);
		String english = "UnBBayes File with ";
		return text.contains(reader)
				|| (reader.startsWith(english) && text.contains("Arquivo UnBBayes com " + reader.substring(english.length())));
	}

	/** Waits for the "I/O extension conflict" question: a dialog whose list offers this reader. */
	static JDialog waitForReaderQuestion(String reader) throws Exception {
		JDialog question = waitForReaderQuestionOrWindow(null, reader);
		if (question == null) {
			throw new IllegalStateException("No question about the reader of the file");
		}
		return question;
	}

	/**
	 * Waits for the "I/O extension conflict" question offering this reader, or, when {@code frame} is given, for the
	 * MEBN window to open without one (#2620: a .ubf whose version only one installed reader reads opens at once).
	 *
	 * @return the question, or {@code null} if the MEBN window opened first
	 */
	static JDialog waitForReaderQuestionOrWindow(UnBBayesFrame frame, String reader) throws Exception {
		long end = System.currentTimeMillis() + 60000;
		while (System.currentTimeMillis() < end) {
			if (frame != null) {
				JInternalFrame[] selected = new JInternalFrame[1];
				Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
				if (selected[0] != null && selected[0].getClass().getSimpleName().equals("MEBNNetworkWindow")) {
					return null;
				}
			}
			for (Window w : Window.getWindows()) {
				if (w instanceof JDialog && w.isShowing()) {
					JComboBox<?> combo = Dialogs.component((JDialog) w, JComboBox.class);
					if (combo != null) {
						for (int i = 0; i < combo.getItemCount(); i++) {
							if (isReader(combo.getItemAt(i), reader)) {
								return (JDialog) w;
							}
						}
					}
				}
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("No question about the reader of the file, and no MEBN window");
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
