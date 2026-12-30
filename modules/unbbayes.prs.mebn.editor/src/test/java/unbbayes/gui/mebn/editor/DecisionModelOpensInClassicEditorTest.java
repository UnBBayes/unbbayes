package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Dialog;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.prs.Node;
import unbbayes.controller.ConfigurationsController;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;
import unbbayes.util.extension.UnBBayesModule;

/**
 * A model with a plug-in's node that the new editor can't edit, such as MEDG's decision and utility nodes, opens in the classic
 * editor (#2218). MEDG's own module tests that its nodes are such nodes, and that opening and saving one of its models keeps them.
 */
public class DecisionModelOpensInClassicEditorTest {

	@Test
	public void aModelWithAClassicOnlyNodeNeedsTheClassicEditor() {
		assertFalse(MEBNEditorWindow.needsClassicEditor(model(false)));
		assertTrue(MEBNEditorWindow.needsClassicEditor(model(true)));
	}

	@Test
	public void suchAModelOpensInAWindowOfTheClassicEditor() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		MultiEntityBayesianNetwork model = model(true);
		File file = new File("decisions.ubf");
		SwingUtilities.invokeAndWait(() -> {
			UnBBayesModule opened = new MEBNEditorWindow().open(model, file);
			assertTrue(opened.getClass().getName(), opened instanceof MEBNNetworkWindow);
			assertSame(model, ((MEBNNetworkWindow) opened).getMultiEntityBayesianNetwork());
			assertSame(file, ((MEBNNetworkWindow) opened).getFile());
			assertTrue("in the recent files, as any model", ConfigurationsController.getInstance().getConfigurations()
					.getPreviewOpenFiles().contains(file.toString()));
			opened.dispose();
		});
		closeMessages();
	}

	/** The message that says why is modal and comes after the step that opened the window; a test mustn't leave it up. */
	static void closeMessages() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			for (Window window : Window.getWindows()) {
				if (window instanceof Dialog && window.isShowing()) {
					window.dispose();
				}
			}
		});
	}

	private static MultiEntityBayesianNetwork model(boolean classicOnly) {
		MultiEntityBayesianNetwork model = new MultiEntityBayesianNetwork("model");
		MFrag first = new MFrag("Weather", model);
		model.addDomainMFrag(first);
		first.addResidentNode(new ResidentNode("Rain", first));
		// in another MFrag than the one that shows: the classic window can draw only nodes of plug-ins that are installed
		MFrag second = new MFrag("Trip", model);
		model.addDomainMFrag(second);
		second.addResidentNode(classicOnly ? new ClassicOnlyNode("Go", second) : new ResidentNode("Go", second));
		model.setCurrentMFrag(first);
		return model;
	}

	/** Stands for a decision node: a plug-in's node that gets no context from the new editor. */
	static class ClassicOnlyNode extends ResidentNode implements IMEBNPluginNode {
		private static final long serialVersionUID = 1L;

		ClassicOnlyNode(String name, MFrag mfrag) {
			super(name, mfrag);
		}

		@Override
		public void setMediator(IMEBNMediator mediator) { }

		@Override
		public void onAddToMFrag(MFrag mfrag) { }

		@Override
		public Node getNode() {
			return this;
		}
	}
}
