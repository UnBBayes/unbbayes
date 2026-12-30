package unbbayes.learning.gui.extension;

import java.awt.Desktop;
import java.awt.Dimension;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JOptionPane;

import unbbayes.gui.PageWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.BaseIO;
import unbbayes.learning.gui.page.LearningPage;
import unbbayes.learning.gui.page.PageResources;
import unbbayes.learning.gui.page.StartTask;
import unbbayes.prs.Graph;
import unbbayes.util.extension.UnBBayesModule;

/**
 * The tab of the new window that has the Learning page (#1155). It is a {@link PageWindow}: there is nothing in it to
 * save, and only one is open.
 */
public class LearningPageModule extends UnBBayesModule implements PageWindow {

	private static final long serialVersionUID = 1L;

	/** Opens a data file and learns from it, or fails with why it couldn't. */
	private final Runnable chooseData;

	private final ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), Locale.getDefault(),
			PageResources.class.getClassLoader());

	private LearningPage page;

	LearningPageModule(String name, Runnable chooseData) {
		this.chooseData = chooseData;
		setName(name);
	}

	@Override
	public void setUnbbayesFrame(UnBBayesFrame unbbayesFrame) {
		super.setUnbbayesFrame(unbbayesFrame);
		StartTask network = new StartTask("network", words.getString("learnNetworkTitle"),
				words.getString("learnNetworkText"), words.getString("chooseData"), LearningPage.networkPicture(), () -> {
					try {
						chooseData.run();
					} catch (Throwable t) {
						showError(t);
					}
				});
		page = new LearningPage(words, Collections.singletonList(network), () -> browse(words.getString("helpAddress")));
		page.addPropertyChangeListener(LearningPage.TITLE, e -> setTitle(page.getTitle()));
		setTitle(page.getTitle());
		setContentPane(page);
		setResizable(true);
		setClosable(true);
		setMaximizable(true);
		Dimension room = unbbayesFrame.getDesktop().getSize();
		setSize(room.width > 0 ? room.width : 900, room.height > 0 ? room.height : 600);
		setVisible(true);
		moveToFront();
		try {
			setSelected(true);
		} catch (java.beans.PropertyVetoException e) {
			// another window keeps the focus
		}
	}

	/** @return the page */
	public LearningPage getPage() {
		return page;
	}

	@Override
	public String getSaveOffReason() {
		return words.getString("saveOff");
	}

	@Override
	public String getModuleName() {
		return getName();
	}

	/** Files are opened by {@link LearningModule}, not by the page. */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		return new LearningModule().openFile(file);
	}

	@Override
	public BaseIO getIO() {
		return null;
	}

	@Override
	public Graph getPersistingGraph() {
		return null;
	}

	private void browse(String address) {
		try {
			Desktop.getDesktop().browse(new URI(address));
		} catch (Exception e) {
			JOptionPane.showMessageDialog(getUnbbayesFrame(), address);
		}
	}

	private void showError(Throwable t) {
		t.printStackTrace();
		JOptionPane.showMessageDialog(getUnbbayesFrame(), t.getMessage(),
				unbbayes.util.ResourceController.newInstance()
						.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString("error"),
				JOptionPane.ERROR_MESSAGE);
	}
}
