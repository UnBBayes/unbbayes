package unbbayes.io;


import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.ResourceBundle;

import javax.xml.bind.JAXBException;

import unbbayes.io.exception.LoadException;
import unbbayes.io.exception.UBIOException;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.util.Debug;

/** 
 * Manipulates I/O of XMLBIF file format.
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @author Laecio Lima dos Santos (laecio@gmail.com) (version 2.0)
 * @author Shigeki (version 1.0)
 * 
 * @author Shou Matsumoto (version 3.1)
 * @version 3.1, 02/14/2010 - Moved MSBN-specific routines into XMLBIFMSBNIO
 */

public class XMLBIFIO implements BaseIO{
	
	/** Load resource file from this package */
	private static ResourceBundle resource =
		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.io.resources.IoResources.class.getName());
	
	/** Supported file extension with no dots. The value is {"xml"}  */
	public static final String[] SUPPORTED_EXTENSIONS = {"xml"};
	
	private String name = "Core XMLBIF";
	
	/**
	 * Loads a new Probabilistic network from the input file.
	 * 
	 * <p>The network is named after the file without its extension; a file name with
	 * no dot (or only a leading one) is used whole, so names like "asia" load too.</p>
	 * 
	 * @param input the input file for the network
	 * @return The loaded network
	 * @throws LoadException If the file doesn't describes a network in XMLBIF version 0.6,
	 * 0.5 or 0.4. The exception raised by each of those attempts, newest version first,
	 * is attached to it as a suppressed exception (see {@link Throwable#getSuppressed()}).
	 * @throws IOException	If an IO error occurs
	 */
	public ProbabilisticNetwork load(File input) throws LoadException, IOException{

		// The network id is the file name without its extension. A name with no dot
		// (or only a leading dot, as in ".xml") has no extension to strip, so the whole
		// name is used; this is the same guard NetIO applies (#38).
		String id = input.getName();
		int index = id.lastIndexOf('.');
		if (index > 0) {
			id = id.substring(0, index);
		}
		// Try the newest format first and fall back to older ones.
		return load(input, id, VERSION_LOADERS);
	}

	/**
	 * Reads a network file into a given network. One implementation per XMLBIF version;
	 * {@link #load(File)} tries them in turn.
	 */
	interface VersionLoader {
		/**
		 * Reads {@code input} into {@code network}.
		 * @param input the file to read
		 * @param network an empty network to fill
		 * @throws Exception if the file cannot be read in this version. The network may
		 * have been partly filled by then.
		 */
		void loadXML(File input, ProbabilisticNetwork network) throws Exception;
	}

	/** The XMLBIF loaders {@link #load(File)} tries, newest version (0.6, 0.5, 0.4) first. */
	static final List<VersionLoader> VERSION_LOADERS = Collections.unmodifiableList(Arrays.<VersionLoader>asList(
			unbbayes.io.xmlbif.version6.XMLBIFIO::loadXML,
			unbbayes.io.xmlbif.version5.XMLBIFIO::loadXML,
			unbbayes.io.xmlbif.version4.XMLBIFIO::loadXML));

	/**
	 * Tries each loader in order and returns the network read by the first one that
	 * succeeds.
	 *
	 * <p>Each attempt reads into a new, empty network. A loader can fail part-way, after it
	 * has already added nodes, set the network name and so on (the XMLBIF 0.6 loader does
	 * this for a file whose edge names an unknown node), so the next attempt must not start
	 * from what it left behind (#48).</p>
	 *
	 * @param input the file to read
	 * @param id the id of the network to create
	 * @param loaders the loaders to try, in order; must not be empty
	 * @return the network read by the first loader that succeeds
	 * @throws LoadException if every loader fails. The exception raised by each attempt is
	 * attached to it as a suppressed exception, in the order the loaders were tried (#39).
	 */
	ProbabilisticNetwork load(File input, String id, List<VersionLoader> loaders) throws LoadException {
		// Each failure is kept, so that if no version can read the file the caller can see
		// why each one failed instead of only a generic "format not supported" message (#39).
		List<Exception> failures = new ArrayList<Exception>(loaders.size());
		for (VersionLoader loader : loaders) {
			// A fresh network per attempt: a failed attempt may have left nodes in its own (#48).
			ProbabilisticNetwork pn = new ProbabilisticNetwork(id);
			try {
				loader.loadXML(input, pn);
				return pn;
			} catch (Exception e) {
				failures.add(e);
			}
		}
		LoadException loadException = new LoadException(resource.getString("UnsupportedError"));
		// Newest version first: for a file in the current format, the 0.6 failure is the real cause.
		for (Exception failure : failures) {
			loadException.addSuppressed(failure);
		}
		// Failures of the older versions are expected while falling back, so log only here.
		Debug.println(getClass(), "Could not load " + input + " using XMLBIF version 0.6, 0.5 or 0.4.", loadException);
		throw loadException;
	}
	
	
	
	/**
	 * Saves a network to the output file.
	 * @param output	The output file to save
	 * @param graph		The network to save.
	 */
	
	public void save(File output, Graph graph) throws IOException{
		
		SingleEntityNetwork net = (SingleEntityNetwork) graph;
		
		FileWriter outputxml = new FileWriter(output);

		// Saving in older version is not supported.
		// unbbayes.io.xmlbif.version4.XMLBIFIO.saveXML(outputxml, net); 
		// unbbayes.io.xmlbif.version5.XMLBIFIO.saveXML(outputxml, net);
		try {
			unbbayes.io.xmlbif.version6.XMLBIFIO.saveXML(outputxml, net);
		} catch (JAXBException e) {
			throw new UBIOException(e);
		}

		outputxml.flush();
		outputxml.close();
	}
	
	

	/**
	 * Checks if file extension is compatible to what this i/o expects.
	 * @see #supports(File, boolean)
	 * @param extension
	 * @param isLoadOnly
	 * @return
	 */
	public boolean supports(String extension, boolean isLoadOnly) {
		return SUPPORTED_EXTENSIONS[0].equalsIgnoreCase(extension);
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFileExtensions(boolean)
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return SUPPORTED_EXTENSIONS;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFilesDescription(boolean)
	 */
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return "XMLBIF (.xml)";
	}
	
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#supports(java.io.File, boolean)
	 */
	public boolean supports(File file, boolean isLoadOnly) {
		String fileExtension = null;
		try {
			int index = file.getName().lastIndexOf(".");
			if (index >= 0) {
				fileExtension = file.getName().substring(index + 1);
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Could not get extension for " + file, e);
			return false;
		}
		return this.supports(fileExtension, isLoadOnly);
	}

	/**
	 * @return the name
	 */
	public String getName() {
		return name;
	}

	/**
	 * @param name the name to set
	 */
	public void setName(String name) {
		this.name = name;
	}
	
//	----------------------------------------------------------------------------------------
	
}
