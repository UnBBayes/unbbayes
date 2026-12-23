import java.awt.Container;
import java.io.File;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JTabbedPane;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;

/**
 * Screenshot scenario for "Try multi-entity decision graphs" ({@code docs/tutorials/medg.md} and
 * {@code docs/pt/medg.md}, issue #681). Run it with {@code UNBBAYES_HOME} set to the MEDG plug-in's installed
 * download (it includes the MEBN and Protégé plug-ins it needs) and the {@code fisher.ubf} its zip ships in
 * {@code examples/fisher/}.
 * <p>
 * The steps, through the menus, buttons and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-reader.png}: File &gt; Open, {@code fisher.ubf}; the "I/O extension conflict" question with
 * "PR-OWL 2 Decision" chosen;</li>
 * <li>{@code 02-mtheory.png}: the MTheory, FisherMFrag with its decision and utility nodes;</li>
 * <li>{@code 02-node-types.png}: the same, with the list of the node palette's last button ("...") painted open:
 * MEDG's Decision and Utility node types and their icons (#2096);</li>
 * <li>Load Knowledge Base, {@code fisher.plm} (the observations), next to the {@code .ubf};</li>
 * <li>{@code 03-options.png}: MEBN Options, the SSBN Algorithm tab with "SSID generator" chosen;</li>
 * <li>{@code 04-ssid.png}: Execute Query, AllowableCatchVolume(NORTHSEA, YEAR2015): the situation-specific
 * influence diagram, compiled, in a window of its own.</li>
 * </ol>
 * It prints the decision's expected utilities and the probabilities of ActualFishVolume, to compare with the
 * page and with {@code MedgPageTest}. It reuses the helpers of {@link MebnTutorial} and {@link Prowl2Tutorial}.
 * <p>
 * Usage: {@code MedgTutorial <image-folder> <ubf-file>}, as {@code capture.sh} calls it.
 */
public final class MedgTutorial {

	/** The reader the page chooses in the I/O question (the MEDG plug-in's {@code MEDGUBFIO2}). */
	static final String READER = "PR-OWL 2 Decision";

	/** The SSBN algorithm the page chooses in MEBN Options. */
	static final String ALGORITHM = "SSID generator";

