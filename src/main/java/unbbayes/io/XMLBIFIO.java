package unbbayes.io;


import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Arrays;
import java.util.ResourceBundle;

import javax.xml.bind.JAXBException;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;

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

	/** Non-fatal problems found by the last load (issue #120). */
	private List<LoadWarning> loadWarnings = new ArrayList<LoadWarning>();
	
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
		this.loadWarnings = new ArrayList<LoadWarning>();
		ProbabilisticNetwork pn = load(input, id, VERSION_LOADERS);
		// warn if the file declares another version than the one that read it (#120)
		this.checkDeclaredVersion(input, VERSION_NAMES.get(lastLoaderIndex));
		LearnedFromFileIO.loadComment(input, pn);
		this.loadWarnings.addAll(NumericNodesXml.load(input, pn));
		return pn;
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

	/** The XMLBIF versions of {@link #VERSION_LOADERS}, in the same order (#120). */
	static final List<String> VERSION_NAMES = Collections.unmodifiableList(Arrays.asList("0.6", "0.5", "0.4"));

	/** Index in the loader list of the loader that read the last file. */
	private int lastLoaderIndex = -1;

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
		for (int i = 0; i < loaders.size(); i++) {
			VersionLoader loader = loaders.get(i);
			// A fresh network per attempt: a failed attempt may have left nodes in its own (#48).
			ProbabilisticNetwork pn = new ProbabilisticNetwork(id);
			try {
				loader.loadXML(input, pn);
				lastLoaderIndex = i;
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
	 * Adds a warning if the file declares another XMLBIF version than the one it was read as
	 * (issue #120): e.g. a file that says version 0.6 but is in the format of 0.5.
	 * @param input : the file that was read
	 * @param readVersion : the version of the reader that read it, e.g. "0.5"
	 * @see #getDeclaredVersion(File)
	 */
	protected void checkDeclaredVersion(File input, String readVersion) {
		Object[] declared = this.getDeclaredVersion(input);
		if (declared == null || sameVersion((String) declared[0], readVersion)) {
			return;
		}
		this.loadWarnings.add(LoadWarning.create(LoadWarning.XMLBIF_VERSION_FALLBACK, null,
				((Integer) declared[1]).intValue(), declared[0], readVersion));
	}

	/**
	 * @param a : a version, e.g. "0.6"
	 * @param b : another version, e.g. "0.60"
	 * @return true if they are the same number (or the same text, if one is not a number)
	 */
	private static boolean sameVersion(String a, String b) {
		try {
			return new BigDecimal(a.trim()).compareTo(new BigDecimal(b.trim())) == 0;
		} catch (NumberFormatException e) {
			return a.trim().equals(b.trim());
		}
	}

	/** Namespace of the XMLBIF versions 0.5 and later, e.g. ".../XMLBIF_0_6.xsd": the version. */
	private static final Pattern NAMESPACE_VERSION = Pattern.compile(".*XMLBIF_(\\d+)_(\\d+)\\.xsd");

	/**
	 * Reads the version an XMLBIF file declares (issue #120): the "version" attribute of its root
	 * element XMLBIF (0.5 and later), or else the version in the namespace of that element;
	 * 0.4 if the root element is BIF (version 0.4 does not write its version).
	 * @param input : the file
	 * @return the version and the line of the root element (an Integer), or null if the file does
	 * not say its version or cannot be read
	 */
	protected Object[] getDeclaredVersion(File input) {
		XMLStreamReader reader = null;
		InputStream stream = null;
		try {
			stream = new BufferedInputStream(new FileInputStream(input));
			XMLInputFactory factory = XMLInputFactory.newInstance();
			// only the root element is read: no DTD, no external entities
			factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);
			factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
			reader = factory.createXMLStreamReader(stream);
			while (reader.hasNext() && reader.next() != XMLStreamConstants.START_ELEMENT);
			if (!reader.isStartElement()) {
				return null;
			}
			Integer line = Integer.valueOf(reader.getLocation().getLineNumber());
			String name = reader.getLocalName();
			if (name.equals("BIF")) {
				return new Object[] {"0.4", line};
			}
			if (!name.equals("XMLBIF")) {
				return null;
			}
			String version = reader.getAttributeValue(null, "version");
			if (version != null && !version.trim().isEmpty()) {
				return new Object[] {version.trim(), line};
			}
			String namespace = reader.getNamespaceURI();
			Matcher matcher = (namespace == null) ? null : NAMESPACE_VERSION.matcher(namespace);
			if (matcher != null && matcher.matches()) {
				return new Object[] {matcher.group(1) + "." + matcher.group(2), line};
			}
			return null;
		} catch (Exception e) {
			Debug.println(getClass(), "Could not read the XMLBIF version of " + input, e);
			return null;
		} finally {
			try {
				if (reader != null) {
					reader.close();
				}
				if (stream != null) {
					stream.close();
				}
			} catch (Exception e) {
				Debug.println(getClass(), "Could not close " + input, e);
			}
		}
	}

	/**
	 * @return the non-fatal problems found by the last load (issue #120): a file read as another
	 * XMLBIF version than the one it declares.
	 * @see BaseIO#getLoadWarnings()
	 */
	public List<LoadWarning> getLoadWarnings() {
		return Collections.unmodifiableList(this.loadWarnings);
	}
	
	
	
	/**
	 * Saves a network to the output file.
	 * @param output	The output file to save
	 * @param graph		The network to save.
	 */
	
	public void save(File output, Graph graph) throws IOException{
		
		final SingleEntityNetwork net = (SingleEntityNetwork) graph;
		
		// written next to the target and renamed over it, so an error half way keeps the old file (#1035)
		AtomicFileWrite.write(output, new AtomicFileWrite.Writer() {
			public void write(File temp) throws IOException {
				FileWriter outputxml = new FileWriter(temp);
				try {
					// Saving in older version is not supported.
					// unbbayes.io.xmlbif.version4.XMLBIFIO.saveXML(outputxml, net); 
					// unbbayes.io.xmlbif.version5.XMLBIFIO.saveXML(outputxml, net);
					unbbayes.io.xmlbif.version6.XMLBIFIO.saveXML(outputxml, net);
					outputxml.flush();
				} catch (JAXBException e) {
					throw new UBIOException(e);
				} finally {
					outputxml.close();
				}
			}
		});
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

	/** The note is a comment before the header ({@link LearnedFromFileIO}). */
	@Override
	public boolean keepsLearnedFromFile(File file) {
		return true;
	}
}
