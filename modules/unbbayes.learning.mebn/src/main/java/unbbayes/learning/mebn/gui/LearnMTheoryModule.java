package unbbayes.learning.mebn.gui;

import java.beans.PropertyVetoException;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JDesktopPane;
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
 * {@link LearnMTheoryDialog}, starting from the MTheory of the selected MEBN window if there is one, and leaves.
 */
public class LearnMTheoryModule extends UnBBayesModule implements UnBBayesModuleBuilder {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle resource;

	/** The window that was selected before this module was, or null. */
	private JInternalFrame previous;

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
		File initial = leaveDesktop(unbbayesFrame.getDesktop());
		new LearnMTheoryDialog(unbbayesFrame, resource, new ProgramLocator(), initial).setVisible(true);
	}

	/**
	 * UnBBayesFrame.addWindow puts this module on the desktop, which selects it, before {@link #setUnbbayesFrame} runs. The desktop's selected
	 * window is then the module itself, so the one before it is remembered here (#2712).
	 */
	@Override
	public void setSelected(boolean selected) throws PropertyVetoException {
		JInternalFrame current = selected && getDesktopPane() != null ? getDesktopPane().getSelectedFrame() : null;
		if (current != null && current != this) { // Swing selects a window more than once while it is added, also when none is selected
			previous = current;
		}
		super.setSelected(selected);
	}

	/**
	 * Takes this module off the desktop and selects the window that was selected before it.
	 *
	 * @return that window's .ubf file, or null
	 */
	File leaveDesktop(JDesktopPane desktop) {
		JInternalFrame window = previous;
		previous = null;
		desktop.remove(this);
		dispose();
		if (window != null && window.getDesktopPane() == desktop) {
			try {
				window.setSelected(true);
			} catch (PropertyVetoException e) {
				// it stays unselected; its file is still the one to fill in
			}
		}
		return ubf(window);
	}

	/** @return the window's .ubf file, or null */
	private static File ubf(JInternalFrame window) {
		if (window instanceof UnBBayesModule) {
			File f = ((UnBBayesModule) window).getFile();
			if (f != null && f.getName().toLowerCase(Locale.ROOT).endsWith(".ubf")) {
				return f;
			}
		}
		return null;
	}
}