	private MedgTutorial() {
	}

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
			// UnBBayes keeps threads alive: end the JVM, or a failed step would hang the capture
			t.printStackTrace();
			System.exit(1);
		}
	}

	/** The steps; see the class comment. */
	private static void run(File ubf, File out) throws Exception {
		out.mkdirs();
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open asks which reader to use: PR-OWL 2 Decision
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), ubf);
		JDialog question = Prowl2Tutorial.waitForReaderQuestion(READER);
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

		// 2. The MTheory: FisherMFrag, with the decision and the utility node
		JInternalFrame window = MebnTutorial.waitForWindow(frame, "MEBNNetworkWindow");
		standardSize(frame);
		Shots.onEdt(() -> {
			try {
				window.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.settle();
		MebnTutorial.selectInTree(window, "MTheoryTree", "FisherMFrag");
		Shots.settle();
		Shots.shoot(frame, out, "02-mtheory.png");
		shootPluginNodeList(frame, window, out, "02-node-types.png");

		// 3. Load Knowledge Base: the observations, fisher.plm next to the .ubf
		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "DefaultKBToolBar")).get(0));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(ubf.getParentFile(), "fisher.plm"));
		JDialog loaded = MebnTutorial.waitForMessage("Knowledge Base was successfully loaded",
				"Base de conhecimento carregado com sucesso");
		Dialogs.click(loaded, "OK");
		Shots.settle();

		// 4. MEBN Options (fifth button of the global tool bar), SSBN Algorithm tab, SSID generator
		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "ToolBarGlobalOptions")).get(4));
		JDialog options = Dialogs.waitForDialogOfClass("OptionsDialog");
		Shots.onEdt(() -> {
			JTabbedPane tabs = Dialogs.component(options, JTabbedPane.class);
			for (int i = 0; i < tabs.getTabCount(); i++) {
				String title = tabs.getTitleAt(i);
				if (title.equals("SSBN Algorithm") || title.equals("Algoritmos de SSBN")) {
					tabs.setSelectedIndex(i);
				}
			}
		});
		Shots.settle();
		AbstractButton generator = Dialogs.button(options, ALGORITHM);
		if (generator == null) {
			StringBuilder all = new StringBuilder();
			for (AbstractButton b : MebnTutorial.buttons(options)) {
				all.append(b.getText()).append("; ");
			}
			throw new IllegalStateException("No " + ALGORITHM + " in the options (is the plug-in installed?): " + all);
		}
		Shots.onEdt(generator::doClick);
		Shots.settle();
		Dialogs.shootWithDialog(frame, options, out, "03-options.png");
		AbstractButton confirm = Dialogs.button(options, "Confirm");
		Dialogs.clickLater(confirm != null ? confirm : Dialogs.button(options, "Confirmar"));
		Shots.settle();

		// 5. Execute Query: the decision for the North Sea in 2015
		MebnTutorial.query(frame, window, null, null, null, "AllowableCatchVolume", "NORTHSEA", "YEAR2015");
		// the SSID generator does not use the MEBN window's SSBN pane: it opens the diagram, compiled, in a
		// window of its own, the influence-diagram window of the core (SSIDGenerator.postprocess)
		NetworkWindow diagram = (NetworkWindow) MebnTutorial.waitForWindow(frame, "NetworkWindow");
		Shots.onEdt(() -> {
			try {
				diagram.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.settle();
		// what the page reads: the 2015 decision and the fish that year. The tree lists every node, open; close
		// them and open these two. The generator scrolls the drawing to the decision asked about (#687)
		Shots.onEdt(() -> {
			diagram.getEvidenceTree().collapseTree();
			diagram.getEvidenceTree().selectTreeItemByNode(diagram.getNet().getNode("ActualFishVolume__NORTHSEA_YEAR2015"));
			diagram.getEvidenceTree().selectTreeItemByNode(diagram.getNet().getNode("AllowableCatchVolume__NORTHSEA_YEAR2015"));
		});
		Shots.settle();
		Shots.shoot(frame, out, "04-ssid.png");
		print(diagram);
	}

	/**
	 * Puts the main window back to the size {@link Shots#start()} gives it: on a wide display, opening an
	 * MTheory can grow it to the screen's width, and the pictures would be unreadable.
	 */
	private static void standardSize(UnBBayesFrame frame) throws Exception {
		Shots.onEdt(() -> {
			frame.setExtendedState(javax.swing.JFrame.NORMAL);
			frame.setBounds(40, 40, Shots.WIDTH, Shots.HEIGHT);
			frame.validate();
		});
		Shots.settle();
	}

	/** Prints the size of the diagram and each node's values (utilities or probabilities), to compare. */
	private static void print(NetworkWindow diagram) {
		List<Node> nodes = diagram.getNet().getNodes();
		System.out.println(diagram.getTitle() + ": " + nodes.size() + " nodes");
		for (Node node : nodes) {
			if (!(node instanceof TreeVariable)) {
				continue;
			}
			StringBuilder line = new StringBuilder(node.getName()).append(':');
			for (int i = 0; i < node.getStatesSize(); i++) {
				line.append(' ').append(node.getStateAt(i)).append('=').append(
						String.format(Locale.ROOT, "%.4f", ((TreeVariable) node).getMarginalAt(i)));
			}
			System.out.println(line);
		}
	}

	/**
	 * Paints the main window with the list of the MEBN node palette's last button ("...") open: the node types
	 * plug-ins add, here MEDG's Decision and Utility with their icons (#2096, #1805). An open popup closes when
	 * the window loses focus, so the list is laid out and painted onto the window image instead of being opened
	 * (the technique of {@link ToolsMenuShots}). The split button and its menu are read by reflection, so this
	 * file still compiles without the MEBN plug-in's classes.
	 *
	 * @param frame the main window
	 * @param window the MEBN window
	 * @param out the image folder
	 * @param name the file name
	 * @throws Exception if the button is missing or the image cannot be written
	 */
	static void shootPluginNodeList(JFrame frame, JInternalFrame window, File out, String name) throws Exception {
		Shots.settle();
		Shots.onEdt(() -> {
			try {
				// the button is a field of the edition tool bar, an inner class of MEBNEditionPane
				Container pane = MebnTutorial.find(window, "ToolBarEdition");
				if (pane == null) {
					throw new IllegalStateException("no ToolBarEdition in the MEBN window");
				}
				java.lang.reflect.Field field = pane.getClass().getDeclaredField("btnAddPluginNode");
				field.setAccessible(true);
				Object split = field.get(pane);
				javax.swing.JPopupMenu menu = (javax.swing.JPopupMenu) split.getClass().getMethod("getMenu").invoke(split);
				java.awt.Component button = (java.awt.Component) split;
				javax.swing.JRootPane root = frame.getRootPane();
				java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(
						(int) (root.getWidth() * Shots.SCALE), (int) (root.getHeight() * Shots.SCALE),
						java.awt.image.BufferedImage.TYPE_INT_RGB);
				java.awt.Graphics2D g = image.createGraphics();
				g.scale(Shots.SCALE, Shots.SCALE);
				g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
						java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				root.printAll(g);
				// the list opens below the button (SplitToggleButton, SwingConstants.SOUTH)
				java.awt.Point at = javax.swing.SwingUtilities.convertPoint(button, 0, button.getHeight(), root);
				ToolsMenuShots.paintPopup(g, menu, at);
				g.dispose();
				out.mkdirs();
				javax.imageio.ImageIO.write(image, "png", new File(out, name));
				System.out.println("wrote " + new File(out, name));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("cannot read the plug-in node button of the MEBN palette", e);
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
		});
	}
}
