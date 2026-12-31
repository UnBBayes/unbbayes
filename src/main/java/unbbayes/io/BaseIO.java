package unbbayes.io;

import java.io.File;
import java.io.IOException;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Graph;

/**
 *  This is the most basic I/O interface for UnBBayes, which basically loads or stores a Graph from/into a file.
 * @author Rommel N. Carvalho
 * @author Michael S. Onishi
 * @author Shou Matsumoto
 * @version 2.0
 */
public interface BaseIO {
	
	/**
	 * Loads a new network from the input file.
	 * 
	 * @param input the input file for the network
	 * @return The loaded network
	 * @throws LoadException If the file doesn't describe a network.
	 * @throws IOException	If an IO error occurs
	 */
    public Graph load(File input) throws LoadException, IOException;
    
    
    /**
     * Saves a network to the output file.
     * @param output	The output file to save
     * @param net		The network to save.
     */
    public void save(File output, Graph net) throws IOException;
    
    
    /**
     * Returns true if the file is supported by this IO class. It may be implemented as simple extension check.
     * False otherwise.
     * @param file : the file to analyze extension.
	 * @param isLoadOnly : if set to true, it should consider file extensions for file loading (input).
	 * If set to false, it should consider both saving and loading. Note
	 * that not every I/O class can implement both loading and saving, and this parameter may separate such
	 * special behaviors.
	 * @return
     */
    public boolean supports(File file, boolean isLoadOnly);
    
    /**
	 * Obtains an array of file extensions supported by this network window.
	 * The file extensions should come without the dot
	 * @param isLoadOnly :  if set to true, it should consider file extensions for file loading (input).
	 * If set to false, it should consider both saving and loading. Note
	 * that not every module/plugin can implement both loading and saving, and this parameter may separate such
	 * special behaviors.
	 * @return
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly);
	
	/**
	 * Gets a description of supported file extensions,
	 * which may be shown to the user through file chooser's file filter to explain what
	 * file format are supported.
	 * E.g. "Net (.net), XMLBIF(.xml), UnBBayes File (.ubf)"
	 * @param isLoadOnly :  if set to true, it should consider file extensions for file loading (input).
	 * If set to false, it should consider both saving and loading. Note
	 * that not every module/plugin can implement both loading and saving, and this parameter may separate such
	 * special behaviors.
	 */
	public String getSupportedFilesDescription(boolean isLoadOnly);
	
	/**
	 * Sets the name of this I/O component.
	 * This name may be displayed to a user when there is a need to choose a
	 * specific I/O class to use.
	 * @param name
	 */
	public void setName(String name);
	
	/**
	 * Gets the name of this I/O component.
	 * This name may be displayed to a user when there is a need to choose a
	 * specific I/O class to use.
	 * @return a name
	 */
	public String getName();
	
	/**
	 * Gets the non-fatal problems found by the last call of {@link #load(File)} on this instance
	 * (issue #116): the file was loaded, but something in it was ignored or repaired.
	 * Errors that prevent the load are thrown as {@link LoadException} instead.
	 * <br/><br/>
	 * Readers that report warnings clear them at the start of each load, so an instance that loads
	 * files in several threads at once mixes them: use one instance per load in that case.
	 * The default implementation (for readers that report nothing, e.g. those of older plug-ins)
	 * returns an empty list.
	 * @return the warnings of the last load, in the order they were found; never null.
	 * The list should not be modified.
	 */
	public default java.util.List<LoadWarning> getLoadWarnings() {
		return java.util.Collections.emptyList();
	}

	/**
	 * Gets the evidence that the last file of {@link #load(File)} has beside its network (#4119). The reader doesn't enter it, and
	 * {@link #getLoadWarnings()} says so; see {@link FileEvidence} for how a program does.
	 * @return the evidence; empty for a format without it, and for readers that don't read it. Never null.
	 */
	public default FileEvidence getEvidence() {
		return FileEvidence.none();
	}

