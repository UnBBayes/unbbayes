package unbbayes.learning.mebn.gui;

import java.awt.Desktop;
import java.awt.Dimension;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyVetoException;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;

import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.BaseIO;
import unbbayes.learning.mebn.gui.resources.Resources;
import unbbayes.prs.Graph;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.UnBBayesModuleBuilder;

/**
 * <i>Tools &gt; MEBN Learning…</i> (#3017): an inner window of UnBBayes, like the MEBN editor, around a {@link LearningWindow}. There is one; choosing the
 * menu item again brings it to the front.
 */
public class LearningModule extends UnBBayesModule implements UnBBayesModuleBuilder, WindowHost {

	private static final long serialVersionUID = 1L;

	/** The design's size; smaller when UnBBayes' window is. */
	private static final Dimension SIZE = new Dimension(1200, 760);

	private final ResourceBundle words = bundle();
	private LearningWindow window;

	public LearningModule() {
		setName(words.getString("windowMenuItem"));
		setTitle(words.getString("windowTitle"));
		setResizable(true);
		setClosable(true);
		setMaximizable(true);
		setIconifiable(true);
	}

	/** @return the plug-in's strings in the user's language, loaded through the plug-in's class loader */
	static ResourceBundle bundle() {
		return ResourceController.newInstance().getBundle(Resources.class.getName(), Locale.getDefault(), LearningModule.class.getClassLoader());
	}

	@Override
	public String getModuleName() {
		return getName();
	}

	/** No file type is delegated to this module; File &gt; Open never calls it. */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		return this;
	}

	/** No I/O: UnBBayesFrame then gives the module no File &gt; Open filter (#565). */
	public BaseIO getIO() {
		return null;
	}

	/** Nothing to save: a run is its folder. */
	public Graph getPersistingGraph() {
		return null;
	}

	/** A new one each time: the framework may keep the builder, and a closed window can't be opened again. */
	@Override
	public UnBBayesModule buildUnBBayesModule() {
		return new LearningModule();
	}

	@Override
	public void setUnbbayesFrame(UnBBayesFrame frame) {
		super.setUnbbayesFrame(frame);
		if (frame == null || window != null) {
			return;
		}
		JDesktopPane desktop = frame.getDesktop();
		for (JInternalFrame other : desktop.getAllFrames()) {
			if (other instanceof LearningModule && other != this) {
				desktop.remove(this);
				dispose();
				front(other);
				((LearningModule) other).window.refresh();
				return;
			}
		}
		window = new LearningWindow(words, this, new ProgramLocator(), new RunFolders());
		AskCommand.sweep();
		window.addPropertyChangeListener(LearningWindow.TITLE, new PropertyChangeListener() {
			public void propertyChange(PropertyChangeEvent e) {
				setTitle(window.getTitle());
			}
		});
		addInternalFrameListener(new InternalFrameAdapter() {
			@Override
			public void internalFrameActivated(InternalFrameEvent e) {
				window.refresh(); // a check may have run, or the program been installed, since
			}

			@Override
			public void internalFrameClosed(InternalFrameEvent e) {
				window.close();
			}
		});
		setContentPane(window);
		Dimension room = desktop.getSize();
		setSize(room.width > 0 ? Math.min(SIZE.width, room.width) : SIZE.width, room.height > 0 ? Math.min(SIZE.height, room.height) : SIZE.height);
		setVisible(true);
		front(this);
	}

	private static void front(JInternalFrame frame) {
		try {
			if (frame.isIcon()) {
				frame.setIcon(false);
			}
			frame.moveToFront();
			frame.setSelected(true);
		} catch (PropertyVetoException e) {
			// another window keeps the focus; nothing to do
		}
	}

	/** @return the content of the window, or null before it is on the desktop */
	LearningWindow getWindow() {
		return window;
	}

	// ---- WindowHost

	@Override
	public File openMTheory() {
		return openMTheory(getUnbbayesFrame().getDesktop());
	}

	/** @return the .ubf file of the topmost window that has one, or null */
	static File openMTheory(JDesktopPane desktop) {
		for (JInternalFrame f : desktop.getAllFrames()) { // the topmost first
			File file = f instanceof UnBBayesModule ? ((UnBBayesModule) f).getFile() : null;
			if (file != null && file.getName().toLowerCase(Locale.ROOT).endsWith(".ubf")) {
				return file;
			}
		}
		return null;
	}

	/** For a program older than this window, which can't describe a model: the dialog of 0.2.0 asks nothing of it that it can't do. */
	@Override
	public void checkLearner(File mtheory) {
		new LearnMTheoryDialog(getUnbbayesFrame(), words, new ProgramLocator(), mtheory).setVisible(true);
	}

	@Override
	public void showCheck(RunFolder folder, String name) {
		new ResultsView(getUnbbayesFrame(), words).showModels(folder, name);
	}

	@Override
	public void openLearned(File ubf, String name) {
		new ResultsView(getUnbbayesFrame(), words).openLearned(ubf, name);
	}

	@Override
	public void browse(String url) {
		try {
			Desktop.getDesktop().browse(new URI(url));
		} catch (IOException e) {
			tellAddress(url);
		} catch (URISyntaxException e) {
			tellAddress(url);
		} catch (UnsupportedOperationException e) {
			tellAddress(url);
		}
	}

	@Override
	public void openFolder(File dir) {
		try {
			Desktop.getDesktop().open(dir);
			return;
		} catch (IOException e) {
			// told below
		} catch (IllegalArgumentException e) {
			// it is gone
		} catch (UnsupportedOperationException e) {
			// there is no file manager to ask
		}
		JOptionPane.showInputDialog(this, words.getString("folderAddress"), getTitle(), JOptionPane.INFORMATION_MESSAGE, null, null, dir.getPath());
	}

	/** Without a browser to open, the user can still copy the address. */
	private void tellAddress(String url) {
		JOptionPane.showInputDialog(this, words.getString("openAddress"), getTitle(), JOptionPane.INFORMATION_MESSAGE, null, null, url);
	}
}
