package unbbayes.prs.mebn;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.io.File;
import java.util.Collection;
import java.util.HashSet;

import javax.swing.JFrame;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;

public class OrganizeNodesTest {

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
	}

	@AfterClass
	public static void tearDownAfterClass() throws Exception {
	}
	

	@Test
	public final void test() throws Exception {
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File(getClass().getResource("/NodePositioning.owl").toURI()));
		

		// reuse GUI methods instead
		MEBNController controller = new MEBNController(mebn, new MEBNNetworkWindow(mebn));
		NetworkWindow window = controller.getScreen();
		window.setVisible(false);
		
		
		controller.organizeAllNodes(400);
		
		if (Boolean.parseBoolean(System.getenv("eclipse_IDE"))) {
			JFrame frame = new JFrame();
			frame.add(window);
			frame.setVisible(true);
			window.setVisible(true);
			frame.setPreferredSize(new Dimension(800,600));
			frame.setSize(frame.getPreferredSize());
			frame.pack();
			frame.setExtendedState(frame.getExtendedState() | JFrame.MAXIMIZED_BOTH);
		}
		
		assertTrue(mebn.getMFragList().size() > 0);
		
		// assert that nodes were moved
		for (MFrag mfrag : mebn.getMFragList()) {
			Collection<Node> nodes = new HashSet<>();
			nodes.addAll(mfrag.getResidentNodeList());
			nodes.addAll(mfrag.getInputNodeList());
			nodes.addAll(mfrag.getContextNodeList());
			nodes.addAll(mfrag.getOrdinaryVariableList());
			boolean isZero = true;
			for (Node node : nodes) {
				if (node.getPosition().getY() > 10
						|| node.getPosition().getX() > 10) {
					isZero = false;
				}
			}
			assertFalse(isZero);
		}
		
	}


}
