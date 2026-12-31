package unbbayes.io.mebn;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StreamTokenizer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.TreeMap;

import org.semanticweb.owlapi.model.IRI;

import unbbayes.io.LoadWarning;
import unbbayes.io.exception.LoadException;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.io.mebn.owlapi.Conditions;
import unbbayes.io.mebn.owlapi.FormulaCheck;
import unbbayes.io.mebn.owlapi.KeepOldFile;
import unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO;
import unbbayes.io.mebn.owlapi.OtherFormatException;
import unbbayes.io.mebn.owlapi.ReadingWarnings;
import unbbayes.io.mebn.protege.Protege41CompatiblePROWL2IO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.util.Debug;

/**
 * This class extends UbfIO in order to support PR-OWL2. 
 * This class also refactors some features of {@link UbfIO} in order to 
 * improve extensibility (such refactories
 * are not feasible in {@link UbfIO} because {@link UbfIO} is already
 * released as plug-in, and any change would interfere
 * in interface's compatibility). Since {@link UbfIO} fails on quality
 * issues like extensibility and reusability, most of code was rewritten.
 * @author Shou Matsumoto
 * @version 2.0
 * @since 2010, December 24th
 * @see UbfIO
 * @see OWLAPICompatiblePROWLIO
 *
 */
public class UbfIO2 extends UbfIO {

	/** Whether the last file was read with {@link #getProwlIO()}. */
	private boolean isOwlRead;

	/** What the last .ubf file didn't say, because it is damaged. */
	private ReadingWarnings ubfWarnings = new ReadingWarnings();

	/** The last line of a complete file, a comment. MEBN's UbfIO writes and looks for the same one. */
	private static final String END_LINE = " End of file";

	/** A comment near the start of a file that has {@link #END_LINE}; files of earlier versions have neither (#3817). */
	private static final String HAS_END_LINE = " This file is complete only if it has the line: %" + END_LINE;

	/** The heading of the last part, in English and in Portuguese without the accents. */
	private static final List<String> LAST_PART_HEADINGS = Arrays.asList("Object Entity Instances", "Instncias de Entidades Objetos");

	private double ubfVersion = 2.0d;
	
	private MebnIO prowlIO;
	
	private String prowlFileExtension = "owl";
	
	private String ubfFileExtension = FILE_EXTENSION;
	
	private boolean isToUpdateMEBNName = false;
	
	private ResourceBundle resource;
		
	
	/**
	 * The default constructor is only made public because of plug-in's requirements.
	 * It won't initialize complex fields (e.g. resource classes, wrapped classes, etc).
	 * @deprecated use {@link #getInstance()} instead.
	 */
	public UbfIO2() {
		super();
		try {
			this.setResource(unbbayes.util.ResourceController.newInstance().getBundle(
					unbbayes.io.mebn.resources.IoUbfResources.class.getName(),	// same from superclass
					Locale.getDefault(),										// use OS locale
					UbfIO2.class.getClassLoader()							// use plug-in class loader
			));
		} catch (Throwable e) {
			e.printStackTrace();
		}
		try {
			this.setProwlIO(Protege41CompatiblePROWL2IO.newInstance());		// load PR-OWL ontology using protege
		} catch (Throwable e) {
			e.printStackTrace();
		}
		try {
			this.setName(UbfIO2.class.getSimpleName());	// the name must be different from the superclass
		} catch (Throwable e) {
			e.printStackTrace();
		}
		
		
	}
	
