package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.controller.NetworkController;
import unbbayes.controller.mebn.MFragCommands;
import unbbayes.controller.mebn.ModelController;
import unbbayes.draw.UShape;
import unbbayes.gui.GraphAction;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.ArgumentNodeAlreadySetException;
import unbbayes.prs.mebn.exception.CycleFoundException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;
import unbbayes.util.mebn.extension.manager.MEBNPluginNodeManager;

/**
 * {@link MEBNGraphPane} works in a window that isn't the classic editor's (#2959): it edits through the commands it
 * is given, and its controller has no {@link NetworkWindow}.
 */
public class CanvasWithoutWindowTest {

	/** The least a new window needs: the model's commands, and a list of what is selected. */
	private static class Editor extends NetworkController implements MFragCommands {
		private final ModelController model = new ModelController(new MultiEntityBayesianNetwork("Shop"));
		private final List<Node> selected = new ArrayList<>();

		public Graph getGraph() {
			return getCurrentMFrag();
		}

		public NetworkWindow getScreen() {
			return null;
		}

		public void selectNode(Node node) {
			selected.add(node);
		}

		public void unselectAll() {
			selected.clear();
		}

		public Node getSelectedNode() {
			return selected.isEmpty() ? null : selected.get(selected.size() - 1);
		}

		public boolean insertEdge(Edge edge) throws Exception {
			return model.insertEdge(edge);
		}

		public void deleteSelected(Object node) {
			model.delete(node);
		}

		public MFrag getCurrentMFrag() {
			return model.getModel().getCurrentMFrag();
		}

		public void insertDomainMFrag() {
			model.insertMFrag();
		}

		public Node insertContextNode(double x, double y) throws MFragDoesNotExistException {
			return model.insertContextNode(x, y);
		}

		public Node insertResidentNode(double x, double y) throws MFragDoesNotExistException {
			return model.insertResidentNode(x, y);
		}

		public Node insertInputNode(double x, double y) throws MFragDoesNotExistException {
			return model.insertInputNode(x, y);
		}

		public OrdinaryVariable insertOrdinaryVariable(double x, double y) throws MFragDoesNotExistException {
			return model.insertOrdinaryVariable(x, y);
		}

		public void setInputInstanceOf(InputNode input, ResidentNode resident)
				throws CycleFoundException, OVDontIsOfTypeExpected, ArgumentNodeAlreadySetException {
			input.setInputInstanceOf(resident);
		}

		public void updateArgumentsOfObject(Object node) {
		}

		public MEBNPluginNodeManager getPluginNodeManager() {
			return null;
		}
	}

	@Test
	public void theCanvasEditsAndSelectsWithoutTheClassicWindow() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			Editor editor = new Editor();
			editor.insertDomainMFrag();
			MEBNGraphPane canvas = new MEBNGraphPane(editor, new JViewport(), editor);
			assertNull(editor.getScreen());

			List<Node> nodes = new ArrayList<>();
			for (GraphAction tool : Arrays.asList(GraphAction.CREATE_RESIDENT_NODE, GraphAction.CREATE_INPUT_NODE,
					GraphAction.CREATE_CONTEXT_NODE, GraphAction.CREATE_ORDINARYVARIABLE_NODE)) {
				canvas.setAction(tool);
				canvas.mouseClicked(new MouseEvent(canvas, MouseEvent.MOUSE_CLICKED, 0, InputEvent.BUTTON1_DOWN_MASK,
						100 + 100 * nodes.size(), 90, 1, false, MouseEvent.BUTTON1));
				Node node = editor.getSelectedNode();
				assertNotNull(tool + " draws the node", canvas.getNodeUShape(node));
				nodes.add(node);
			}
			assertEquals(nodes, editor.getCurrentMFrag().getNodes());
			assertTrue(canvas.insertEdge(new Edge(nodes.get(1), nodes.get(0))));

			// the canvas tells the editor what is selected. Drawing it again from the model needs a core newer than
			// the 4.49.0 this module is built on: GraphPaneWithoutWindowTest covers it there
			canvas.setShapeStateAll(UShape.STATE_NONE, null);
			canvas.getNodeUShape(nodes.get(0)).setState(UShape.STATE_SELECTED, null);
			canvas.onSelectionChanged();
			canvas.onShapeChanged(canvas.getNodeUShape(nodes.get(0)));
			assertEquals(Arrays.asList(nodes.get(0)), editor.selected);

			Node copy = canvas.addClonedNode(nodes.get(0), 20, 30);
			assertSame(copy, editor.getSelectedNode());
			assertEquals(5, editor.getCurrentMFrag().getNodes().size());

			canvas.onShapeDeleted(canvas.getNodeUShape(copy));
			assertEquals(nodes, editor.getCurrentMFrag().getNodes());
		});
	}
}
