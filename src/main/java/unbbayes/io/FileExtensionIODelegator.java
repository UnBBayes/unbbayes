/**
 * 
 */
package unbbayes.io;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unbbayes.util.Debug;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Graph;

/**
 * This class delegates to a specified IO class by comparing the file extensions,
 * using {@link BaseIO#supportsExtension(String)}.
 * @author Shou Matsumoto
 *
 */
public class FileExtensionIODelegator implements BaseIO {

	private List<BaseIO> delegators;
	
	private String name = "Delegator by file extension";
	
	/** The I/O that was used by the last call of {@link #load(File)}, or null (issue #116). */
	private BaseIO lastLoadIO;
	/** The file of that call. */
	private File lastLoadFile;

	/** The file and writer of the last save by this delegator, until the next load. */
	private File lastSaveFile;
	private BaseIO lastSaveIO;

	/** See {@link #setKeepingFormat}. */
	private boolean keepingFormat;
	/** Whether the reader of that call was picked by the file's content, among several. */
	private boolean pickedByContent;

	/**
	 * Default constructor is not public. Use {@link #newInstance()} instead.
	 * @deprecated
	 */
	protected FileExtensionIODelegator() {
		this.setDelegators(new ArrayList<BaseIO>());
	}
	
	/**
	 * Constructor method.
	 * @return {@link unbbayes.io.extension.jpf.PluginAwareFileExtensionIODelegator}.
	 */
	public static FileExtensionIODelegator newInstance() {
//		FileExtensionIODelegator ret = PluginAwareFileExtensionIODelegator.newInstance();
		return new FileExtensionIODelegator();
	}
	
