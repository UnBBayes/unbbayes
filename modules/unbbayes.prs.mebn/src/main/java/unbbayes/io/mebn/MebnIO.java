package unbbayes.io.mebn;

import java.io.File;
import java.io.IOException;

import unbbayes.io.BaseIO;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Interface of IO for Mebn files.
 * @author Laecio Lima dos Santos
 * @version 1.0 2006/10/25
 */

public interface MebnIO extends BaseIO {

	public MultiEntityBayesianNetwork loadMebn(File file) throws IOException, IOMebnException;
	
	public void saveMebn(File file, MultiEntityBayesianNetwork mebn) throws IOException, IOMebnException; 
	
	/**
	 * Gets the ordinal file extension without the dot.
	 * 	EX: "owl", "ubf"
	 * @return file extension
	 */
	public String getFileExtension();
}