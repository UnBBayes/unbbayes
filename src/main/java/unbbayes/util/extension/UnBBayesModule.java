package unbbayes.util.extension;

import java.io.File;
import java.io.IOException;

import javax.swing.JInternalFrame;

import unbbayes.gui.IPersistenceAwareWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.BaseIO;
import unbbayes.io.LoadWarning;

/**
 * Plugins for UnBBayes core is expected to extend this class.
 * 
 * @author Shou Matsumoto
 * @version 16-10-2009
 * 
 */
public abstract class UnBBayesModule extends JInternalFrame implements
		IPersistenceAwareWindow {

	private String moduleID = "UnBBayesModule";

	private UnBBayesFrame unbbayesFrame;

	// This file storage the module in the hard disk
	private File file;

	/**
	 * It is equal to super("Plugin", true, true, true, true);
	 * 
	 * @see JInternalFrame
	 * 
	 */
	public UnBBayesModule() {
		super("Plugin", true, true, true, true);
		this.setVisible(false);
	}

	/**
	 * @param title
	 * @see JInternalFrame
	 */
	public UnBBayesModule(String title) {
		super(title, true, true, true, true);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.IPersistenceAwareWindow#getInternalFrame()
	 */
	public JInternalFrame getInternalFrame() {
		return this;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.IPersistenceAwareWindow#getSavingMessage()
	 */
	public String getSavingMessage() {
		return "Save";
	}

	/**
	 * @see unbbayes.gui.IPersistenceAwareWindow#getSupportedFileExtensions(boolean)
	 * @deprecated use {@link BaseIO#getSupportedFileExtensions(boolean)} from
	 *             {@link IPersistenceAwareWindow#getIO()} instead.
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		if (this.getIO() == null) {
			return new String[0];
		}
		return this.getIO().getSupportedFileExtensions(isLoadOnly);
	}

	/**
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.IPersistenceAwareWindow#getSupportedFilesDescription(boolean)
	 * @deprecated use {@link BaseIO#getSupportedFilesDescription(boolean)}
	 *             from {@link IPersistenceAwareWindow#getIO()} instead.
	 */
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		if (this.getIO() == null) {
			return "";
		}
		return this.getIO().getSupportedFilesDescription(isLoadOnly);
	}

	/**
	 * A window that was read from a file with parts missing overrides this, so that saving does not lose them without the
	 * user knowing (#2223). UnBBayes asks it before the file that was read is written over, also when the window closes or
	 * the program quits, and offers <i>Save as…</i>, <i>Save over it</i> and <i>Cancel</i>.
	 * 
	 * @param format the format that is going to write
	 * @return the question to ask, or null to save without asking, as it must be after a save that worked
	 */
	public String getSaveOverQuestion(BaseIO format) {
		return null;
	}

	/**
	 * Obtains the name of this module.
	 * 
	 * @return the name of this module.
	 */
	public abstract String getModuleName();

	/**
	 * Loads a file into this window. Please, note that the file must be
	 * compatible to this module. File compatibility is checked by 2 possible
	 * ways: by IPersistenceAwareWindow#getSupportedFileExtensions() and/or by
	 * getting the I/O class (IPersistenceAwareWindow#getIO()) and checking
	 * directly using BaseIO#supportsExtension(String).
	 * 
	 * @param file
	 *            : the file to be opened
	 * @return the UnBBayesModule which has the new opened graph. If null, no
	 *         internal frame will be displayed to user.
	 * @throws IOException
	 * @see IPersistenceAwareWindow#getSupportedFileExtensions()
	 * @see IPersistenceAwareWindow#getIO()
	 * @see BaseIO#supportsExtension(String)
	 */
	public abstract UnBBayesModule openFile(File file)
			throws java.io.IOException;

	/**
	 * @return the moduleID
	 */
	public String getModuleID() {
		return moduleID;
	}

	/**
	 * @param moduleID
	 *            the moduleID to set
	 */
	public void setModuleID(String moduleID) {
		this.moduleID = moduleID;
	}

	/**
	 * This is the top frame of UnBBayes, where all inner frames resides. By
	 * accessing this, you can virtually control everything of UnBBayes' GUI.
	 * 
	 * @return the unbbayesFrame
	 */
	public UnBBayesFrame getUnbbayesFrame() {
		return unbbayesFrame;
	}

	/**
	 * This is the top frame of UnBBayes, where all inner frames resides. By
	 * accessing this, you can virtually control everything of UnBBayes' GUI.
	 * 
	 * @param unbbayesFrame
	 *            the unbbayesFrame to set
	 */
	public void setUnbbayesFrame(UnBBayesFrame unbbayesFrame) {
		this.unbbayesFrame = unbbayesFrame;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see java.awt.Component#setName(java.lang.String)
	 */
	public void setName(String name) {
		super.setName(name);
		this.setTitle(name);
	}

	public File getFile() {
		return file;
	}

	public void setFile(File file) {
		this.file = file;
	}

	/**
	 * Gets the non-fatal problems found while loading the file of this module with
	 * {@link #openFile(File)} (issue #116), which the main window shows after opening the file.
	 * Modules that load files should override it, e.g. returning
	 * {@link BaseIO#getLoadWarnings()} of the reader they used.
	 * @return the warnings; empty (the default) if there are none or the module does not report them.
	 * @see LoadWarning
	 */
	public java.util.List<LoadWarning> getLoadWarnings() {
		return java.util.Collections.emptyList();
	}

	/**
	 * @return whether observations were added, changed or removed and no file has that, as saving the model doesn't
	 *         write them (#5022)
	 */
	public boolean hasUnsavedEvidence() {
		return false;
	}

	/** @return whether {@link #saveEvidence()} can write them; if not, closing asks without offering to */
	public boolean canSaveEvidence() {
		return true;
	}

	/** Saves the observations, asking what it needs to. @return whether they were written */
	public boolean saveEvidence() {
		return false;
	}

	/**
	 * Tells whether closing this window would lose something the user changed (#2908). The main window asks before it
	 * closes such a window or quits, and saves it as File &gt; Save does. A module that can be edited should override it.
	 * Evidence and results that are never saved are not changes.
	 * <p>
	 * It is called on the event dispatch thread when the user closes the window or quits, so it should be quick. If it
	 * throws an exception, the main window asks.
	 * @return true if there are unsaved changes; false (the default) if there are none or the module does not know.
	 */
	public boolean hasUnsavedChanges() {
		return false;
	}

}
