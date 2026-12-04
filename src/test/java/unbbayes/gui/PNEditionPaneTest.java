package unbbayes.gui;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;
import org.junit.runner.RunWith;

import unbbayes.gui.util.SplitToggleButton;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Tests for the edit-mode toolbar of {@link PNEditionPane}. Runs on the event dispatch
 * thread, so the window's own layout cannot run in the middle of a test (issue #64).
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class PNEditionPaneTest {

	/**
	 * usePluginNodeType(dto, false) puts the type's icon and description on the split
	 * button's main half without selecting it; with true it also selects it. Uses a stub
	 * type, so it does not depend on which plug-ins the test classpath loads.
	 */
	@Test
	public void usePluginNodeTypeShowsIconWithoutSelecting() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		NetworkWindow window = new NetworkWindow(net);
		PNEditionPane.ToolBarEdition toolbar = window.getNetWindowEdition().getTbEdition();
		unbbayes.util.extension.dto.impl.NodeDto dto = unbbayes.util.extension.dto.impl.NodeDto.newInstance();
		dto.setName("Stub");
		dto.setDescription("Stub node type");
		dto.setIcon(new javax.swing.ImageIcon(new java.awt.image.BufferedImage(16, 16,
				java.awt.image.BufferedImage.TYPE_INT_ARGB)));

		toolbar.usePluginNodeType(dto, false);
		SplitToggleButton split = toolbar.getBtnAddPluginButton();
		org.junit.Assert.assertSame(dto.getIcon(), split.getMainButton().getIcon());
		org.junit.Assert.assertEquals("Stub node type", split.getMainButton().getToolTipText());
		assertTrue("showing a type must not select it", !split.getMainButton().isSelected());

		toolbar.usePluginNodeType(dto, true);
		assertTrue("picking a type from the menu selects it", split.getMainButton().isSelected());
	}

	/**
	 * Visual review: the plug-in node split button was an empty box with only an arrow until
	 * a type was picked from its menu. When plug-in node types are loaded (the test classpath
	 * has the ProbabilisticNodePluginStub plug-in), its main half must show the first type's
	 * icon and description, without being selected.
	 */
	@Test
	public void pluginSplitButtonShowsFirstNodeType() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		NetworkWindow window = new NetworkWindow(net);
		SplitToggleButton split = window.getNetWindowEdition().getTbEdition().getBtnAddPluginButton();
		if (split.getMenu().getComponentCount() == 0) {
			// no plug-in node types loaded: the button is hidden, nothing to show
			assertTrue(!split.isVisible());
			return;
		}
		assertNotNull("main half shows an icon", split.getMainButton().getIcon());
		assertNotNull("main half has a tooltip", split.getMainButton().getToolTipText());
		assertTrue("showing a type must not select it", !split.getMainButton().isSelected());
	}
}
