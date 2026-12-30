/**
 * 
 */
package unbbayes.learning.gui.extension;

import java.awt.Desktop;
import java.awt.Dimension;
import java.beans.PropertyVetoException;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JDesktopPane;
import javax.swing.JFileChooser;
import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;

import unbbayes.controller.FileHistoryController;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.WindowStyle;
import unbbayes.io.BaseIO;
import unbbayes.io.OwnerAwareFileExtensionIODelegator;
import unbbayes.learning.ConstructionController;
import unbbayes.learning.gui.page.LearningPage;
import unbbayes.learning.gui.page.PageResources;
import unbbayes.learning.gui.page.StartTask;
import unbbayes.learning.io.LearningDataSetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.UnBBayesModuleBuilder;

/**
 * This class converts the Learning tool to a UnBBayes module
 * 
 * @author Shou Matsumoto
 * 
 */
public class LearningModule extends UnBBayesModule implements
		UnBBayesModuleBuilder {

	private BaseIO io;

	private ProbabilisticNetwork pn;

	private File netFileFromUnBBayesFrame = null;
	
	private ResourceBundle resource = null;

	/** The Learning page, when this module is a tab of the new window; else null. */
	private LearningPage page;

	/**
	 * Default constructor
	 */
	public LearningModule() {
		super();
		
		this.resource = unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName());
		
		this.setName(this.resource.getString("learningItem"));
		
		// setting up the i/o classes used by UnBBayesFrame
		// This is done in order to notify UnBBayes' core that TXT files must be delegated to this module
		this.io = new OwnerAwareFileExtensionIODelegator(this);
		
		// filling the content of OwnerAwareFileExtensionIODelegator with LearningDataSetIO (a txt-aware IO).
		((OwnerAwareFileExtensionIODelegator)this.io).getDelegators().clear();
		((OwnerAwareFileExtensionIODelegator)this.io).getDelegators().add(new LearningDataSetIO());

		this.setVisible(false); // this module should not be visible
	}

	/**
	 * It just triggers a series of file choosers in order to collect the
	 * necessary files to start learning.
	 * Please, note that at this point {@link #getUnbbayesFrame()} must
	 * return a non-null value;
	 * 
	 * @param dataSetFile :
	 *            the set of data to use as a starting point.
	 *            If set to null, a filechooser will be used to collect it from
	 *            user.
	 * @return : the last file used by the system
	 */
	protected File triggerFileChooser(File dataSetFile) {
		
		// initial test
		if (dataSetFile == null) {
			// retrieve/store file history
			FileHistoryController fileHistoryController = FileHistoryController.getInstance();

			// choose the data file
			String[] nets = new String[] { "txt", "csv" }; // CSV with a header row too (#1084)
			JFileChooser chooser = new JFileChooser(fileHistoryController.getCurrentDirectory());
			chooser.setMultiSelectionEnabled(false);
			chooser.addChoosableFileFilter(new SimpleFileFilter(nets,
					resource.getString("textFileFilter")));
			
			int option = chooser.showOpenDialog(getUnbbayesFrame());
			if (option == JFileChooser.APPROVE_OPTION) {
				// user has chosen a data set
				dataSetFile = chooser.getSelectedFile();
				// store file history
				fileHistoryController.setCurrentDirectory(chooser.getCurrentDirectory());
			} else {
				// user has cancelled
				return null;	
			}
		}

		// trigger learning
		new ConstructionController(dataSetFile, getUnbbayesFrame().getController());

		return dataSetFile;
	}

	/**
	 * @param title
	 */
	public LearningModule(String title) {
		this();
		this.setTitle(title);
		this.setName(title);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.UnBBayesModule#getModuleName()
	 */
	public String getModuleName() {
		return this.getName();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.UnBBayesModule#openFile(java.io.File)
	 */
	public UnBBayesModule openFile(File file) throws IOException {
		this.setNetFileFromUnBBayesFrame(file);
		// after some time, #setUnBBayesFrame will be called and file choosers
		// will be triggered.
		return this;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.UnBBayesModuleBuilder#buildUnBBayesModule()
	 */
	public UnBBayesModule buildUnBBayesModule() {
		return this;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.IPersistenceAwareWindow#getIO()
	 */
	public BaseIO getIO() {
		return this.io;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.IPersistenceAwareWindow#getPersistingGraph()
	 */
	public Graph getPersistingGraph() {
		return this.pn;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.UnBBayesModule#setUnbbayesFrame(unbbayes.gui.UnBBayesFrame)
	 */
	public void setUnbbayesFrame(UnBBayesFrame unbbayesFrame) {
		super.setUnbbayesFrame(unbbayesFrame);
		// the new window shows one page in a tab (#1155); a data file that was opened goes straight on, as before
		if (unbbayesFrame != null && WindowStyle.current() == WindowStyle.NEW && this.getNetFileFromUnBBayesFrame() == null) {
			showPage();
			return;
		}
		try {
			// this is a workaround to trigger file choosers only when we know
			// UnBBayesFrame is available.
			if (this.getUnbbayesFrame() != null) {
				// if openFile was called once, getNetFileFromUnBBayesFrame will
				// return non-null value.
				triggerFileChooser(this.getNetFileFromUnBBayesFrame());
			}
		} catch (Throwable t) {
			t.printStackTrace();
			JOptionPane.showMessageDialog(getUnbbayesFrame(), 
					t.getMessage(), 
					resource.getString("error"), 
					JOptionPane.ERROR_MESSAGE); 
		}
		
		// free
		unbbayesFrame.getDesktop().remove(this);
		this.dispose();
	}

	/** Puts the page in this window's tab, or brings the tab that already has it to the front. */
	private void showPage() {
		JDesktopPane desktop = getUnbbayesFrame().getDesktop();
		for (JInternalFrame other : desktop.getAllFrames()) {
			if (other instanceof LearningModule && other != this && ((LearningModule) other).page != null) {
				desktop.remove(this);
				dispose();
				front(other);
				return;
			}
		}
		ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), Locale.getDefault(),
				PageResources.class.getClassLoader());
		StartTask network = new StartTask("network", words.getString("learnNetworkTitle"),
				words.getString("learnNetworkText"), words.getString("chooseData"), LearningPage.networkPicture(), () -> {
					try {
						triggerFileChooser(null);
					} catch (Throwable t) {
						showError(t);
					}
				});
		page = new LearningPage(words, Collections.singletonList(network), () -> browse(words.getString("helpAddress")));
		page.addPropertyChangeListener(LearningPage.TITLE, e -> setTitle(page.getTitle()));
		setTitle(page.getTitle());
		// Save stays off in this tab: there is no network to save here
		putClientProperty(UnBBayesModule.SAVE_OFF, words.getString("saveOff"));
		setContentPane(page);
		setResizable(true);
		setClosable(true);
		setMaximizable(true);
		Dimension room = desktop.getSize();
		setSize(room.width > 0 ? room.width : 900, room.height > 0 ? room.height : 600);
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
			// another window keeps the focus
		}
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
		JOptionPane.showMessageDialog(getUnbbayesFrame(), t.getMessage(), resource.getString("error"),
				JOptionPane.ERROR_MESSAGE);
	}

	/** @return the page, or null when this module is not a tab */
	public LearningPage getPage() {
		return page;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see javax.swing.JComponent#setVisible(boolean)
	 */
	public void setVisible(boolean flag) {
		// invisible, unless this module has the page
		super.setVisible(flag && page != null);
	}

	/**
	 * @return the netFileFromUnBBayesFrame
	 */
	public File getNetFileFromUnBBayesFrame() {
		return netFileFromUnBBayesFrame;
	}

	/**
	 * @param netFileFromUnBBayesFrame
	 *            the netFileFromUnBBayesFrame to set
	 */
	public void setNetFileFromUnBBayesFrame(File netFileFromUnBBayesFrame) {
		this.netFileFromUnBBayesFrame = netFileFromUnBBayesFrame;
	}

	/**
	 * @return the resource
	 */
	public ResourceBundle getResource() {
		return resource;
	}

	/**
	 * @param resource the resource to set
	 */
	public void setResource(ResourceBundle resource) {
		this.resource = resource;
	}
	
}
