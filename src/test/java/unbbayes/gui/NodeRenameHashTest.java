package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import javax.swing.JTextField;

import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Issue #37: {@link Node#equals} and {@link Node#hashCode} follow the node's mutable name,
 * so a hash collection keyed by nodes misbehaves once a node is renamed, or once two
 * different node objects end up with the same name. These tests rename nodes the way the
 * user does (the name field above the canvas) and check the places found by the audit.
 */
public class NodeRenameHashTest {

	private ProbabilisticNetwork net;
	private NetworkWindow window;
	private GraphPane pane;

	@Before
	public void setUp() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		window = new NetworkWindow(net);
		pane = window.getGraphPane();
		pane.update();
		pane.setPasteWarningHandler(null);
	}

	private void select(String... names) {
		for (Node other : net.getNodes()) {
			pane.getNodeUShape(other).setState(UShape.STATE_NONE, null);
		}
		for (String name : names) {
			pane.getNodeUShape(net.getNode(name)).setState(UShape.STATE_SELECTED, null);
		}
		pane.onSelectionChanged();
	}

	/** Shows the node in the panel and types its new name in the name field, as a user does. */
	private void renameInNameField(String from, String to) {
		Node node = net.getNode(from);
		select(from);
		pane.showCPT(node);
		JTextField field = window.getNetWindowEdition().getTxtName();
		field.setText(to);
		KeyEvent enter = new KeyEvent(field, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_ENTER, '\n');
		for (KeyListener listener : field.getKeyListeners()) {
			listener.keyPressed(enter);
		}
		assertEquals("the name field renamed the node", to, node.getName());
	}

	private Set<Node> identitySet(List<Node> nodes) {
		Set<Node> set = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		set.addAll(nodes);
		return set;
	}

	/**
	 * Copy Tuberculosis and its child TuberculosisOrCancer, delete Tuberculosis, give its
	 * free name to TuberculosisOrCancer, paste. The two nodes on the clipboard are now equal
	 * by name; the paste used to map both to one copy (a HashMap keyed by node), so it drew
	 * an arc from that copy to itself and copied the wrong table into it.
	 */
	@Test
	public void testPasteAfterRenameKeepsEachCopySeparate() {
		Node asia = net.getNode("Asia");
		Node lungCancer = net.getNode("LungCancer");
		select("Tuberculosis", "TuberculosisOrCancer");
		pane.copySelection();
		select("Tuberculosis");
		pane.deleteSelection();
		assertNull(net.getNode("Tuberculosis"));
		renameInNameField("TuberculosisOrCancer", "Tuberculosis");

		Set<Node> before = identitySet(net.getNodes());
		pane.pasteFromClipboard();

		List<Node> pasted = new ArrayList<Node>();
		for (Node node : net.getNodes()) {
			if (!before.contains(node)) {
				pasted.add(node);
			}
		}
		assertEquals("both copied nodes are pasted", 2, pasted.size());
		Node tbCopy = null;
		Node tocCopy = null;
		for (Node node : pasted) {
			assertFalse("no copy is its own parent: " + node.getName(),
					identitySet(node.getParents()).contains(node));
			if (node.getParents().size() == 1) {
				tbCopy = node;
			} else {
				tocCopy = node;
			}
		}
		assertNotNull("the copy of Tuberculosis has one parent (Asia)", tbCopy);
		assertNotNull(tocCopy);
		assertSame(asia, tbCopy.getParents().get(0));
		assertEquals("the copy of TuberculosisOrCancer has two parents", 2, tocCopy.getParents().size());
		assertTrue("linked to the copy of Tuberculosis",
				identitySet(tocCopy.getParents()).contains(tbCopy));
		assertTrue("linked to the original LungCancer",
				identitySet(tocCopy.getParents()).contains(lungCancer));
	}
}