	/**
	 * Construction method for {@link UbfIO2}
	 * @return {@link UbfIO2} instance
	 */
	public static UbfIO2 getInstance() {
		UbfIO2 ret = new UbfIO2();
		return ret;
	}
	
//	/* (non-Javadoc)
//	 * @see unbbayes.io.BaseIO#load(java.io.File)
//	 */
//	public Graph load(File input) throws LoadException, IOException {
//		if (input.getName().toLowerCase().endsWith("."+this.getProwlFileExtension().toLowerCase())) {
//			return this.getProwlIO().loadMebn(input);
//		} else {
//			return this.loadMebn(input);
//		}
//	}
	
	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.UbfIO#getSupportedFileExtensions(boolean)
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		// we must adapt the supported file extensions to include the one getProwlFileExtension() returns
		try {
			if (isLoadOnly) {	// PR-OWL is not supported in "save", so the adaptation is only necessary in "load" time
				// obtain extensions supported by superclass
				String[] extensionsFromSuper =  super.getSupportedFileExtensions(isLoadOnly);	// isLoadOnly == true
				
				// prepare to fill extensions supported by this class (we must also use the getProwlFileExtension())
				ArrayList<String> myExtensions = new ArrayList<String>();
				boolean hasFoundPROWL = false;	// verify if the superclass already supports PR-OWL file extension
				for (String extension : extensionsFromSuper) {
					myExtensions.add(extension);
					if (extension.equalsIgnoreCase(this.getProwlFileExtension())) {
						hasFoundPROWL = true;
					}
				}
				if (!hasFoundPROWL) {
					// we must add PR-OWL compatibility if it is not added yet
					myExtensions.add(this.getProwlFileExtension()); 
				}
				return myExtensions.toArray(new String[myExtensions.size()]);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		// default behavior: use the one from superclass
		return super.getSupportedFileExtensions(isLoadOnly);
	}

	/** Opens the file, and shows what the reader left out or read in another way when the main window is open (#3333). */
	@Override
	public Graph load(File input) throws LoadException, IOException {
		Graph graph = super.load(input);
		ReadingWarnings.show(graph, input, this.getLoadWarnings());
		return graph;
	}

	/** @return what the readers of the .owl and the .ubf file have to say; a file of an older version, which they don't read, has nothing */
	@Override
	public List<LoadWarning> getLoadWarnings() {
		if (!this.isOwlRead) {
			return Collections.<LoadWarning>emptyList();
		}
		List<LoadWarning> warnings = this.ubfWarnings.getAll();
		warnings.addAll(this.getProwlIO().getLoadWarnings());
		return warnings;
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.UbfIO#loadMebn(java.io.File)
	 */
	public MultiEntityBayesianNetwork loadMebn(File file) throws IOException,
			IOMebnException {
		this.isOwlRead = true;
		this.ubfWarnings = new ReadingWarnings();
		

		// use PR-OWL loader if this file is a .owl instead of .ubf
		if (file.getName().toLowerCase().endsWith("."+this.getProwlFileExtension().toLowerCase())) {
			return this.prowlIO.loadMebn(file);
		}
		
		MultiEntityBayesianNetwork mebn = null;	// target mebn
		
		// Initially, let's deduce the default owl file name, just in in case we couldn't find it out
		String owlFilePath = file.getPath().substring(0,file.getPath().lastIndexOf(this.getUBFFileExtension())) 
						+ this.getProwlFileExtension();
        
		File prowlFile = null;	// correspondent owl file
		
		// set up UBF file tokenizer
		BufferedReader reader = new BufferedReader(new FileReader(file));
		StreamTokenizer st = new StreamTokenizer(reader);
		st.wordChars('A', 'z');
		st.wordChars('.', '.');
		//st.wordChars('=','=');		
		st.whitespaceChars(this.getToken("ArgumentSeparator").charAt(0),
						   this.getToken("ArgumentSeparator").charAt(0));	// jumps separators
		st.whitespaceChars(this.getToken("AttributionSeparator").charAt(0),
				   		   this.getToken("AttributionSeparator").charAt(0));	// jumps separators
		st.whitespaceChars(' ',' ');
		st.whitespaceChars('\t','\t');
		st.quoteChar('"');
		st.quoteChar('\'');		
		st.eolIsSignificant(true);	// an attributeXvalue pair must reside in a same line
		st.commentChar(this.getToken("CommentInitiator").charAt(0));
		
		
		// Read UBF version
		double version = this.readVersion(st);
		//System.out.println("UBF version is " + version);
		if (this.ubfVersion < version) {
			reader.close();
			throw new IOMebnException(resource.getString("IncompatibleVersion"));
		}
		if (this.ubfVersion > version) {
			// use old loader
			reader.close();
			this.isOwlRead = false;
			return super.loadMebn(file);
		}
		
		// Read correspondent owl file name
		try {
			owlFilePath = this.readOwlFile(st);
		} catch (IOException e) {
			reader.close();
			throw e;
		}
		
		// Make owl file path relative to ubf file path (absolute first: a file name with no folder has no parent, #3055)
		owlFilePath = file.getAbsoluteFile().getParentFile().getCanonicalPath().concat("/" + owlFilePath);
		
		
		Debug.println("Opening .owl file: " + owlFilePath);
		
		// Extracting owl file
		try {
			prowlFile = new File(owlFilePath);
			if (!prowlFile.exists()) {
				reader.close();
				throw new IOException(this.resource.getString("NoProwlFound"));
			}
		
			mebn = this.getProwlIO().loadMebn(prowlFile);
		} catch (OtherFormatException e) {
			reader.close();
			throw e; // it says which format to choose
		} catch(Exception e) {
			reader.close();
			e.printStackTrace();
			throw new IOException(e.getLocalizedMessage() + " : " + this.resource.getString("InvalidProwlScheme"));
		}
		
		if (mebn == null) {
			reader.close();
			throw new IOException(this.getResource().getString("MTheoryConfigError"));
		}
		
		//System.out.println("\n\nLoading UBF config");
		
		if (endsTooEarly(file)) {
			this.ubfWarnings.add(ReadingWarnings.UBF_INCOMPLETE, file.getName(), prowlFile.getName());
		}

		// trating global data (MTheory)		
		try {
			this.updateMTheory(st,mebn, this.isToUpdateMEBNName());
		} catch (Exception e) {
			System.err.println(e.getLocalizedMessage() + " : "
					+ this.getResource().getString("MTheoryConfigError"));
		}
		
		// treating local data (MFrag)
		try {
			this.updateMFrag(st,mebn);
		} catch (Exception e) {
			e.printStackTrace();
			System.err.println(e.getLocalizedMessage() + " : "
					+ this.getResource().getString("MFragConfigError"));
		}

	    // treating object entity (instances) information (mainly, ordenable entities)
		this.updateObjectEntities(st, mebn);
		Conditions.useInstancesOf(mebn);
		
		reader.close();
		
		return mebn;
	}
	
	/**
	 * Goes to the next word, number or sign of the line. Every loop over a line uses it: at the end of the file the tokenizer
	 * gives TT_EOF again and again, so a loop that waits for the end of the line alone never ends (#3502).
	 *
	 * @return false at the end of the line or of the file
	 */
	private static boolean nextInLine(StreamTokenizer st) throws IOException {
		return st.nextToken() != StreamTokenizer.TT_EOL && st.ttype != StreamTokenizer.TT_EOF;
	}

	/** Goes to the next number of the line, skipping what comes before it. @return false if the line has no more numbers */
	private static boolean nextNumber(StreamTokenizer st) throws IOException {
		while (nextInLine(st)) {
			if (st.ttype == StreamTokenizer.TT_NUMBER) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Reads the name after a declarator such as "Node=". A name that starts with a digit is one word too, not a number and a word.
	 *
	 * @param st right after the declarator
	 * @return the name, or null when the line has none
	 */
	private static String readName(StreamTokenizer st) throws IOException {
		st.ordinaryChars('0', '9'); // digits are letters now, and no longer the start of a number
		st.wordChars('0', '9');
		try {
			while (nextInLine(st)) {
				if (st.ttype == StreamTokenizer.TT_WORD) {
					return st.sval;
				}
			}
			return null;
		} finally {
			st.parseNumbers();
		}
	}

	/** Reads the names up to the end of the line. As in {@link #readName(StreamTokenizer)}, one can start with a digit. */
	private static List<String> readNames(StreamTokenizer st) throws IOException {
		List<String> names = new ArrayList<String>();
		for (String name = readName(st); name != null; name = readName(st)) {
			names.add(name);
		}
		return names;
	}

	/**
	 * Puts a node's states in the order of the file. {@link ResidentNode#getPossibleValueIndex(String)} is no help here: it is the
	 * place in the alphabetical order (#3293).
	 *
	 * @param states the node's own list
	 * @param names  in the order of the file; one that isn't a state is skipped, and states that aren't named come last
	 */
	private static void orderStates(List<StateLink> states, List<String> names) {
		int next = 0;
		for (String name : names) {
			for (int i = next; i < states.size(); i++) {
				if (states.get(i).getState() != null && name.equals(states.get(i).getState().getName())) {
					states.add(next++, states.remove(i));
					break;
				}
			}
		}
	}

	/**
	 * This method reads the version number from a UBF file
	 * @param st : stream tokenizer of UBF file. The cursor must be immediately
	 * before the version number's line.
	 * @return the version number read
	 * @throws IOException
	 */
	protected double readVersion (StreamTokenizer st) throws IOException {
		while (st.nextToken() != st.TT_EOF) {
			if ( ( st.ttype == st.TT_WORD ) 
					&& ( this.getToken("VersionDeclarator").equals(st.sval)) ) {
				if (st.nextToken() == st.TT_NUMBER) {
					return st.nval;
				}  else {
					break;
				}
			}
		}
		throw new IOException(resource.getString("InvalidSyntax"));
	}
	
	/**
	 * Reads the line specifying the name of the associated OWL file.
	 * @param st : stream tokenizer of UBF file. The cursor must be immediately
	 * before the PR-OWL file declaration.
	 * @return the name of the OWL (PR-OWL) file
	 * @throws IOException
	 */
	protected String readOwlFile (StreamTokenizer st) throws IOException {
		while (st.nextToken() != st.TT_EOF) {
			if ( ( st.ttype == st.TT_WORD ) 
					&& ( this.getToken("PrOwlFileDeclarator").equals(st.sval)) ) {
				if (nextInLine(st) && st.sval != null) {
					return st.sval;
				}  else {
					break;
				}
			}
		}
		throw new IOException(resource.getString("InvalidSyntax"));
	}
	

	/**
	 * Reads the MTheory block of the UBF. It stops if it finds a MFrag declaration or
	 * ObjectEntity declaration.
	 * @param st : stream tokenizer of UBF file. The cursor must be immediately
	 * before the MTheory declaration.
	 * @param mebn : the MEBN currently being read
	 * @param isToUpdateMEBNName : if true, it updates the name of "mebn" using the value read from
	 * the UBF file.
	 * @throws IOException
	 */
	protected void updateMTheory(StreamTokenizer st, MultiEntityBayesianNetwork mebn, boolean isToUpdateMEBNName) 
						throws IOException {
		
		while (st.nextToken() != st.TT_EOF) {
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			
			// finishing condition
			if (this.getToken("MFragDeclarator").equals(st.sval)  ) {
				st.pushBack();
				break;
			}
			// finishing condition
			if (this.getToken("ObjectEntityDeclarator").equals(st.sval) ) {
				st.pushBack();
				break;
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			if ( this.getToken("MTheoryDeclarator").equals(st.sval) )  {
				List<String> names = readNames(st);
				if (isToUpdateMEBNName && !names.isEmpty()) {
					mebn.setName(names.get(names.size() - 1));
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			if ( this.getToken("NextMFragDeclarator").equals(st.sval) )  {
				if (nextNumber(st)) {
					mebn.setDomainMFragNum((int)st.nval);
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			if ( this.getToken("NextResidentDeclarator").equals(st.sval)  )  {
				if (nextNumber(st)) {
					mebn.setDomainResidentNodeNum((int)st.nval);
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			if ( this.getToken("NextInputDeclarator").equals(st.sval) )  {
				if (nextNumber(st)) {
					mebn.setGenerativeInputNodeNum((int)st.nval);
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			if ( this.getToken("NextContextDeclarator").equals(st.sval) )  {
				if (nextNumber(st)) {
					mebn.setContextNodeNum((int)st.nval);
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			if ( this.getToken("NextEntityDeclarator").equals(st.sval) )  {
				if (nextNumber(st)) {
					mebn.setEntityNum((int)st.nval);
				}
			} 
			
		} // while not EOF
	} // end of method
	

	/**
	 * Reads the MFrag block of an UBF file. It will finish if an ObjectEntity declaration
	 * is found.
	 * @param st : stream tokenizer of UBF file. The cursor must be immediately
	 * before the MFrag declaration.
	 * @param mebn : the MEBN currently being loaded
	 * @throws IOException
	 * @throws ClassCastException
	 */
	protected void updateMFrag(StreamTokenizer st, MultiEntityBayesianNetwork mebn ) 
				throws IOException, ClassCastException {

		MFrag mfrag = null;
		
		// this orderingIndex will be used to reorder the mebn elements according to the appearance order in UBF file
		int mfragOrderingIndex = 0; 
		while (st.nextToken() != st.TT_EOF) {
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			
			// finishing condition
			if (this.getToken("ObjectEntityDeclarator").equals(st.sval) ) {
				st.pushBack();
				break;
			}
			
			// determine considered mfrag
			if ( this.getToken("MFragDeclarator").equals(st.sval)  )  {
				String name = readName(st);
				mfrag = name == null ? null : mebn.getMFragByName(name);
				if (mfrag == null) {
					// the .owl doesn't have it: its lines are skipped, up to the next MFrag
					Debug.println(this.getClass(), "MFrag " + name + " not found...");
					continue;
				} else {
					if (this.isToUseOrderOfUBFFile()) {
						// put mfrag to the expected position (orderingIndex)
						// Note: this code expects that changes on mebn.getMFragList() will influence the order of MFrags in mebn (i.e. getMFragList does not return a copy of the actual list)
						try {
							Collections.swap(mebn.getMFragList(), mfragOrderingIndex, mebn.getMFragList().indexOf(mfrag));
							try {
								Debug.println(this.getClass(), 
										"Swapped MFrag \"" + mfrag.getName() 
										+ "\" to the position " + mfragOrderingIndex);
							} catch (Throwable t) {
								// ignore error in debug class
							}
							mfragOrderingIndex++;
						} catch (Exception e) {
							try {
								Debug.println(this.getClass(), 
										"Could not place MFrag \"" + mfrag.getName() 
										+ "\" in the position " + mfragOrderingIndex + ".", e);
							} catch (Throwable t) {
								// ignore error in debug class
							}
						}
					}
				}
			}
			
			if (mfrag == null) {
				continue;
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			// Set NextOrdinalVarDeclarator
			if ( this.getToken("NextOrdinalVarDeclarator").equals(st.sval)  )  {
				if (nextNumber(st)) {
					mfrag.setOrdinaryVariableNum((int)st.nval);
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			// treats nodes
			if ( this.getToken("NodeDeclarator").equals(st.sval)  )  {
				st.pushBack();
				try  {
					this.updateNode(st,(MFrag)mfrag);
				} catch (ClassCastException e) {
					throw new ClassCastException(resource.getString("MFragTypeException"));
				}
				
			}
			
			
		} // while not EOF
	}
	

	/**
	 * Reads the ObjectEntity block of an UBF file. It will finish if an End of File
	 * is found.
	 * @param st : stream tokenizer of UBF file. The cursor must be immediately
	 * before the ObjectEntity declaration.
	 * @param mebn : the MEBN currently being loaded
	 * @throws IOException
	 * @throws ClassCastException
	 */
	protected void updateObjectEntities(StreamTokenizer st, MultiEntityBayesianNetwork mebn ) 
									throws IOException, ClassCastException {

		ObjectEntity objectEntity = null;
		// the instances that the .owl file declares for the entity and that have no place in the order yet
		Map<String, IRI> unplaced = new TreeMap<String, IRI>();
		while (st.nextToken() != StreamTokenizer.TT_EOF) {
			if (st.ttype != StreamTokenizer.TT_WORD) {
				continue;
			}
			if (this.getToken("ObjectEntityDeclarator").equals(st.sval)) {
				keepUnplaced(objectEntity, unplaced, mebn);
				unplaced.clear();
				String name = readName(st);
				objectEntity = name == null ? null : mebn.getObjectEntityContainer().getObjectEntityByName(name);
				if (objectEntity == null) {
					continue;
				}
				for (ObjectEntityInstance instance : objectEntity.getInstanceList()) {
					unplaced.put(instance.getName(), IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(mebn, instance));
				}
				// an entity can become ordered only while it has no instances
				mebn.getObjectEntityContainer().clearAllInstances(objectEntity);
				try {
					objectEntity.setOrdereable(true);
				} catch (Exception e) {
					// UBF errors are not fatal, so, lets go on
					e.printStackTrace();
				}
			} else if (objectEntity != null && this.getToken("EntityInstancesDeclarator").equals(st.sval)) {
				List<String> names = readNames(st);
				names.retainAll(unplaced.keySet()); // only the instances that the .owl file has too
				if (st.ttype == StreamTokenizer.TT_EOF && !names.isEmpty()) {
					// the file may end inside the last name: T1 can be what is left of T10
					String last = names.get(names.size() - 1);
					if (unplaced.keySet().stream().anyMatch(name -> name.startsWith(last) && !names.contains(name))) {
						names.remove(names.size() - 1);
					}
				}
				ObjectEntityInstanceOrdereable prev = null;
				for (String name : names) {
					if (!unplaced.containsKey(name)) {
						continue; // the file names it twice
					}
					ObjectEntityInstanceOrdereable instance = addInstance(name, unplaced.remove(name), objectEntity, mebn);
					if (instance != null) {
						instance.setPrev(prev);
						if (prev != null) {
							prev.setProc(instance);
						}
						prev = instance;
					}
				}
			}
		} // while not EOF
		keepUnplaced(objectEntity, unplaced, mebn);
	}

	/**
	 * Adds the instances that the .owl file has and this one doesn't name, after the others, and says so when that leaves the order
	 * incomplete. They used to disappear, and saving the model lost them (#3502).
	 */
	private void keepUnplaced(ObjectEntity entity, Map<String, IRI> unplaced, MultiEntityBayesianNetwork mebn) {
		for (Map.Entry<String, IRI> instance : unplaced.entrySet()) {
			addInstance(instance.getKey(), instance.getValue(), entity, mebn);
		}
		if (!unplaced.isEmpty() && entity.getInstanceList().size() > 1) {
			this.ubfWarnings.add(ReadingWarnings.ORDER_INCOMPLETE, entity.getName(), ReadingWarnings.list(unplaced.keySet()));
		}
	}

	private static ObjectEntityInstanceOrdereable addInstance(String name, IRI iri, ObjectEntity entity, MultiEntityBayesianNetwork mebn) {
		try {
			ObjectEntityInstanceOrdereable instance = (ObjectEntityInstanceOrdereable) entity.addInstance(name);
			if (iri != null) {
				IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, instance, iri);
			}
			mebn.getObjectEntityContainer().addEntityInstance(instance);
			return instance;
		} catch (Exception e) {
			// UBF errors are not fatal, so, lets go on
			e.printStackTrace();
			return null;
		}
	}

	/**
	 * Every file of this version ends with the part for the ordered entities, also when the model has none. Without it, or with a
	 * line in it that breaks off before the instances, the file was cut (#3502).
	 */
	private boolean endsTooEarly(File file) throws IOException {
		boolean hasEndLine = false;
		boolean lastPart = false;
		String lastLine = "";
		String comment = this.getToken("CommentInitiator");
		// the heading has accents in Portuguese, in the encoding of the computer that saved the file
		for (String line : new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1).split("[\r\n]+")) {
			line = line.trim();
			if (line.equals(comment + END_LINE)) {
				return false;
			} else if (line.startsWith(comment)) {
				hasEndLine |= line.equals(comment + HAS_END_LINE);
				lastPart |= LAST_PART_HEADINGS.contains(line.substring(comment.length()).trim().replaceAll("[^ -~]", ""));
			} else if (!line.isEmpty()) {
				lastPart |= line.startsWith(this.getToken("ObjectEntityDeclarator") + this.getToken("AttributionSeparator"));
				lastLine = lastPart ? line : "";
			}
		}
		return hasEndLine || !lastPart || !(lastLine.isEmpty() || lastLine.startsWith(this.getToken("EntityInstancesDeclarator")));
	}

	

	/**
	 * Reads the Node block of an UBF file. It will finish if another MFrag declaration or
	 * an ObjectEntity declaration is found.
	 * @param st : stream tokenizer of UBF file. The cursor must be immediately
	 * before the Node declaration.
	 * @param mfrag : the MFrag currently being loaded
	 * @param st
	 * @throws IOException
	 */
	protected void updateNode(StreamTokenizer st, MFrag mfrag) throws IOException {
		
		Node node = null;
		
		// the following indexes are used to reorder the nodes within the mfrag
		int residentNodeIndex = 0;
		int inputNodeIndex = 0;
		int contextNodeIndex = 0;
		int ordinaryVariableIndex = 0;
		while (st.nextToken() != st.TT_EOF ) {
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			//	finishing condition
			if (this.getToken("MFragDeclarator").equals(st.sval) ) {
				st.pushBack();
				break;
			}
			
			// finishing condition
			if (this.getToken("ObjectEntityDeclarator").equals(st.sval) ) {
				st.pushBack();
				break;
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			// determine considered node
			if ( this.getToken("NodeDeclarator").equals(st.sval) )  {
				String name = readName(st);
				node = name == null ? null : this.searchNode(name,mfrag);
				if (node == null) {
					continue;
				} else {
					// reorder node by its type
					if (this.isToUseOrderOfUBFFile()) {
						if (node instanceof ResidentNode) {
							try {
								Collections.swap(mfrag.getResidentNodeList(), residentNodeIndex, mfrag.getResidentNodeList().indexOf(node));
								residentNodeIndex++; // we should update index only on success.
								Debug.println(this.getClass(), "Swapping resident node " + node + " to index " + residentNodeIndex);
							} catch (Exception e) {
								Debug.println(this.getClass(), "Could not reorder resident node " + node + " to index " + residentNodeIndex, e);
							}
						} else if (node instanceof InputNode) {
							try {
								Collections.swap(mfrag.getInputNodeList(), inputNodeIndex, mfrag.getInputNodeList().indexOf(node));
								inputNodeIndex++; // we should update index only on success.
								Debug.println(this.getClass(), "Swapping input node " + node + " to index " + inputNodeIndex);
							} catch (Exception e) {
								Debug.println(this.getClass(), "Could not reorder input node " + node + " to index " + inputNodeIndex, e);
							}
						} else if (node instanceof ContextNode) {
							try {
								Collections.swap(mfrag.getContextNodeList(), contextNodeIndex, mfrag.getContextNodeList().indexOf(node));
								contextNodeIndex++; // we should update index only on success.
								Debug.println(this.getClass(), "Swapping context node " + node + " to index " + contextNodeIndex);
							} catch (Exception e) {
								Debug.println(this.getClass(), "Could not reorder context node " + node + " to index " + contextNodeIndex, e);
							}
						} else if (node instanceof OrdinaryVariable){
							try {
								Collections.swap(mfrag.getOrdinaryVariableList(), ordinaryVariableIndex, mfrag.getOrdinaryVariableList().indexOf(node));
								ordinaryVariableIndex++; // we should update index only on success.
								Debug.println(this.getClass(), "Swapping ordinary variable " + node + " to index " + ordinaryVariableIndex);
							} catch (Exception e) {
								Debug.println(this.getClass(), "Could not reorder ordinary variable " + node + " to index " + ordinaryVariableIndex, e);
							}
						} else {
							Debug.println(this.getClass(), "The type of node is unknown: " + node);
						}
					}
				}
			}
			
			if (node == null) {
				continue; // the .owl doesn't have it: its lines are skipped, up to the next node
			}
			
			// TODO verify node type using TypeDeclarator
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			// Set node position
			if ( this.getToken("PositionDeclarator").equals(st.sval)  )  {
				if (nextNumber(st)) {
					int posx = (int)st.nval;
					if (nextNumber(st)) {
						node.setPosition(posx,(int)st.nval);
					}
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				// there is a format error, but UBF error should not be fatal. Let's just keep going on
				continue;
			}
			
			//	Set node size (height,width)
			if ( this.getToken("SizeDeclarator").equals(st.sval)  )  {
				if (nextNumber(st)) {
					//by young
					double width = Math.max(node.getWidth(), st.nval);
					if (nextNumber(st)) {
						//by young
						double height = Math.max(node.getHeight(), st.nval);
						node.setSize(width,height);
					}
				}
			}
			
			//by young
			// determine node color 
			if ( this.getToken("ColorDeclarator").equals(st.sval)  )  {
				if (nextNumber(st)) {
					node.setColor(new Color((int)st.nval));
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				// there is a format error, but UBF error should not be fatal. Let's just keep going on
				continue;
			}
			
			// determine the order of possible values
			if ( this.getToken("PossibleValuesOrder").equals(st.sval)  )  {
				List<String> names = readNames(st);
				if (node instanceof ResidentNode && this.isToUseOrderOfUBFFile()) {
					orderStates(((ResidentNode)node).getPossibleValueLinkList(), names);
				}
			}
		} // while not EOF
	}
	
	
	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.MebnIO#saveMebn(java.io.File, unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	public void saveMebn(File file, MultiEntityBayesianNetwork mebn)
			throws IOException, IOMebnException {
		
		UbfIO.refuseNumbers(mebn); // PR-OWL 2 files can't hold them yet (#2595)
		if (file.getName().lastIndexOf(".") < 0) {
			String name = file.getPath() + "."+SUPPORTED_EXTENSIONS[0];
			file = new File(name);
		}
		FormulaCheck.check(mebn); // it says what the user can repair
		
		// Create .owl placeholder
		String noExtensionFileName = file.getPath().substring(0,file.getPath().lastIndexOf(this.getUBFFileExtension()));
		File prowlFile = new File(noExtensionFileName + this.getProwlFileExtension());
		
		// if any of this fails, both old files are as they were, and the .ubf comes last (#3242)
		final File ubfFile = file;
		KeepOldFile.restoreIfFails(prowlFile, () -> {
			saveProwl(prowlFile, mebn);
			KeepOldFile.print(ubfFile, out -> writeUbf(out, prowlFile.getName(), mebn));
		});
	}

	/**
	 * PR-OWL 2 has no place for this mark of a state (#3837). There is no {@code @Override}, because the method came with MEBN 1.27.0 and
	 * this plug-in also compiles with older versions, which never call it. Add it when the plug-in needs MEBN 1.27.0 or later.
	 */
	protected boolean keepsGloballyExclusive() {
		return false;
	}

	/** Writes the .owl file. */
	private void saveProwl(File prowlFile, MultiEntityBayesianNetwork mebn) throws IOException {
		// save .owl
		try {
			this.getProwlIO().saveMebn(prowlFile,mebn);
		} catch(IOMebnException e) {
			throw e; // it says what the user can repair
		} catch(Exception e) {
			e.printStackTrace();
			throw new IOException(e.getLocalizedMessage() + " : " + this.resource.getString("UnknownPrOWLError"));
		}
	}

	/** Writes what the .ubf file has: the name of its .owl file, which is beside it, and where each node is drawn. */
	private void writeUbf(PrintStream out, String prowlFileName, MultiEntityBayesianNetwork mebn) {
		// Save .ubf header
		out.println(this.getToken("CommentInitiator") + resource.getString("UBFFileHeader"));
		out.println(this.getToken("CommentInitiator") + HAS_END_LINE);
		out.println(this.getToken("VersionDeclarator") 
				  + this.getToken("AttributionSeparator") + this.ubfVersion);
		out.println(this.getToken("PrOwlFileDeclarator")				  
				  + this.getToken("AttributionSeparator") 
				  + this.getToken("Quote")
				  + prowlFileName
				  + this.getToken("Quote") );
		
		// Save Mtheory declarations
		out.println();
		out.println(this.getToken("CommentInitiator") + resource.getString("UBFMTheory"));
		out.println(this.getToken("MTheoryDeclarator")  
				+ this.getToken("AttributionSeparator") +  mebn.getName() );
		out.println(this.getToken("NextMFragDeclarator")  
				+ this.getToken("AttributionSeparator") + mebn.getDomainMFragNum() );
		out.println(this.getToken("NextResidentDeclarator")  
				+ this.getToken("AttributionSeparator") + mebn.getDomainResidentNodeNum());
		out.println(this.getToken("NextInputDeclarator")  
				+ this.getToken("AttributionSeparator") + mebn.getGenerativeInputNodeNum());
		out.println(this.getToken("NextContextDeclarator")  
				+ this.getToken("AttributionSeparator") + mebn.getContextNodeNum());
		out.println(this.getToken("NextEntityDeclarator")  
				+ this.getToken("AttributionSeparator") + mebn.getEntityNum());
		
		
		
		//	Save MFrags and Nodes declarations
		out.println();
		out.println(this.getToken("CommentInitiator") + resource.getString("UBFMFragsNodes"));
		for (Iterator iter = mebn.getDomainMFragList().iterator(); iter.hasNext();) {
			MFrag mfrag = (MFrag) iter.next();
			out.println();
			out.println(this.getToken("CommentInitiator") + resource.getString("UBFMFrags"));
			out.println(this.getToken("MFragDeclarator")  
					+ this.getToken("AttributionSeparator") + mfrag.getName());
			out.println(this.getToken("NextOrdinalVarDeclarator")  
					+ this.getToken("AttributionSeparator") + mfrag.getOrdinaryVariableNum());
			
			// Listing Resident nodes
			if (mfrag.getResidentNodeList() != null) {
				if (!mfrag.getResidentNodeList().isEmpty()) {
					out.println();
					out.println(this.getToken("CommentInitiator") + resource.getString("UBFResidentNodes"));
					out.println();
					for (Iterator<ResidentNode> iterator = mfrag.getResidentNodeList().iterator(); iterator.hasNext();) {
						ResidentNode node = iterator.next();
						out.println();				
						out.println(this.getToken("NodeDeclarator")  
								+ this.getToken("AttributionSeparator") + node.getName());
						out.println(this.getToken("TypeDeclarator")  
								+ this.getToken("AttributionSeparator") + this.getToken("DomainResidentType"));
						out.println( this.getToken("PositionDeclarator")  
								+ this.getToken("AttributionSeparator") + node.getPosition().getX() 
								   + this.getToken("ArgumentSeparator")  + node.getPosition().getY());
						out.println( this.getToken("SizeDeclarator")     
								+ this.getToken("AttributionSeparator") + node.getWidth()
								   + this.getToken("ArgumentSeparator") + node.getHeight());
						
						//by young
						out.println( this.getToken("ColorDeclarator")     
								+ this.getToken("AttributionSeparator") + node.getColor().getRGB());
						
						//out.println(this.getToken("NextArgumentDeclarator") + node.getNumNextArgument());
						
						// listing the order of the resident node's possible values
						out.print( this.getToken("PossibleValuesOrder") + this.getToken("AttributionSeparator"));
						for (Iterator<StateLink> stateLinkIterator =  node.getPossibleValueLinkList().iterator(); stateLinkIterator.hasNext();) {
							try {
								StateLink possibleValue = stateLinkIterator.next();
								out.print(possibleValue.getState().getName());
								if (stateLinkIterator.hasNext()) {
									out.print(this.getToken("ArgumentSeparator"));
								}
							} catch (Throwable e) {
								// the order of the states is not so important, thus we may just continue in case of any error.
								e.printStackTrace();
							}
						}
						out.println(); // finish listing the order of the possible values with a line feed
					}
				}	
			}
			
			
			// Listing Input nodes
			if (mfrag.getInputNodeList() != null) {
				if (!mfrag.getInputNodeList().isEmpty()) {
					out.println();
					out.println(this.getToken("CommentInitiator") + resource.getString("UBFInputNodes"));
					out.println();
					for (Iterator iterator = mfrag.getInputNodeList().iterator(); iterator.hasNext();) {
						InputNode node = (InputNode) iterator.next();
						out.println();				
						out.println(this.getToken("NodeDeclarator")  
								+ this.getToken("AttributionSeparator") +  node.getName());
						out.println(this.getToken("TypeDeclarator")  
								+ this.getToken("AttributionSeparator") +  this.getToken("GenerativeInputType"));
						out.println( this.getToken("PositionDeclarator")  
								+ this.getToken("AttributionSeparator") +  node.getPosition().getX() 
								   + this.getToken("ArgumentSeparator")  + node.getPosition().getY());
						out.println( this.getToken("SizeDeclarator")     
								+ this.getToken("AttributionSeparator") +  node.getWidth()
								   + this.getToken("ArgumentSeparator") + node.getHeight());
						 
						//by young
						out.println( this.getToken("ColorDeclarator")     
								+ this.getToken("AttributionSeparator") + node.getColor().getRGB());
					}
				}
			}
			
			
			//	 Listing Context nodes
			if (mfrag.getContextNodeList() != null) {
				if (!mfrag.getContextNodeList().isEmpty()) {
					out.println();
					out.println(this.getToken("CommentInitiator") + resource.getString("UBFContextNodes"));
					out.println();
					for (Iterator iterator = mfrag.getContextNodeList().iterator(); iterator.hasNext();) {
						ContextNode node = (ContextNode) iterator.next();
						out.println();				
						out.println(this.getToken("NodeDeclarator")  
								+ this.getToken("AttributionSeparator") +  node.getName());
						out.println(this.getToken("TypeDeclarator")  
								+ this.getToken("AttributionSeparator") +  this.getToken("ContextType"));
						out.println( this.getToken("PositionDeclarator")  
								+ this.getToken("AttributionSeparator") +  node.getPosition().getX() 
								   + this.getToken("ArgumentSeparator")  + node.getPosition().getY());
						out.println( this.getToken("SizeDeclarator")     
								+ this.getToken("AttributionSeparator") +  node.getWidth()
								   + this.getToken("ArgumentSeparator") + node.getHeight());
						
						 
						//by young
						out.println( this.getToken("ColorDeclarator")     
								+ this.getToken("AttributionSeparator") + node.getColor().getRGB());
					}
				}
			}
			
			
			//	 Listing Ordinary variables
			if ( mfrag.getOrdinaryVariableList() != null) {
				if (!mfrag.getOrdinaryVariableList().isEmpty()) {
					out.println();
					out.println(this.getToken("CommentInitiator") + resource.getString("UBFOrdinalVars"));
					out.println();
					for (Iterator iterator = mfrag.getOrdinaryVariableList().iterator(); iterator.hasNext();) {
						OrdinaryVariable node = (OrdinaryVariable) iterator.next();
						out.println();				
						out.println(this.getToken("NodeDeclarator")  
								+ this.getToken("AttributionSeparator") +  node.getName());
						out.println(this.getToken("TypeDeclarator")  
								+ this.getToken("AttributionSeparator") +  this.getToken("OrdinalVarType"));
						out.println( this.getToken("PositionDeclarator")  
								+ this.getToken("AttributionSeparator") +  node.getPosition().getX() 
								   + this.getToken("ArgumentSeparator")  + node.getPosition().getY());
						out.println( this.getToken("SizeDeclarator")     
								+ this.getToken("AttributionSeparator") +  node.getWidth()
								   + this.getToken("ArgumentSeparator") + node.getHeight());
						
						 
						//by young
						out.println( this.getToken("ColorDeclarator")     
								+ this.getToken("AttributionSeparator") + node.getColor().getRGB());
					}
				}
			}
			
			
		} // for
		
		//	Save Object Entity Instance Ordereables declarations
		out.println();
		out.println(this.getToken("CommentInitiator") + resource.getString("UBFObjectEntityInstances"));
		for(ObjectEntity objectEntity: mebn.getObjectEntityContainer().getListEntity()){
			if(objectEntity.isOrdereable()){ //For this version, only the ordereables instances will be saved. 
				out.println();
				out.println(this.getToken("ObjectEntityDeclarator")
						+ this.getToken("AttributionSeparator") +  objectEntity.getName());
				out.print(this.getToken("EntityInstancesDeclarator") + this.getToken("AttributionSeparator"));
				
				List<ObjectEntityInstanceOrdereable> list = new ArrayList<ObjectEntityInstanceOrdereable>();
				for(ObjectEntityInstance instance: objectEntity.getInstanceList()){
					list.add((ObjectEntityInstanceOrdereable)instance);
				}
				
				String instances = ""; 
				for(ObjectEntityInstance instance: ObjectEntityInstanceOrdereable.ordererList(list)){
					instances+= instance.getName() + this.getToken("ArgumentSeparator");
				}
				//delete argumetn separator. 
				if(list.size() > 0 ){
					instances = instances.substring(0, instances.length() - this.getToken("ArgumentSeparator").length());
				}
				out.println(instances);
			}
		}
		out.println();
		out.println(this.getToken("CommentInitiator") + END_LINE);
	}

	/**
	 * This method searches for a {@link ResidentNode}, {@link InputNode}, {@link ContextNode} or {@link OrdinaryVariable}
	 * from a name. This method was created because {@link MFrag} does not provide a general search method including
	 * all types of nodes. The order of the search is: 1 - resident nodes; 2 - input nodes; 3 - context nodes; 4 - ordinary variables
	 * @param name	: the name of the node to look for.
	 * @param mfrag	: the mfrag containing (or not) the node
	 * @return : the node or null if it is not found
	 */
	protected Node searchNode(String name , MFrag mfrag) {
		Node node = null;	// auxiliary variable
		
		// resident node
		node = mfrag.getDomainResidentNodeByName(name);
		if (node != null) {
			return node;
		}

		// input node (MFrag seems not to provide a method to find an input node by name)
		for (Iterator iter = mfrag.getInputNodeList().iterator(); iter.hasNext();) {
			node = (Node) iter.next();
			if (name.equals(node.getName())) {
				return node;
			}
		}		
		
		// context node
		node = mfrag.getContextNodeByName(name);
		if (node != null) {
			return node;
		}

		// ordinary variable
		node = mfrag.getOrdinaryVariableByName(name);
		if (node != null) {
			return node;
		}
		
		// nothing found
		return null;
	}

	/**
	 * @return the resource class to be used by this class. A new instance will be created if none was specified.
	 */
	public ResourceBundle getResource() {
		if (resource == null) {
			resource = unbbayes.util.ResourceController.newInstance().getBundle(
					unbbayes.io.mebn.resources.IoUbfResources.class.getName(),	// same from superclass
					Locale.getDefault(),										// use OS locale
					this.getClass().getClassLoader()							// use plug-in class loader
			);
		}
		return resource;
	}

	/**
	 * @param resource the resource to set
	 */
	public void setResource(ResourceBundle resource) {
		this.resource = resource;
	}
	
	/**
	 * @return the ubfVersion
	 */
	public double getUbfVersion() {
		return ubfVersion;
	}

	/**
	 * A .ubf is offered to this reader only if it declares exactly the version this reader writes (#2620): PR-OWL 2.0 (2.0); PR-OWL 2 RL's {@code UbfIO2RL} writes 2.5.
	 * Older files belong to the UnBBayes File reader, and a file of another PR-OWL 2 flavour to its own reader, so
	 * File &gt; Open does not ask which reader to use. Without this, every UBF reader claimed every .ubf.
	 *
	 * @see UbfIO#claimsUbfVersion(double)
	 */
	@Override
	protected boolean claimsUbfVersion(double declared) {
		return declared == this.getUbfVersion();
	}

	/**
	 * @param ubfVersion the ubfVersion to set
	 */
	public void setUbfVersion(double ubfVersion) {
		this.ubfVersion = ubfVersion;
	}

	/**
	 * @return the prowlIO . A new instance will be created if none was specified
	 */
	public MebnIO getProwlIO() {
		if (prowlIO == null) {
			prowlIO = OWLAPICompatiblePROWLIO.newInstance();
		}
		return prowlIO;
	}

	/**
	 * @param prowlIO the prowlIO to set
	 */
	public void setProwlIO(MebnIO prowlIO) {
		this.prowlIO = prowlIO;
	}
	
	

	/**
	 * This attribute stores the file extension of a normal PR-OWL file.
	 * If a file using this extension is passed to {@link #load(File)},
	 * then the file will be delegated to {@link #getProwlIO()}.
	 * @return the prowlFileExtension
	 */
	public String getProwlFileExtension() {
		return prowlFileExtension;
	}

	/**
	 * This attribute stores the file extension of a normal PR-OWL file.
	 * If a file using this extension is passed to {@link #load(File)},
	 * then the file will be delegated to {@link #getProwlIO()}.
	 * @param prowlFileExtension the prowlFileExtension to set
	 */
	public void setProwlFileExtension(String prowlFileExtension) {
		this.prowlFileExtension = prowlFileExtension;
	}

	/**
	 * If set to true, {@link #loadMebn(File)} will call {@link #updateMTheory(StreamTokenizer, MultiEntityBayesianNetwork, boolean)}
	 * setting the last boolean parameter to true.
	 * @return the isToUpdateMEBNName
	 * @see #updateMTheory(StreamTokenizer, MultiEntityBayesianNetwork, boolean)
	 */
	public boolean isToUpdateMEBNName() {
		return isToUpdateMEBNName;
	}

	/**
	 * If set to true, {@link #loadMebn(File)} will call {@link #updateMTheory(StreamTokenizer, MultiEntityBayesianNetwork, boolean)}
	 * setting the last boolean parameter to true.
	 * @param isToUpdateMEBNName the isToUpdateMEBNName to set
	 * @see #updateMTheory(StreamTokenizer, MultiEntityBayesianNetwork, boolean)
	 */
	public void setToUpdateMEBNName(boolean isToUpdateMEBNName) {
		this.isToUpdateMEBNName = isToUpdateMEBNName;
	}

	/**
	 * This is the .ubf file extension. Change this if you want this class to start handling other file extensions.
	 * @return the ubfFileExtension
	 */
	public String getUBFFileExtension() {
		return ubfFileExtension;
	}

	/**
	 * This is the .ubf file extension. Change this if you want this class to start handling other file extensions.
	 * @param ubfFileExtension the ubfFileExtension to set
	 */
	public void setUBFFileExtension(String ubfFileExtension) {
		this.ubfFileExtension = ubfFileExtension;
	}


	/** The ontology written beside the {@code .ubf} holds the model, so the line says that and not the {@code .ubf}'s. */
	@Override
	public String getSaveSummary(Graph graph) {
		return graph instanceof MultiEntityBayesianNetwork ? resource.getString("SaveSummaryOwl") : null;
	}
}
