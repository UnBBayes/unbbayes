package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.CompilationThread;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeProbabilisticNode;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Node sizes across compile and back to edit mode (issue #104). In compiled mode the
 * nodes are drawn as wider, taller belief cards; that size must stay a compiled-mode view
 * and not become the node's stored (edit-mode, saved) size. The size is copied into the
 * node by a component listener, so each step runs on the event dispatch thread and the
 * pending events are flushed after it.
 */
public class NodeSizeAfterCompileTest {

	private NetworkWindow window;
	private ProbabilisticNetwork net;

	@Before
	public void setUp() throws Exception {
		net = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		// not shown in a frame: the shapes still post the component events that copy
		// their size into the node, and a shown window made other GUI tests in the same
		// JVM flaky
		onEdt(() -> window = new NetworkWindow(net));
		flush();
	}

	@After
	public void tearDown() throws Exception {
		if (window != null) {
			onEdt(() -> window.dispose());
			flush();
			// let repaints and layout requested by the mode switches finish, so they do
			// not run during the next test class (some GUI tests call Swing off the EDT)
			Thread.sleep(300);
			flush();
		}
	}

	/** Compiled cards are bigger than edit-mode nodes, or this test would prove nothing. */
	@Test
	public void compiledCardsAreBiggerThanEditNodes() throws Exception {
		Map<String, Dimension> edit = shapeSizes();
		compile();
		Map<String, Dimension> compiled = shapeSizes();
		for (String name : edit.keySet()) {
			assertTrue(name + " " + compiled.get(name) + " vs " + edit.get(name),
					compiled.get(name).width > edit.get(name).width
							&& compiled.get(name).height > edit.get(name).height);
		}
	}

	@Test
	public void compilingDoesNotChangeTheStoredNodeSize() throws Exception {
		Map<String, Dimension> before = nodeSizes();
		compile();
		assertEquals(before, nodeSizes());
	}

	@Test
	public void nodesGetTheirEditSizeBackAfterCompile() throws Exception {
		layOutAsEditMode();
		Map<String, Dimension> before = shapeSizes();
		Map<String, Dimension> storedBefore = nodeSizes();
		compile();
		backToEdit();
		assertEquals(before, shapeSizes());
		assertEquals(storedBefore, nodeSizes());
	}

	/** XMLBIF stores each node's width and height: compile and back must not change them. */
	@Test
	public void savingAfterCompileWritesTheEditSize() throws Exception {
		layOutAsEditMode();
		Map<String, Dimension> before = nodeSizes();
		compile();
		backToEdit();
		assertEquals(before, savedSizes());
	}

	/**
	 * Lays the canvas out the way coming back to edit mode does (rebuild the shapes, fit
	 * them to their labels), without compiling: the reference "edit size".
	 */
	private void layOutAsEditMode() throws Exception {
		onEdt(() -> window.changeToPNEditionPane());
		flush();
	}

	/** Saving while still compiled must not write the card size either. */
	@Test
	public void savingWhileCompiledWritesTheEditSize() throws Exception {
		layOutAsEditMode();
		Map<String, Dimension> before = nodeSizes();
		compile();
		assertEquals(before, savedSizes());
	}

	private Map<String, Dimension> savedSizes() throws Exception {
		File out = File.createTempFile("node-size-104", ".xml");
		out.deleteOnExit();
		new XMLBIFIO().save(out, net);
		ProbabilisticNetwork reloaded = (ProbabilisticNetwork) new XMLBIFIO().load(out);
		Map<String, Dimension> saved = new LinkedHashMap<>();
		for (Node n : reloaded.getNodes()) {
			saved.put(n.getName(), new Dimension(n.getWidth(), n.getHeight()));
		}
		return saved;
	}

	private void compile() throws Exception {
		onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		// the compile button compiles on a background thread
		CompilationThread.t.join(30000);
		flush();
		assertTrue(window.isCompiled());
	}

	private void backToEdit() throws Exception {
		onEdt(() -> window.getNetWindowCompilation().getEditMode().doClick());
		flush();
	}

	private Map<String, Dimension> shapeSizes() throws Exception {
		Map<String, Dimension> sizes = new LinkedHashMap<>();
		onEdt(() -> {
			for (Node n : net.getNodes()) {
				UShape s = window.getGraphPane().getNodeUShape(n);
				assertNotNull(n.getName(), s);
				assertTrue(s instanceof UShapeProbabilisticNode);
				sizes.put(n.getName(), s.getSize());
			}
		});
		return sizes;
	}

	private Map<String, Dimension> nodeSizes() throws Exception {
		Map<String, Dimension> sizes = new LinkedHashMap<>();
		onEdt(() -> {
			for (Node n : net.getNodes()) {
				sizes.put(n.getName(), new Dimension(n.getWidth(), n.getHeight()));
			}
		});
		return sizes;
	}

	/** Lets pending events (component resized/moved) run. */
	private void flush() throws Exception {
		for (int i = 0; i < 3; i++) {
			onEdt(() -> {
			});
		}
	}

	private static void onEdt(Runnable r) throws Exception {
		SwingUtilities.invokeAndWait(r);
	}
}
