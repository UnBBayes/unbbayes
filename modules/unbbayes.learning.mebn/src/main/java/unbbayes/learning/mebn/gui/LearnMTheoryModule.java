package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JInternalFrame;

import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.BaseIO;
import unbbayes.prs.Graph;
import unbbayes.learning.mebn.gui.resources.Resources;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.UnBBayesModuleBuilder;

/**
 * Tools → "Learn MTheory from data... (preview)" (#2582, MEBN Learning 0.2.0; Uber TL's ruling A on #2582). Like the
 * Learning plug-in's modules it has no window of its own: when UnBBayes hands it the frame it opens
 * {@link LearnMTheoryDialog}, starting from the MTheory of the active MEBN window if there is one, and leaves.
 */
public class LearnMTheoryModule extends UnBBayesModule implements UnBBayesModuleBuilder {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle resource;

	public LearnMTheoryModule() {
		super();
		resource = bundle();
		setName(resource.getString("menuItem"));
		setVisible(false);
	}

	/** @return the plug-in's strings in the user's language, loaded through the plug-in's class loader */
	static ResourceBundle bundle() {
		return ResourceController.newInstance().getBundle(Resources.class.getName(), Locale.getDefault(),
				LearnMTheoryModule.class.getClassLoader());
	}

	@Override
	public String getModuleName() {
		return getName();
	}

	/** No file type is delegated to this module; File → Open never calls it. */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		return this;
	}

	/** No I/O: UnBBayesFrame then gives the module no File → Open filter (#565). */
	public BaseIO getIO() {
		return null;
	}

	/** Nothing to save. */
	public Graph getPersistingGraph() {
		return null;
	}

	@Override
	public UnBBayesModule buildUnBBayesModule() {
		return this;
	}

	@Override
	public void setUnbbayesFrame(UnBBayesFrame unbbayesFrame) {
		super.setUnbbayesFrame(unbbayesFrame);
		if (unbbayesFrame == null) {
			return;
		}
		File initial = activeUbf(unbbayesFrame);
		unbbayesFrame.getDesktop().remove(this);
		dispose();
		new LearnMTheoryDialog(unbbayesFrame, resource, new ProgramLocator(), initial).setVisible(true);
	}

	/** @return the .ubf file of the selected window, or null */
	static File activeUbf(UnBBayesFrame frame) {
		JInternalFrame selected = frame.getDesktop().getSelectedFrame();
		if (selected instanceof UnBBayesModule) {
			File f = ((UnBBayesModule) selected).getFile();
			if (f != null && f.getName().toLowerCase(Locale.ROOT).endsWith(".ubf")) {
				return f;
			}
		}
		return null;
	}
}
