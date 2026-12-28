package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.Transferable;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.owlapi.model.IRI;

import unbbayes.gui.mebn.plugin.ontology.OwlProperty;
import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/** PR-OWL 2's plug-in, with its own plugin.xml, in this editor (#2217). */
public class Prowl2TabsTest {

	private static final String ID = "unbbayes.prs.mebn.ontology.prowl2.textmode";
	private static final File MODULE = new File("../" + ID);

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesPluginContextHolder holder;
	private MEBNEditor editor;
	private Locale before;

	private interface Step {
		void run() throws Exception;
	}

	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		if (failed[0] != null) {
			throw new AssertionError(failed[0].getMessage(), failed[0]);
		}
		SwingUtilities.invokeAndWait(() -> { }); // what it left for later
	}

	@Before
	public void install() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		File plugins = folder.newFolder("plugins");
		// the core's own descriptor: the one beside MEBN is of an older core than PR-OWL 2 asks for
		for (File from : Arrays.asList(new File("../../plugins/unbbayes.core"), new File("plugins/unbbayes.prs.mebn"),
				new File(MODULE, "plugins/" + ID))) {
			File to = new File(plugins, from.getName());
			assertTrue(to.mkdir());
			Files.copy(new File(from, "plugin.xml").toPath(), new File(to, "plugin.xml").toPath());
		}
		holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.setUserPluginsDirectory(folder.newFolder("none"));
	}

	@After
	public void close() throws Exception {
		if (editor != null) {
			on(editor::close);
		}
		if (before != null) {
			Locale.setDefault(before);
		}
	}

	private void open(MultiEntityBayesianNetwork model) throws Exception {
		on(() -> {
			editor = new MEBNEditor(model, null, null, Locale.ENGLISH, holder);
			editor.setSize(1280, 700);
		});
	}

	private static MultiEntityBayesianNetwork vehicles() throws Exception {
		return (MultiEntityBayesianNetwork) OWLAPICompatiblePROWL2IO.newInstance().load(
				new File(MODULE, "src/test/resources/VehicleIdentificationTBox/VehicleIdentificationTBox.owl"));
	}

	private Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child : child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private void click(String name) {
		((AbstractButton) find(editor, name)).doClick(0);
	}

	@Test
	public void theTabsAreThereForAModelInAnOntologyOnly() throws Exception {
		open(vehicles());
		on(() -> {
			assertEquals(3, editor.getTopTabs().getTabCount());
			click(ID + ".Imports");
			assertNotNull(find(editor, "imports"));
			click(ID + ".PropertiesToNodes");
			assertEquals(12, ((JTable) find(editor, "propertiesToNodes")).getRowCount());
			click(ID + ".OwlProperties");
			assertEquals(16, ((JList<?>) find(editor, "owlProperties")).getModel().getSize());
			editor.close();
		});
		open(new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf")));
		on(() -> {
			assertNull(editor.getTopTabs());
			assertNull(find(editor, ID + ".OwlProperties"));
		});
	}

	/** Several at once, one of which has a name that is taken: the others are made, and the first new one is selected. */
	@Test
	public void droppedPropertiesBecomeNodes() throws Exception {
		MultiEntityBayesianNetwork model = vehicles();
		open(model);
		on(() -> {
			click(ID + ".OwlProperties"); // the tab adds the drop handler when it is made
			JList<?> list = (JList<?>) find(editor, "owlProperties");
			for (int i = 0; i < list.getModel().getSize(); i++) {
				if (Arrays.asList("MTI", "MTI_hasReport", "MTI_hasTimeStep").contains(((OwlProperty) list.getModel().getElementAt(i)).getName())) {
					list.addSelectionInterval(i, i);
				}
			}
			assertEquals(3, list.getSelectedIndices().length);
			assertTrue(editor.drop(dragged(list), new Point(60, 60)));
			ResidentNode first = model.getDomainResidentNode("MTI_hasReport");
			assertEquals(editor.getController().getCurrentMFrag(), first.getMFrag());
			assertEquals(IRI.create(((OwlProperty) list.getSelectedValuesList().get(1)).getAddress()), IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, first));
			assertNotNull(model.getDomainResidentNode("MTI_hasTimeStep"));
			assertEquals(first, editor.getController().getSelection());
			assertEquals("2 of the 3 nodes were added. MTI wasn't: there is already a node with this name, in Speed_MFrag.",
					((javax.swing.text.JTextComponent) find(editor, "noteText")).getText());
		});
		on(() -> assertTrue("no node covers another", !shape("MTI_hasReport").getBody().intersects(shape("MTI_hasTimeStep").getBody())));
	}

	/** The list is open beside the canvas while the options change what is in it. */
	@Test
	public void theListShowsRdfTypeAsSoonAsTheOptionsAllowIt() throws Exception {
		open(vehicles());
		on(() -> {
			click(ID + ".OwlProperties");
			assertFalse(isListed("rdf:type"));
			OptionsWindow options = editor.getClassicViews().options(new Words(Locale.ENGLISH), editor.getPlugins());
			options.setFocusableWindowState(false);
			((AbstractButton) find(options.getContentPane(), ID + ".PROWL2Reasoner")).doClick(0);
			((AbstractButton) find(options.getContentPane(), "rdfType")).setSelected(true);
			SwingUtilities.invokeLater(() -> ((AbstractButton) find(options.getContentPane(), "ok")).doClick(0));
			((AbstractButton) find(editor.moreMenu(), "options")).doClick(0); // until OK
			options.dispose();
		});
		on(() -> assertTrue(isListed("rdf:type")));
	}

	private boolean isListed(String property) {
		JList<?> list = (JList<?>) find(editor, "owlProperties");
		for (int i = 0; i < list.getModel().getSize(); i++) {
			if (((OwlProperty) list.getModel().getElementAt(i)).getName().equals(property)) {
				return true;
			}
		}
		return false;
	}

	/** What the list gives to the mouse when the user starts to drag. */
	private static Transferable dragged(JList<?> list) {
		Clipboard clipboard = new Clipboard("test");
		list.getTransferHandler().exportToClipboard(list, clipboard, TransferHandler.COPY);
		return clipboard.getContents(null);
	}

	private MFragNodeShape shape(String name) {
		return (MFragNodeShape) editor.getCanvas().getNodeUShape(editor.getModel().getDomainResidentNode(name));
	}
}