	/**
	 * Says which files {@link #save(File, Graph)} writes for the file the user chose, so that UnBBayes can ask before it
	 * replaces one of them (issue #3047). A format that adds an extension to the name, or writes another file beside it,
	 * overrides this method.
	 * @param output the file as it would be given to {@link #save(File, Graph)}
	 * @param graph the network or model that would be saved: a format may name its files after what is in it. It can be null
	 * if the window has none; the format then answers from the name alone
	 * @return the files, whether they exist or not; empty if that depends on a format the user has not picked yet.
	 * The default is the given file alone.
	 */
	public default java.util.List<File> getFilesWritten(File output, Graph graph) {
		return java.util.Collections.singletonList(output);
	}

	/**
	 * Says whether {@link #save(File, Graph)} and {@link #load(File)} keep the note that a network was learned from a file
	 * ({@link unbbayes.prs.LearnedFromFile}, issue #3408) inside the file. If not, UnBBayes keeps it in a file beside the network.
	 * @param file the file to save to or to open
	 * @return the default is false
	 */
	public default boolean keepsLearnedFromFile(File file) {
		return false;
	}

	/**
	 * Says whether this reader is sure, from what is in the file, that the file is one of its own (issue #2223). Where several
	 * readers take the file's extension, UnBBayes opens it without a question if exactly one of them says so.
	 * <p>
	 * A reader looks only at the first few kilobytes, for its own marks, and never changes or locks the file. A failure
	 * counts as "not sure".
	 * @param file a file that {@link #supports(File, boolean)} takes for loading
	 * @return true only if the reader is sure; the default is false
	 * @throws IOException if the file can't be read
	 * @since 5.0.0
	 */
	public default boolean recognises(File file) throws IOException {
		return false;
	}

	/**
	 * @return what the choice of this reader for a file is remembered by. A reader that wraps another answers with that one's
	 * @since 5.0.0
	 */
	public default String getReaderId() {
		return getClass().getName();
	}

	/**
	 * Whether this format can save this network to this file. A format that only takes some networks says so here, so
	 * that it is not offered, or asked about, for the others.
	 *
	 * @param output the file as it would be given to {@link #save(File, Graph)}
	 * @param graph the network or model that would be saved; it can be null if the window has none
	 * @return by default what {@link #supports(File, boolean)} answers for saving
	 * @since 5.0.0
	 */
	public default boolean canSave(File output, Graph graph) {
		return supports(output, false);
	}

	/**
	 * Whether the network must be saved by this format, because the other formats that take the file would lose part
	 * of it. Those are then left out of the choice. Asked only of a format whose {@link #canSave} says yes.
	 *
	 * @return false by default
	 * @since 5.0.0
	 */
	public default boolean isNeededToSave(File output, Graph graph) {
		return false;
	}

	/**
	 * What this format keeps of the network, in a short sentence for the list <i>Format</i> of <i>Save as</i>. The list
	 * shows when the formats that can save have such a sentence, so that a user can choose between what they keep.
	 *
	 * @return null or empty if there is nothing to say, which is the default
	 * @since 5.0.0
	 */
	public default String getSaveSummary(Graph graph) {
		return null;
	}

	/**
	 * Asked when the user chooses, in <i>Save as</i>, to write over the model's files with this format, which is not the
	 * one the model was read with.
	 * 
	 * @param graph the network to save
	 * @return what would be lost, as a question shown with <i>Save over it</i>, or null to replace without it
	 * @since 5.0.0
	 */
	public default String getSaveOverQuestion(Graph graph) {
		return null;
	}

	/**
	 * @return the class of the format that reads and writes; a wrapper of a format returns that format's, so that
	 * <i>Save as</i> can tell two wrapped formats apart
	 * @since 5.0.0
	 */
	public default Class<? extends BaseIO> getFormatClass() {
		return getClass();
	}

	/**
	 * @return the words of the one box that this format adds to <i>Save as</i>, or null if it has nothing to offer for
	 * this network (the default)
	 * @since 5.0.0
	 */
	public default String getSaveOption(Graph graph) {
		return null;
	}

	/**
	 * Says whether the box of {@link #getSaveOption} is ticked, before {@link #save}. It is ticked unless this is
	 * called with false, and the caller ticks it again after the save.
	 *
	 * @since 5.0.0
	 */
	public default void setSaveOption(boolean ticked) {
	}
}