	/**
	 * Since this class is a delegator to another IO class, there can be more
	 * than one compatible IO for a given file. This method returns all compatible
	 * IO classes for a given file.
	 * @param file
	 * @param use true if it must return the IO classes for loading a file. Use "false" if it
	 * is for saving a file.
	 * @return
	 */
	public List<BaseIO> getCompatibleIOs(File file, boolean isLoadOnly) {
		// find all compatible IO classes
		List<BaseIO> compatibleIOs = new ArrayList<BaseIO>();
		
		for (BaseIO io : this.getDelegators()) {
			if (io.supports(file, isLoadOnly)) {
				compatibleIOs.add(io);
			}
		}
		
		return compatibleIOs;
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.BaseIO#load(java.io.File)
	 */
	public Graph load(File input) throws LoadException, IOException {
		this.lastLoadIO = null;
		this.lastLoadFile = input;
		this.lastSaveFile = null;
		this.pickedByContent = false;
		if (this.getDelegators() == null || input == null) {
			throw new LoadException();
		}
		
		// find all compatible IO classes
		List<BaseIO> compatibleIOs = this.getCompatibleIOs(input, true);
		
		if (compatibleIOs.size() == 1) {
			// there is only one compatible IO. Use it.
			this.lastLoadIO = compatibleIOs.iterator().next();
			return this.lastLoadIO.load(input);
		} else if (compatibleIOs.size() > 1) {
			// several take the extension: if only one knows the content, that one reads it (issue #2223)
			boolean askAgain = ReaderChoices.takeAskAgain(input);
			// what the user chose before for this file comes before what the content says
			BaseIO sure = askAgain ? null : remembered(compatibleIOs, ReaderChoices.remembered(input));
			if (sure == null && !askAgain) {
				sure = onlySureOne(compatibleIOs, input);
			}
			if (sure == null) {
				MoreThanOneCompatibleIOException several = new MoreThanOneCompatibleIOException(compatibleIOs);
				if (askAgain) {
					BaseIO now = remembered(compatibleIOs, ReaderChoices.inUse(input));
					several.currentIO = now != null ? now : onlySureOne(compatibleIOs, input);
				}
				throw several;
			}
			try {
				Graph read = sure.load(input);
				this.lastLoadIO = sure;
				this.pickedByContent = true;
				return read;
			} catch (IOException | RuntimeException | LinkageError e) {
				// it knew the content but could not read it: the user chooses among the others and is told what failed
				ReaderChoices.remember(input, null);
				List<BaseIO> others = new ArrayList<BaseIO>(compatibleIOs);
				others.remove(sure);
				MoreThanOneCompatibleIOException ask = new MoreThanOneCompatibleIOException(e.getMessage(), e, others);
				ask.failedIO = sure;
				throw ask;
			}
		}
		
		throw new LoadException();
	}

	/** @return the one reader among these that recognises the file, or null if none does or several do */
	private static BaseIO onlySureOne(List<BaseIO> ios, File file) {
		BaseIO sure = null;
		for (BaseIO io : ios) {
			boolean knows = false;
			try {
				knows = io.recognises(file);
			} catch (IOException | RuntimeException | LinkageError e) {
				// a reader of a plug-in that fails while looking is not sure; the file still opens
				Debug.println(FileExtensionIODelegator.class, io + " could not look into " + file + ": " + e);
			}
			if (knows) {
				if (sure != null) {
					return null;
				}
				sure = io;
			}
		}
		return sure;
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.BaseIO#save(java.io.File, unbbayes.prs.Graph)
	 */
	public void save(File output, Graph net) throws IOException {
		if (this.getDelegators() == null || output == null) {
			throw new IOException();
		}
		
		// the writers that take this network in this file
		List<BaseIO> compatibleIOs = this.getWriters(output, net);
		
		if (compatibleIOs.size() == 1) {
			// there is only one compatible IO. Use it.
			BaseIO writer = compatibleIOs.iterator().next();
			writer.save(output, net);
			this.lastSaveFile = output;
			this.lastSaveIO = writer;
			ReaderChoices.used(output, writer.getReaderId());
			return;
		} else if (compatibleIOs.size() > 1) {
			// there were more than 1 compatible IO. This is unexpected.
			throw new MoreThanOneCompatibleIOException(compatibleIOs);
		}
		
		// if we reach this code, no storing was actually done: no format takes this network in this file
		throw new IOException(java.text.MessageFormat.format(unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.io.resources.IoResources.class.getName()).getString("noFormatCanSave"), output.getName()));
	}

	/**
	 * @return the formats that can save the network to the file ({@link BaseIO#canSave}); if some of them are needed
	 * for it ({@link BaseIO#isNeededToSave}), only those
	 * @since 5.0.0
	 */
	public List<BaseIO> getWriters(File output, Graph graph) {
		List<BaseIO> writers = new ArrayList<BaseIO>();
		List<BaseIO> needed = new ArrayList<BaseIO>();
		for (BaseIO io : this.getCompatibleIOs(output, false)) {
			if (io.canSave(output, graph)) {
				writers.add(io);
				if (io.isNeededToSave(output, graph)) {
					needed.add(io);
				}
			}
		}
		if (!needed.isEmpty()) {
			writers = needed;
		}
		BaseIO last = keepingFormat && writers.size() > 1 ? writtenLast(output) : null;
		// Save keeps the format of the file: there is nothing to ask when that one is among several
		return last != null && writers.contains(last) ? new ArrayList<BaseIO>(java.util.Collections.singletonList(last)) : writers;
	}

	/**
	 * @return the format that the file was last saved in by this object, or else read or written with in this run; null
	 *         if there is none
	 * @since 5.0.0
	 */
	protected BaseIO writtenLast(File file) {
		if (file == null) {
			return null;
		}
		if (lastSaveIO != null && file.equals(lastSaveFile)) {
			return lastSaveIO;
		}
		BaseIO used = remembered(this.getDelegators(), ReaderChoices.inUse(file));
		// a reader picked by the content is recorded nowhere else
		return used == null && file.equals(lastLoadFile) ? lastLoadIO : used;
	}

	/**
	 * While true, {@link #save} and {@link #getFilesWritten} take the format that the file has, among several that could
	 * write it: a plain <i>Save</i> to the model's own file asks nothing. Where a file was chosen, they don't.
	 *
	 * @since 5.0.0
	 */
	public void setKeepingFormat(boolean keeping) {
		this.keepingFormat = keeping;
	}

	/**
	 * Records that one of the formats saved the file without going through {@link #save}: the user chose it.
	 *
	 * @since 5.0.0
	 */
	public void savedBy(File file, BaseIO writer) {
		this.lastSaveFile = file;
		this.lastSaveIO = writer;
	}

	/**
	 * The formats to choose from in <i>Save as</i>: each is asked about the file with its own ending, so the choice
	 * doesn't depend on the ending that was typed. As in {@link #getWriters}, if some are needed, only those.
	 *
	 * @since 5.0.0
	 */
	public List<BaseIO> getSaveChoices(File output, Graph graph) {
		List<BaseIO> writers = new ArrayList<BaseIO>();
		List<BaseIO> needed = new ArrayList<BaseIO>();
		for (BaseIO io : this.getDelegators()) {
			File file = withEnding(output, io, this.getSupportedFileExtensions(false));
			if (io.supports(file, false) && io.canSave(file, graph)) {
				writers.add(io);
				if (io.isNeededToSave(file, graph)) {
					needed.add(io);
				}
			}
		}
		return needed.isEmpty() ? writers : needed;
	}

	/**
	 * @param known the endings of all the formats, with or without a period
	 * @return the file with an ending that the format writes: another format's ending is replaced, and any other period
	 * stays part of the name
	 * @since 5.0.0
	 */
	public static File withEnding(File file, BaseIO format, String[] known) {
		String[] own = format.getSupportedFileExtensions(false);
		if (own == null || own.length == 0 || endingOf(file.getName(), own) != null) {
			return file;
		}
		String name = file.getName();
		String other = known == null ? null : endingOf(name, known);
		if (other != null) {
			name = name.substring(0, name.length() - other.length());
		}
		return new File(file.getParentFile(), name + "." + own[0].replaceFirst("^\\*?\\.", ""));
	}

	/** @return the ending, with its period, that the name has among the given ones, or null */
	private static String endingOf(String name, String[] endings) {
		for (String ending : endings) {
			String dotted = "." + ending.replaceFirst("^\\*?\\.", "");
			if (name.length() > dotted.length() && name.regionMatches(true, name.length() - dotted.length(), dotted, 0, dotted.length())) {
				return name.substring(name.length() - dotted.length());
			}
		}
		return null;
	}

	/**
	 * @param file the network's file, or null
	 * @return the format that the network was opened or last saved in, or null; the list <i>Format</i> starts there and
	 *         calls it the present format
	 * @since 5.0.0
	 */
	public BaseIO getPresentFormat(File file) {
		return writtenLast(file);
	}

	@Override
	public boolean canSave(File output, Graph graph) {
		return !getWriters(output, graph).isEmpty();
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#supports(java.io.File, boolean)
	 */
	public boolean supports(File file, boolean isLoadOnly) {
		if (this.getDelegators() == null) {
			return false;
		}
		
		for (BaseIO io : this.getDelegators()) {
			if (io.supports(file, isLoadOnly)) {
				return true;
			}
		}
		
		return false;
	}

	/**
	 * @return the delegators
	 */
	public List<BaseIO> getDelegators() {
		return delegators;
	}

	/**
	 * @param delegators the delegators to set
	 */
	public void setDelegators(List<BaseIO> delegators) {
		this.delegators = delegators;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFileExtensions(boolean)
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		ArrayList<String> ret = new ArrayList<String>();
		List<BaseIO> delegators = this.getDelegators();
		if (delegators != null) {
			for (BaseIO io : delegators) {
				String [] delegatorExtensions = io.getSupportedFileExtensions(isLoadOnly);
				if (delegatorExtensions != null) {
					for (String ext : delegatorExtensions) {
						if (!ret.contains(ext)) {
							ret.add(ext);
						}
					}
				}
			}
		}
		return ret.toArray(new String[ret.size()]);
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFilesDescription(boolean)
	 */
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		String ret = new String();
		Set<String> handledDescriptions = new HashSet<String>();
		List<BaseIO> delegators = this.getDelegators();
		if (delegators != null) {
			for (BaseIO io : delegators) {
				String desc = io.getSupportedFilesDescription(isLoadOnly);
				if (handledDescriptions.contains(desc)) {
					// ignore duplicate description
					continue;
				}
				if (desc != null && (desc.trim().length() > 0)) {
					ret += (desc + ", ");
					handledDescriptions.add(desc);	// keep track of descriptions that were handled already
				}
			}
		}
		if (ret.lastIndexOf(", ") < 0) {
			return ret;
		}
		return ret.substring(0, ret.lastIndexOf(", "));
	}
	
	/** @return the reader with the id, or null */
	private static BaseIO remembered(List<BaseIO> readers, String id) {
		for (BaseIO reader : readers) {
			if (reader.getReaderId().equals(id)) {
				return reader;
			}
		}
		return null;
	}

	/**
	 * This is an exception thrown when more than one IO class
	 * can be used to delegate.
	 * Callers catching this exception may use {@link #getIOs()} to
	 * get the available IOs and ask the user to select the desired one.
	 * @author Shou Matsumoto
	 *
	 */
	public class MoreThanOneCompatibleIOException extends IOException {
		private BaseIO failedIO;
		private BaseIO currentIO;

		/**
		 * @return the reader in use, when the user asked to choose again; null if not known or not asked again
		 * @since 5.0.0
		 */
		public BaseIO getCurrentIO() {
			return currentIO;
		}

		/**
		 * @return the reader that the content picked and that then could not read the file; null if none was tried
		 * @since 5.0.0
		 */
		public BaseIO getFailedIO() {
			return failedIO;
		}

		
		private static final long serialVersionUID = 2794093384529074900L;
		private List<BaseIO> ios;
		
		/**
		 * Basic constructor initializing fields
		 */
		public MoreThanOneCompatibleIOException(List<BaseIO> ios) {
			this("More than one plausible I/O was found.", ios);
		}
		
		/**
		 * Constructor initializing fields and basic message.
		 * @param message
		 * @param ios
		 */
		public MoreThanOneCompatibleIOException(String message, List<BaseIO> ios) {
			this(message, null, ios);
		}
		
		/**
		 * Constructor initializing fields, basic message and its cause (Throwable)
		 * @param message
		 * @param t
		 * @param ios
		 */
		public MoreThanOneCompatibleIOException(String message, Throwable t, List<BaseIO> ios) {
			super(message);
			this.ios = ios;
			if (t != null) {
				this.setStackTrace(t.getStackTrace());
				this.initCause(t);
			}
		}
		
		/**
		 * The available I/O classes plausible for the given extension.
		 * A code catching this exception may use this to build a list
		 * for a user to choose the desired I/O class to use.
		 * @return the ios : a non-null collection.
		 */
		public List<BaseIO> getIOs() {
			if (this.ios == null) {
				this.ios = new ArrayList<BaseIO>();
			}
			return ios;
		}
		
	}
	
	/**
	 * Obtains an array of names from a given list of I/O classes.
	 * The order of the returned array must be equal to the given list of I/O classes.
	 * This method is used by {@link #openFile(File)} in order to fill a list
	 * of I/O component's names, in order to ask users what I/O they prefer to use,
	 * when multiple options are available. 
	 * @param ios
	 * @return array of names.
	 * @see BaseIO#getName()
	 * @see #findIOByName(List)
	 */
	public static String[] getNamesFromIOs(List<BaseIO> ios) {
		String[] ret = new String[ios.size()];
		for (int i = 0; i < ios.size(); i++) {
			ret[i] = ios.get(i).getName();
		}
		return ret;
	}
	
	/**
	 * Obtains the first I/O class having its {@link BaseIO#getName()} equals
	 * to the given parameter.
	 * @param ios
	 * @param name
	 * @return null if not found. Returns an instance of BaseIO if found.
	 * @see BaseIO#getName()
	 * @see #getNamesFromIOs(List)
	 */
	public static BaseIO findIOByName(List<BaseIO> ios, String name) {
		if (name == null) {
			// special case: looking for null name
			for (BaseIO baseIO : ios) {
				if (baseIO.getName() == null) {
					return baseIO;
				}
			}
		} else {
			for (BaseIO baseIO : ios) {
				if (name.equals(baseIO.getName())) {
					return baseIO;
				}
			}
		}
		return null;
	}


	/**
	 * @return the name
	 */
	public String getName() {
		return name;
	}

	/**
	 * @return the warnings of the I/O used by the last call of {@link #load(File)} (issue #116),
	 * or an empty list if no I/O was used.
	 * @see BaseIO#getLoadWarnings()
	 */
	public List<LoadWarning> getLoadWarnings() {
		BaseIO io = this.lastLoadIO;
		if (io == null) {
			return java.util.Collections.emptyList();
		}
		return io.getLoadWarnings();
	}

	/**
	 * @return the reader that the last {@link #load(File)} picked by the file's content among several, or null
	 * @since 5.0.0
	 */
	public BaseIO getContentPick() {
		return pickedByContent ? lastLoadIO : null;
	}

	/** @return the evidence of the last file, from the I/O that read it (#4119) */
	@Override
	public FileEvidence getEvidence() {
		return this.lastLoadIO == null ? FileEvidence.none() : this.lastLoadIO.getEvidence();
	}

	/**
	 * @param name the name to set
	 */
	public void setName(String name) {
		this.name = name;
	}

	/** The files of the one format that takes this file; empty if there are several, because the user picks one later. */
	@Override
	public List<File> getFilesWritten(File output, Graph graph) {
		List<BaseIO> compatibleIOs = this.getWriters(output, graph);
		if (compatibleIOs.size() > 1) {
			return new ArrayList<File>();
		}
		return compatibleIOs.isEmpty() ? BaseIO.super.getFilesWritten(output, graph)
				: compatibleIOs.get(0).getFilesWritten(output, graph);
	}

	/** The answer of the one format that takes this file; false if there are several, because the user picks one later. */
	@Override
	public boolean keepsLearnedFromFile(File file) {
		if (lastSaveIO != null && file.equals(lastSaveFile)) {
			return lastSaveIO.keepsLearnedFromFile(file); // what was just written is in the writer's format
		}
		List<BaseIO> compatibleIOs = this.getCompatibleIOs(file, true);
		if (compatibleIOs.size() > 1 && lastLoadIO != null && file.equals(lastLoadFile)) {
			return lastLoadIO.keepsLearnedFromFile(file); // the reader that was picked for this file by its content
		}
		return compatibleIOs.size() == 1 && compatibleIOs.get(0).keepsLearnedFromFile(file);
	}
}
