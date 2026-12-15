/**
 * 
 */
package unbbayes.learning.incrementalLearning.gui.extension;

import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.JOptionPane;

import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.BaseIO;
import unbbayes.io.OwnerAwareFileExtensionIODelegator;
import unbbayes.learning.ConstructionController;
import unbbayes.learning.ProbabilisticController;
import unbbayes.learning.incrementalLearning.controller.ILController;
import unbbayes.learning.incrementalLearning.io.ILIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.UnBBayesModuleBuilder;

/**
 * This class converts the Incremental Learning tool to a UnBBayes module
 * plugin. It replaced unbbayes.learning.incrementalLearning.gui.ILBridge, which was
 * removed (issue #376).
 * 
 * @author Shou Matsumoto
 * 
 */
public class IncrementalLearningModule extends UnBBayesModule implements
		UnBBayesModuleBuilder {

	/** What File &gt; Open sees ({@link #getIO()}): it supports no file (#1943). */
	private BaseIO io;

	/** The I/O the wizard chooses, reads and writes networks with ({@link #getNetworkIO()}). */
	private BaseIO networkIO;

	private ILIO incrementalLearningIO;

	private ProbabilisticNetwork pn;

	private File netFileFromUnBBayesFrame = null;

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance()
			.getBundle(
					unbbayes.learning.incrementalLearning.resources.Resources.class
							.getName());

	/**
	 * Default constructor
	 */
	public IncrementalLearningModule() {
		super();
		// the Tools menu shows this name: take it from the resources, in the interface language (#545)
		this.setName(resource.getString("title"));

		// This module is a wizard started from Tools > Incremental Learning: it asks for the
		// network, the frontier set and the new data itself (see #triggerFileChooser(File)). It
		// must not claim any file type, or File > Open asks every user of the plug-in to choose
		// between it and the network editor for each .net file (issue #1943, as #565 for Virtual
		// Evidence Learning). So the I/O File > Open sees delegates to nothing, and the wizard
		// reads and writes networks through its own one.
		this.io = new OwnerAwareFileExtensionIODelegator(this);
		((OwnerAwareFileExtensionIODelegator) this.io).getDelegators().clear();
		this.networkIO = new OwnerAwareFileExtensionIODelegator(this);
		this.incrementalLearningIO = new ILIO();

		this.setVisible(false); // this module should not be visible
	}

	/**
	 * It just triggers a series of file choosers in order to collect the
	 * necessary files to start incremental learning
	 * 
	 * @param netFile :
	 *            the network file (containing BN) to use as a starting point.
	 *            If set to null, a filechooser will be used to collect it from
	 *            user.
	 * @return : the last file used by the system
	 */
	protected File triggerFileChooser(File netFile) {
		// initial test
		if (netFile == null) {
			/* choose the network file */
			netFile = this.incrementalLearningIO.chooseFile(this.getNetworkIO()
					.getSupportedFileExtensions(true), this.resource
					.getString("chooseNetworkFile"));
		}

		/* Obtaining the network from netFile */
		this.pn = this.incrementalLearningIO.getNet(netFile, this.getNetworkIO());

		/* Choose another file, containing enough statistic informations */
		netFile = this.incrementalLearningIO.chooseFile(new String[] { "obj" },
				this.resource.getString("chooseFrontierSet"));

		List ssList = new ArrayList();
		;
		if (netFile != null) {
			ssList = this.incrementalLearningIO.getSuficStatistics(netFile);
		}

		netFile = this.incrementalLearningIO.chooseFile(new String[] { "txt" },
				this.resource.getString("chooseTrainingSet"));
		ConstructionController constructionController = new ConstructionController(
				netFile, pn);

		ILController ilc = new ILController(pn, ssList, constructionController
				.getVariables(), constructionController.getMatrix(),
				constructionController.getVector(), constructionController
						.getCaseNumber(), constructionController.isCompacted());
		ssList = ilc.getFrontierSet();

		/* Gives the probability of each node, and shows the updated network */
		ProbabilisticController learned = new ProbabilisticController(ilc.getListaVariaveis(),
				constructionController.getMatrix(), constructionController
						.getVector(), constructionController.getCaseNumber(),
				this.getUnbbayesFrame().getController(), constructionController
						.isCompacted());
		// save the network shown, with the revised structure and the tables learned from the new data, not
		// the network read at the start: after a structure change its tables no longer fit (#544)
		if (learned.getLearnedNet() != null) {
			this.pn = learned.getLearnedNet();
		}

		netFile = this.incrementalLearningIO.chooseFileToSave(this.getNetworkIO()
				.getSupportedFileExtensions(false), this.resource
				.getString("saveNetworkFile"));
		if (netFile != null) {
			try {
				this.incrementalLearningIO.saveNet(netFile, this.getNetworkIO(), this.pn);
			} catch (IOException e) {
				Debug.println(this.getClass(), "Could not save " + netFile, e);
				JOptionPane.showMessageDialog(this.getUnbbayesFrame(),
						MessageFormat.format(this.resource.getString("saveError"), netFile, e.getMessage()),
						this.resource.getString("title"), JOptionPane.ERROR_MESSAGE);
			}
		}

		File objFile = this.incrementalLearningIO.chooseFileToSave(new String[] { "obj" },
				this.resource.getString("saveFrontierSet"));
		if (objFile != null) {
			this.incrementalLearningIO.makeContFile(ssList, objFile);
		}

		return netFile;
	}

	/**
	 * @param title
	 */
	public IncrementalLearningModule(String title) {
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

	/**
	 * @return an I/O that supports no file, so that File &gt; Open never routes a file to this
	 *         module (issue #1943). The wizard reads and writes networks with
	 *         {@link #getNetworkIO()} instead.
	 */
	public BaseIO getIO() {
		return this.io;
	}

	/**
	 * @return the I/O the wizard chooses, reads and writes networks with: the .net and XMLBIF
	 *         formats. Not exposed as {@link #getIO()}, which File &gt; Open uses (issue #1943).
	 */
	public BaseIO getNetworkIO() {
		return this.networkIO;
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
		}
		
		// free
		unbbayesFrame.getDesktop().remove(this);
		this.dispose();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see javax.swing.JComponent#setVisible(boolean)
	 */
	public void setVisible(boolean flag) {
		// this is allways invisible
		super.setVisible(false);
	}

	/**
	 * @return the I/O used to choose, read and write the network, frontier set and training files.
	 */
	public ILIO getIncrementalLearningIO() {
		return incrementalLearningIO;
	}

	/**
	 * @param incrementalLearningIO the I/O used to choose, read and write the network, frontier
	 *            set and training files (e.g. one that does not show file choosers, in tests).
	 */
	public void setIncrementalLearningIO(ILIO incrementalLearningIO) {
		this.incrementalLearningIO = incrementalLearningIO;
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

}
