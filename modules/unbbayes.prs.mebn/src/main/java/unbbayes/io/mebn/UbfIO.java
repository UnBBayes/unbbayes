package unbbayes.io.mebn;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StreamTokenizer;
import java.lang.ref.Reference;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.io.exception.LoadException;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.OwlLinkedNetwork;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.exception.ObjectEntityHasInstancesException;
import unbbayes.prs.mebn.ssbn.StepOrder;
import unbbayes.util.Debug;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Ubf file format manipulator. </p>
 * @author Shou Matsumoto (cardialfly@[yahoo|gmail].com)
 * @version 0.2
 * @since 01/05/2007 (version 0.1)
 * @since 12/08/2010 (version 0.2) - reordering some in-memory MEBN elements (e.g. node's possible values, MFrags, nodes) 
 * respecting the order declared within the original UBF file.
 * @see unbbayes.io.mebn.IoUbfResources
 */
public class UbfIO implements MebnIO {
	
	private static final String  PROWL_EXTENSION = "owl";
		
	private ResourceBundle resource = 
		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.io.mebn.resources.IoUbfResources.class.getName());	
	
	private MebnIO prowlIO = null;	// stores files w/ .owl extension

	/** Whether {@link #saveMebn} already looked for steps without an order. */
	private boolean askedToCheckSteps;

	/** The last text about marks that the format can't keep, and its model, so that each save doesn't say the same again. */
	private String toldMarks;
	private Reference<MultiEntityBayesianNetwork> toldMarksOf = new WeakReference<MultiEntityBayesianNetwork>(null);
		
	
	private String[][] tokens = { // tokens used for .ubf file construction
			{"CommentInitiator","%"},
			{"ArgumentSeparator",","},
			{"AttributionSeparator","="},
			{"Quote","\""},
			
			{"VersionDeclarator" , "Version"},
			{"PrOwlFileDeclarator" , "PrOwl"},
			
			{"MTheoryDeclarator" , "MTheory"},
			{"NextMFragDeclarator" , "NextMFrag"},
			{"NextResidentDeclarator" , "NextResident"},
			{"NextInputDeclarator" , "NextInput"},
			{"NextContextDeclarator" , "NextContext"},
			{"NextEntityDeclarator" , "NextEntity"},	
			
			{"MFragDeclarator" , "MFrag"},	
			
			{"NextOrdinalVarDeclarator" , "NextOrdinaryVar"},	
			
			{"NodeDeclarator" , "Node"},	
			{"TypeDeclarator" , "Type"},
			{"PositionDeclarator" , "Position"},	
			{"MapPositionDeclarator" , "MapPosition"},
			{"SizeDeclarator" , "Size"},	
			{"ColorDeclarator" , "Color"},
			
			{"NextArgumentDeclarator" , "NextArgument"},
			
			{"DomainResidentType" , "DomainResidentNode"},
			{"GenerativeInputType" , "GenerativeInputNode"},
			{"ContextType" , "ContextNode"},
			{"OrdinalVarType" , "OrdinalVar"},
			
			{"ObjectEntityDeclarator" , "ObjEntity"},
			{"EntityInstancesDeclarator" , "Instances"},
			{"PossibleValuesOrder" , "PossibleValuesOrder"},
	};
	
	
	/** The version of a model without a number. */
	public static final double ubfVersion = 0.04;
	
	/** The version of a model with a number (#2595), and the newest one that this reader opens. Versions before 1.26.0 refuse it. */
	static final double VERSION_WITH_NUMBERS = 0.05;
	
	public static final String FILE_EXTENSION = "ubf";
	
	/** Supported file extensions (with no dot) at loading time */
	public static final String[] SUPPORTED_EXTENSIONS_LOAD = {FILE_EXTENSION, PROWL_EXTENSION};
	
	/** Supported file extensions for loading and savin time (no dots) */
	public static final String[] SUPPORTED_EXTENSIONS = {FILE_EXTENSION};

	/** The heading of the file's last part, without the accents: "Object Entity Instances" in English and in Portuguese */
	private static final List<String> LAST_PART_HEADINGS = Arrays.asList("Object Entity Instances", "Instncias de Entidades Objetos");
	
	private static final double VERSION_WITH_LAST_PART = 0.03;
	
	/** The last line of a complete file, a comment. It is the same in every language, because the reader looks for it. */
	private static final String END_LINE = " End of file";
	
	/** A comment near the start of a file that has {@link #END_LINE}; files of versions before 1.25.0 have neither (#3615). */
	private static final String HAS_END_LINE = " This file is complete only if it has the line: %" + END_LINE;
	
	/** The most names in one line of a message */
	private static final int LONGEST_LIST = 12;
	
	private String name = "UnBBayes Format for MEBN";
	
	private boolean toUseOrderOfUBFFile = true;
	
	/**
	 * This default constructor is made public for plugin support.
	 * @deprecated use {@link #getInstance()} instead.
	 */
	public UbfIO() {
		super();
		this.prowlIO = new PrOwlIO();
		//Debug.setDebug(true);
	}		
	/**
	 * Construction method for UbfIO
	 * @return UbfIO instance
	 */
	public static UbfIO getInstance() {
		return new UbfIO();
	}
	
	
	
	/**
	 * Goes to the next word, number or sign of the line. Every loop over a line uses it: at the end of the file the tokenizer
	 * gives TT_EOF again and again, so a loop that waits for the end of the line alone never ends (#3499).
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
	 * Reads the name after a declarator such as "Node=". A name that starts with a digit is one word too: older versions
	 * of the editor took such names (#3243), and as a number and a word they were not found, so the file didn't open (#3246).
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
	
	/**
	 * Reads the names up to the end of the line. As in {@link #readName(StreamTokenizer)}, one can start with a digit. A name in
	 * quotation marks can have any character; {@link #quoted(String)} writes them.
	 *
	 * @param st right after the declarator
	 */
	private static List<String> readNames(StreamTokenizer st) throws IOException {
		List<String> names = new ArrayList<String>();
		st.ordinaryChars('0', '9'); // as in readName
		st.wordChars('0', '9');
		try {
			while (nextInLine(st)) {
				if (st.ttype == StreamTokenizer.TT_WORD || st.ttype == '"' && !st.sval.isEmpty()) {
					names.add(st.sval);
				}
			}
			return names;
		} finally {
			st.parseNumbers();
		}
	}
	
	/** @return what the line has after its declarator, in quotation marks or a number; null if it has nothing */
	private static String readValue(StreamTokenizer st) throws IOException {
		if (!nextInLine(st)) {
			st.pushBack();
			return null;
		}
		return st.ttype == StreamTokenizer.TT_NUMBER ? st.nval == Math.rint(st.nval) ? Long.toString((long) st.nval) : Double.toString(st.nval) : st.sval;
	}
	
	/** @return the name as {@link #readNames(StreamTokenizer)} reads it; the versions before 1.26.0 skip one in quotation marks */
	private static String quoted(String name) {
		return name.matches("[\\p{L}0-9_]+") ? name : '"' + name.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
	}
	
	/**
	 * Puts a node's states in the order of the file (#3293). {@link IResidentNode#getPossibleValueIndex(String)} is no help here:
	 * it is the place in the alphabetical order, which the compiler uses.
	 *
	 * @param states the node's own list
	 * @param names  in the order of the file; one that isn't a state is skipped, and states that aren't named come last
	 */
	private static void orderStates(List<StateLink> states, List<String> names) {
		int next = 0;
		for (String name : names) {
			for (int i = next; i < states.size(); i++) {
				Entity state = states.get(i).getState();
				if (state != null && name.equals(state.getName())) {
					states.add(next++, states.remove(i));
					break;
				}
			}
		}
	}
	
	/**
	 * Finds the .owl file that a .ubf file names. It is beside the .ubf. A model that was saved through a linked folder has
	 * the full path instead of the name (#3244); then the file beside the .ubf goes first, because the two may have been
	 * copied to another folder since.
	 */
	private static File findProwlFile(File ubfFile, String owlFilePath) throws IOException {
		// absolute first: a file name with no folder has no parent (#3055)
		File folder = ubfFile.getAbsoluteFile().getParentFile().getCanonicalFile();
		File named = new File(owlFilePath);
		if (named.isAbsolute()) {
			File beside = new File(folder, named.getName());
			return beside.exists() ? beside : named;
		}
		return new File(folder, owlFilePath);
	}
	
	private MFrag searchMFrag(String name , MultiEntityBayesianNetwork mebn) {
		//System.out.println("- searching for MFrag ");
		for (Iterator iter = mebn.getDomainMFragList().iterator(); iter.hasNext();) {
			MFrag element = (MFrag) iter.next();
			//System.out.println("- searching MFrag " + name + " on " + element.getName());
			if (name.equals(element.getName())) {
				return element;
			}
		}		
		return null;
	}
	
	
	private Node searchNode(String name , MFrag mfrag) {
		for (Iterator iter = mfrag.getResidentNodeList().iterator(); iter.hasNext();) {
			Node element = (Node) iter.next();
			if (name.equals(element.getName())) {
				return element;
			}
		}
		for (Iterator iter = mfrag.getInputNodeList().iterator(); iter.hasNext();) {
			Node element = (Node) iter.next();
			if (name.equals(element.getName())) {
				return element;
			}
		}
		for (Iterator iter = mfrag.getContextNodeList().iterator(); iter.hasNext();) {
			Node element = (Node) iter.next();
			if (name.equals(element.getName())) {
				return element;
			}
		}
		for (Iterator iter = mfrag.getOrdinaryVariableList().iterator(); iter.hasNext();) {
			Node element = (Node) iter.next();
			if (name.equals(element.getName()) ) {
				return element;
			}
		}
		return null;
	}
	
	
	private double readVersion (StreamTokenizer st) throws IOException {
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
	
	private String readOwlFile (StreamTokenizer st) throws IOException {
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
	
	
	private void updateMTheory(StreamTokenizer st, MultiEntityBayesianNetwork mebn ) 
						throws IOException {
		
		//System.out.println("Updating MTheory");
		
		while (st.nextToken() != st.TT_EOF) {
			
			//System.out.println(">> Read (str)" + st.sval + " from UBF");
			//System.out.println(">> Read (number)" + st.nval + " from UBF");
			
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
				readName(st); // the model's name comes from the .owl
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
	
	
	private void updateMFrag(StreamTokenizer st, MultiEntityBayesianNetwork mebn ) 
				throws IOException, ClassCastException {

		MFrag mfrag = null;
		
		//System.out.println("Updating MFrag");
		
		
		// this orderingIndex will be used to reorder the mebn elements according to the appearance order in UBF file
		int mfragOrderingIndex = 0; 
		while (st.nextToken() != st.TT_EOF) {
			//System.out.println(">> Read (str)" + st.sval + " from UBF");
			//System.out.println(">> Read (number)" + st.nval + " from UBF");
			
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
				String mfragName = readName(st);
				mfrag = mfragName == null ? null : this.searchMFrag(mfragName, mebn);
				if (mfrag == null) {
					// its lines are skipped, up to the next MFrag: they aren't about the MFrag before this one
					System.err.println(MessageFormat.format(resource.getString("UbfElementNotInOwl"), mfragName));
					continue;
				} else {
					if (this.isToUseOrderOfUBFFile()) {
						// put mfrag to the expected position (orderingIndex)
						// Note: this code expects that changes on mebn.getMFragList() will influence the order of MFrags in mebn (i.e. getMFragList does not return a copy of the actual list)
						try {
							Collections.swap(mebn.getMFragList(), mfragOrderingIndex, mebn.getMFragList().indexOf(mfrag));
							Debug.println(this.getClass(), 
									"Swapped MFrag \"" + mfrag.getName() 
									+ "\" to the position " + mfragOrderingIndex);
							mfragOrderingIndex++;
						} catch (Exception e) {
							Debug.println(this.getClass(), 
									"Could not place MFrag \"" + mfrag.getName() 
									+ "\" in the position " + mfragOrderingIndex + ".", e);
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
			// where the frame is in the drawing of the full MTheory (#4745)
			if (this.getToken("MapPositionDeclarator").equals(st.sval) && nextNumber(st)) {
				double x = st.nval;
				if (nextNumber(st)) {
					mfrag.setMapPosition(new java.awt.geom.Point2D.Double(x, st.nval));
				}
			}
			
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			// treats nodes
			if ( this.getToken("NodeDeclarator").equals(st.sval)  )  {
				st.pushBack();
				//System.out.println("Node declaration found ");
				
				try  {
					this.updateNode(st,(MFrag)mfrag);
				} catch (ClassCastException e) {
					throw new ClassCastException(resource.getString("MFragTypeException"));
				}
				
			}
			
			
		} // while not EOF
	}
	
	/**
	 * Gives the ordered entities their order. Instances that the .owl file has and this one doesn't name stay in the model without
	 * an order, and the user hears which ones: they used to disappear without a word (#3584).
	 */
	private void updateObjectEntities(StreamTokenizer st, MultiEntityBayesianNetwork mebn ) 
	throws IOException, ClassCastException {
		
		ObjectEntity objectEntity = null;
		List<String> unplaced = new ArrayList<String>(); // the .owl file's instances of the entity that have no place yet
		while (st.nextToken() != st.TT_EOF) {
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			if ( this.getToken("ObjectEntityDeclarator").equals(st.sval) )  {
				keepUnplaced(objectEntity, unplaced, mebn);
				unplaced.clear();
				String entityName = readName(st);
				objectEntity = entityName == null ? null : mebn.getObjectEntityContainer().getObjectEntityByName(entityName);
				if (objectEntity != null) {
					for (ObjectEntityInstance entityInstance : objectEntity.getInstanceList()) {
						unplaced.add(entityInstance.getName());
					}
					// an entity can become ordered only while it has no instances
					mebn.getObjectEntityContainer().clearAllInstances(objectEntity);
					try {
						objectEntity.setOrdereable(true);
					} catch (ObjectEntityHasInstancesException e) {
						e.printStackTrace();
					}
				}
			} else if (objectEntity != null && this.getToken("EntityInstancesDeclarator").equals(st.sval) )  {
				List<String> names = readNames(st);
				// the reader of the .owl file puts _ before a name that starts with a digit (#3264)
				names.replaceAll(name -> !unplaced.contains(name) && Character.isDigit(name.charAt(0)) ? "_" + name : name);
				names.retainAll(unplaced); // only the instances that the .owl file has too
				if (st.ttype == StreamTokenizer.TT_EOF && !names.isEmpty()) {
					// the file may end inside the last name: T1 can be what is left of T10
					String last = names.get(names.size() - 1);
					if (unplaced.stream().anyMatch(name -> name.startsWith(last) && !names.contains(name))) {
						names.remove(names.size() - 1);
					}
				}
				ObjectEntityInstanceOrdereable prev = null; 
				for (String name : names) {
					if (unplaced.remove(name)) { // once, also when the file names it twice
						ObjectEntityInstanceOrdereable instance = addInstance(name, objectEntity, mebn);
						if (instance != null) {
							instance.setPrev(prev);
							if (prev != null) {
								prev.setProc(instance);
							}
							prev = instance;
						}
					}
				}
			}
		} // while not EOF
		keepUnplaced(objectEntity, unplaced, mebn);
	}
	
	/** Adds the instances that have no place in the order, and says so when that leaves the order incomplete. */
	private void keepUnplaced(ObjectEntity entity, List<String> unplaced, MultiEntityBayesianNetwork mebn) {
		Collections.sort(unplaced); // the .owl file gives them in any order
		for (String name : unplaced) {
			addInstance(name, entity, mebn);
		}
		if (!unplaced.isEmpty() && StepOrder.isMissing(entity)) {
			mebn.addOpeningNotice(MessageFormat.format(resource.getString("UbfOrderIncomplete"), entity.getName(), listOf(unplaced)));
		}
	}

	/** @return the names for a message, which says how many there are more if the list is long */
	private String listOf(List<String> names) {
		int shown = names.size() > LONGEST_LIST ? LONGEST_LIST - 1 : names.size();
		String list = String.join(", ", names.subList(0, shown));
		return shown == names.size() ? list : MessageFormat.format(getResource().getString("UbfNamesMore"), list, names.size() - shown);
	}
	
	private static ObjectEntityInstanceOrdereable addInstance(String name, ObjectEntity entity, MultiEntityBayesianNetwork mebn) {
		try {
			ObjectEntityInstanceOrdereable instance = (ObjectEntityInstanceOrdereable) entity.addInstance(name);
			mebn.getObjectEntityContainer().addEntityInstance(instance);
			return instance;
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
	
	/**
	 * Whether the file ends before its last part. Since version {@value #VERSION_WITH_LAST_PART}, every file has the heading of that
	 * part, in English or Portuguese, also when no entity is ordered. After it come two lines for each ordered entity. A file that says
	 * near its start that it has an end line is complete only with that line (#3615).
	 */
	private boolean endsTooEarly(File file, double version) throws IOException {
		if (version < VERSION_WITH_LAST_PART) {
			return false;
		}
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
	 * The instances of an ordered entity are made again in the order of the .ubf file, after the .owl file's formulas were read.
	 * A formula that names one gets the new instance. With the old one, it would keep the old name when the entity is renamed (#3545).
	 */
	private static void useNewInstancesInFormulas(MultiEntityBayesianNetwork mebn) {
		Map<String, ObjectEntityInstance> instances = new HashMap<String, ObjectEntityInstance>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				instances.put(instance.getName(), instance);
			}
		}
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				useNewInstances(context.getFormulaTree(), instances);
			}
		}
	}

	private static void useNewInstances(NodeFormulaTree formula, Map<String, ObjectEntityInstance> instances) {
		if (formula == null) {
			return;
		}
		if (formula.getEntity() instanceof ObjectEntityInstance && instances.containsKey(formula.getEntity().getName())) {
			formula.setNodeVariable(instances.get(formula.getEntity().getName()));
		}
		for (NodeFormulaTree child : formula.getChildren()) {
			useNewInstances(child, instances);
		}
	}

	private void updateNode(StreamTokenizer st, MFrag mfrag) throws IOException {
		
		Node node = null;
		//System.out.println("Updating Nodes");
		
		// the following indexes are used to reorder the nodes within the mfrag
		int residentNodeIndex = 0;
		int inputNodeIndex = 0;
		int contextNodeIndex = 0;
		int ordinaryVariableIndex = 0;
		NumberLines numbers = new NumberLines();
		while (st.nextToken() != st.TT_EOF ) {
			//System.out.println(">> Read (str)" + st.sval + " from UBF");
			//System.out.println(">> Read (number)" + st.nval + " from UBF");
			if (st.ttype != st.TT_WORD) {
				continue;
			}
			//	finishing condition
			if (this.getToken("MFragDeclarator").equals(st.sval) ) {
				st.pushBack();
				//System.out.println("Next MFrag Found");
				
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
				String nodeName = readName(st);
				node = nodeName == null ? null : this.searchNode(nodeName, mfrag);
				if (node == null) {
					// its lines are skipped, up to the next node
					System.err.println(MessageFormat.format(resource.getString("UbfElementNotInOwl"), nodeName));
					continue;
				} else {
					// reorder node by its type
					if (this.isToUseOrderOfUBFFile()) {
						if (node instanceof IResidentNode) {
							try {
								Collections.swap(mfrag.getResidentNodeList(), residentNodeIndex, mfrag.getResidentNodeList().indexOf(node));
								Debug.println(this.getClass(), "Swapping resident node " + node.getName() + " to index " + residentNodeIndex);
								residentNodeIndex++; // we should update index only on success.
							} catch (Exception e) {
								Debug.println(this.getClass(), "Could not reorder resident node " + node.getName() + " to index " + residentNodeIndex, e);
							}
						} else if (node instanceof InputNode) {
							try {
								Collections.swap(mfrag.getInputNodeList(), inputNodeIndex, mfrag.getInputNodeList().indexOf(node));
								Debug.println(this.getClass(), "Swapping input node " + node.getName() + " to index " + inputNodeIndex);
								inputNodeIndex++; // we should update index only on success.
							} catch (Exception e) {
								Debug.println(this.getClass(), "Could not reorder input node " + node.getName() + " to index " + inputNodeIndex, e);
							}
						} else if (node instanceof ContextNode) {
							try {
								Collections.swap(mfrag.getContextNodeList(), contextNodeIndex, mfrag.getContextNodeList().indexOf(node));
								Debug.println(this.getClass(), "Swapping context node " + node.getName() + " to index " + contextNodeIndex);
								contextNodeIndex++; // we should update index only on success.
							} catch (Exception e) {
								Debug.println(this.getClass(), "Could not reorder context node " + node.getName() + " to index " + contextNodeIndex, e);
							}
						} else if (node instanceof OrdinaryVariable){
							try {
								Collections.swap(mfrag.getOrdinaryVariableList(), ordinaryVariableIndex, mfrag.getOrdinaryVariableList().indexOf(node));
								Debug.println(this.getClass(), "Swapping ordinary variable " + node.getName() + " to index " + ordinaryVariableIndex);
								ordinaryVariableIndex++; // we should update index only on success.
							} catch (Exception e) {
								Debug.println(this.getClass(), "Could not reorder ordinary variable " + node.getName() + " to index " + ordinaryVariableIndex, e);
							}
						} else {
							Debug.println(this.getClass(), "The type of node is unknown: " + node.getClass().getName());
						}
					}
				}
			}
			
			
			if (node == null) {
				continue;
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
				continue;
			}
//			 Set node size (height,width)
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
				continue;
			}
			// determine the order of possible values
			if ( this.getToken("PossibleValuesOrder").equals(st.sval)  )  {
				List<String> names = readNames(st);
				if (node instanceof IResidentNode && this.isToUseOrderOfUBFFile()) {
					orderStates(((IResidentNode)node).getPossibleValueLinkList(), names);
				}
			}
			if (NumberLines.isDeclarator(st.sval)) {
				String declarator = st.sval;
				String value = readValue(st);
				if (node instanceof ResidentNode) {
					numbers.add((ResidentNode) node, declarator, value);
				}
			}
				
		} // while not EOF
		numbers.apply(mfrag, resource);
	}
	

	
	
	
	/* (non-Javadoc)
	 * @see unbbayes.io.BaseIO#load(java.io.File)
	 */
	public Graph load(File input) throws LoadException, IOException {
		return this.loadMebn(input);
	}
	
	/**
	 * Delegates to load {@link #load(File)} after setting
	 * {@link #setToUseOrderOfUBFFile(isToUseOrderOfUBFFile)}
	 * @see unbbayes.io.BaseIO#load(java.io.File)
	 * @param input the input file in .ubf (or .owl) format
	 * @param isToUseOrderOfUBFFile if true, the elements in the loaded {@link Graph} will 
	 * be ordered respecting the appearance order within the UBF file.
	 */
	public Graph load(File input, boolean isToUseOrderOfUBFFile) throws LoadException, IOException {
		this.setToUseOrderOfUBFFile(isToUseOrderOfUBFFile);
		return this.load(input);
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.io.BaseIO#save(java.io.File, unbbayes.prs.Graph)
	 */
	public void save(File output, Graph net) throws IOException {
		askedToCheckSteps = false;
		refuseNumbersInOtherFormats((MultiEntityBayesianNetwork) net);
		this.saveMebn(output, (MultiEntityBayesianNetwork)net);
		((MultiEntityBayesianNetwork)net).markSaved(); // here, because the PR-OWL 2 formats have a saveMebn of their own
		if (!askedToCheckSteps) { // the same goes for this
			askToCheckSteps((MultiEntityBayesianNetwork) net);
		}
		if (!keepsGloballyExclusive()) {
			tellLostMarks((MultiEntityBayesianNetwork) net);
		}
	}

	/**
	 * @return whether the files have the mark <i>Globally exclusive</i> of a state ({@link StateLink#isGloballyExclusive()}). PR-OWL 2 has no
	 *         place for it, so its formats say no, and the user hears it when a model with such states is saved (#3837).
	 */
	protected boolean keepsGloballyExclusive() {
		return true;
	}

	/** Names the states whose mark isn't in the file. Once, until other states have the mark. */
	private void tellLostMarks(MultiEntityBayesianNetwork mebn) {
		List<String> states = new ArrayList<String>();
		for (MFrag mFrag : mebn.getMFragList()) {
			for (ResidentNode node : mFrag.getResidentNodeList()) {
				for (StateLink link : node.getPossibleValueLinkList()) {
					if (link.isGloballyExclusive()) {
						states.add(MessageFormat.format(getResource().getString("UbfStateOfNode"), link.getState().getName(), node.getName()));
					}
				}
			}
		}
		String text = states.isEmpty() ? null : MessageFormat.format(getResource().getString("UbfMarksNotKept"), listOf(states));
		if (text != null && !(text.equals(toldMarks) && toldMarksOf.get() == mebn)) {
			mebn.giveSaveNotice(text);
		}
		toldMarks = text;
		toldMarksOf = new WeakReference<MultiEntityBayesianNetwork>(mebn);
	}

	/**
	 * The PR-OWL 2 formats have a saveMebn of their own, which would save a number as a node without states. This is here so that it also
	 * holds for the PR-OWL 2 plug-ins that are older than numbers (#2595).
	 */
	private void refuseNumbersInOtherFormats(MultiEntityBayesianNetwork mebn) throws IOException {
		try {
			if (getClass().getMethod("saveMebn", File.class, MultiEntityBayesianNetwork.class).getDeclaringClass() != UbfIO.class) {
				refuseNumbers(mebn);
			}
		} catch (NoSuchMethodException e) {
			throw new IllegalStateException(e); // this class has it
		}
	}

	/**
	 * For a file format that can't hold a number: call it before anything is written.
	 * @throws IOException if a node stands for a number; the message names the nodes and says what keeps them
	 */
	public static void refuseNumbers(MultiEntityBayesianNetwork mebn) throws IOException {
		List<String> names = NumberLines.numbers(mebn);
		if (!names.isEmpty()) {
			throw new unbbayes.io.SaveRefusedException(MessageFormat.format(unbbayes.util.ResourceController.newInstance().getBundle(
					unbbayes.io.mebn.resources.IoUbfResources.class.getName()).getString("NumbersNotSaved"), String.join(", ", names)),
					UbfIO.class);
		}
	}

	/** Says so when steps had no order: the file gives them one, so opening it won't show that it was missing (#3550). */
	private void askToCheckSteps(MultiEntityBayesianNetwork mebn) {
		askedToCheckSteps = true;
		String unordered = StepOrder.savedWithoutOrder(mebn);
		if (unordered != null) {
			mebn.giveSaveNotice(unordered);
		}
	}
	
	/**
	 * Convert a token type to .ubf syntax. Search for UBF syntax.
	 * @param token identifier to be searched
	 * @return string representing that entity in .ubf syntax
	 * @see this.tokens
	 */
	protected String getToken(String s) throws IllegalArgumentException {
		
		for (int i = 0 ; i < tokens.length; i++  ) {
			if (tokens[i][0].equals(s) ) {
				return tokens[i][1];
			}
		}
		throw new IllegalArgumentException(this.resource.getString("InvalidSyntax"));
	}
	
	/**
	 * Sets a token value. Use it only if you want to change UBF synax in runtime.
	 * @param s: token identifier to be searched
	 * @param newValue: new value for s
	 * @return string representing that entity in .ubf syntax
	 * @see this.tokens
	 */
	protected void setToken(String s, String newValue) throws IllegalArgumentException {
		
		for (int i = 0 ; i < tokens.length; i++  ) {
			if (tokens[i][0].equals(s) ) {
				tokens[i][1] = newValue;
			}
		}
		throw new IllegalArgumentException(this.resource.getString("InvalidSyntax"));
	}
	
	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.MebnIO#loadMebn(java.io.File)
	 */
	public MultiEntityBayesianNetwork loadMebn(File file) throws IOException,
			IOMebnException {
		
		// use PR-OWL loader if this file is a .owl instead of .ubf
		if (file.getName().toLowerCase().endsWith("."+this.PROWL_EXTENSION.toLowerCase())) {
			MultiEntityBayesianNetwork alone = this.prowlIO.loadMebn(file);
			NumberLines.noticeMissingTypes(alone, resource);
			return alone;
		}

//		GUICommand cancelCommand = new GUICommand(){
//
//			public void execute() {
//				UbfIO.this.prowlIO.getLoader().cancel(); 
//			}
//			
//		}; 
		
//		ProgressBarPanel progressBar = new ProgressBarPanel(); 
//        createAndShowProgressBar(progressBar);
//        this.prowlIO.getLoader().attach(progressBar); 
//        progressBar.update(); 
        
		MultiEntityBayesianNetwork mebn = null;	// target mebn
		
		// Inicially, deducing default owl file name in case we dont find it
		String owlFilePath = file.getPath().substring(0,file.getPath().lastIndexOf(this.FILE_EXTENSION)) 
						+ PROWL_EXTENSION;
        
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
		if (VERSION_WITH_NUMBERS < version) {
			reader.close();
			throw new IOMebnException(resource.getString("IncompatibleVersion"));
		}
		
		// Read correspondent owl file name
		try {
			owlFilePath = this.readOwlFile(st);
		} catch (IOException e) {
			reader.close();
			throw e;
		}
		
		prowlFile = findProwlFile(file, owlFilePath);
		
		Debug.println("Opening .owl file: " + prowlFile);
		
		// Extracting owl file
		try {
			if (!prowlFile.exists()) {
				throw new IOException(this.resource.getString("NoProwlFound"));
			}
		
			mebn = this.prowlIO.loadMebn(prowlFile);
		} catch(Exception e) {
			reader.close();
			e.printStackTrace();
			throw new IOException(e.getLocalizedMessage() + " : " + this.resource.getString("InvalidProwlScheme"));
		}
		
		//System.out.println("\n\nLoading UBF config");
		
		// trating global data (MTheory)		
		try {
			this.updateMTheory(st,mebn);
		} catch (Exception e) {
			System.err.println(e.getLocalizedMessage() + " : "
					+ resource.getString("MTheoryConfigError"));
		}
		
		// treating local data (MFrag)
		try {
			this.updateMFrag(st,mebn);
		} catch (Exception e) {
			// the reader stays open: the entities' instances are read next, and a closed one hid this error (#3246)
			e.printStackTrace();
			System.err.println(e.getLocalizedMessage() + " : "
					+ resource.getString("MFragConfigError"));
		}

		if (endsTooEarly(file, version)) {
			mebn.addOpeningNotice(MessageFormat.format(resource.getString("UbfIncomplete"), file.getName(), prowlFile.getName()));
		}
		
	    // treating object entity (instances) information (mainly, ordenable entities)
		updateObjectEntities(st, mebn);
		useNewInstancesInFormulas(mebn);

		reader.close();
		
		return mebn;
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.MebnIO#saveMebn(java.io.File, unbbayes.prs.mebn.MultiEntityBayesianNetwork)
	 */
	public void saveMebn(File file, MultiEntityBayesianNetwork mebn)
			throws IOException, IOMebnException {
		// both files are complete before an old one is replaced, and the .ubf comes last (#3242)
		SafeSave.write(withExtension(file), written -> writeFiles(written, mebn));
		askToCheckSteps(mebn);
	}

	/** Writes the .ubf file, and its .owl beside it. */
	private void writeFiles(File file, MultiEntityBayesianNetwork mebn) throws IOException, IOMebnException {
		// Create .owl placeholder
		File prowlFile = prowlFileOf(file);
		
		// save .owl
		try {
			this.prowlIO.saveMebn(prowlFile,mebn);
		} catch(ConditionNotSavedException | SafeSave.NotWrittenException e) {
			throw e; // it says what the user can repair
		} catch(Exception e) {
			e.printStackTrace();
			throw new IOException(e.getLocalizedMessage() + " : " + this.resource.getString("UnknownPrOWLError"));
		}
		
		SafeSave.print(file, out -> writeUbf(out, prowlFile.getName(), mebn));
	}

	/** Writes what the .ubf file has: the name of its .owl file, which is beside it, and where each node is drawn. */
	private void writeUbf(PrintStream out, String prowlFileName, MultiEntityBayesianNetwork mebn) {
		// Save .ubf header
		out.println(this.getToken("CommentInitiator") + resource.getString("UBFFileHeader"));
		out.println(this.getToken("CommentInitiator") + HAS_END_LINE);
		out.println(this.getToken("VersionDeclarator") 
				  + this.getToken("AttributionSeparator") + (NumberLines.numbers(mebn).isEmpty() ? ubfVersion : VERSION_WITH_NUMBERS));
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
			if (mfrag.getMapPosition() != null) {
				out.println(this.getToken("MapPositionDeclarator") + this.getToken("AttributionSeparator")
						+ mfrag.getMapPosition().getX() + this.getToken("ArgumentSeparator") + mfrag.getMapPosition().getY());
			}
			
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
						NumberLines.write(out, node);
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
					instances+= quoted(instance.getName()) + this.getToken("ArgumentSeparator");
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
	 * @return Returns the resource.
	 */
	public ResourceBundle getResource() {
		return resource;
	}



	/**
	 * @param resource The resource to set.
	 */
	public void setResource(ResourceBundle resource) {
		this.resource = resource;
	}
	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.MebnIO#getFileExtension()
	 */
	public String getFileExtension() {
		return this.FILE_EXTENSION;
	}
	
	/**
	 * Checks if file extension is compatible to what this i/o expects.
	 * @see #supports(File, boolean)
	 * @param extension
	 * @param isLoadOnly
	 * @return
	 */
	public boolean supports(String extension, boolean isLoadOnly) {
		for (String ext : this.getSupportedFileExtensions(isLoadOnly)) {
			if (ext.equalsIgnoreCase(extension)) {
				return true;
			}
		}
		return false;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFileExtensions(boolean)
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return (isLoadOnly?SUPPORTED_EXTENSIONS_LOAD:SUPPORTED_EXTENSIONS);
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFilesDescription(boolean)
	 */
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		if (isLoadOnly) {
			return "UnBBayes File (.ubf), PR-OWL (.owl)";
		} else {
			return "UnBBayes File (.ubf)";
		}
	}
	
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#supports(java.io.File, boolean)
	 */
	public boolean supports(File file, boolean isLoadOnly) {
		String fileExtension = null;
		try {
			if (file.isDirectory()) {
				// do not support directory
				return false;
			}
			int index = file.getName().lastIndexOf(".");
			if (!isLoadOnly && index < 0) {
				// force this to support saving files with no extension
				return true;
			}
			if (index >= 0) {
				fileExtension = file.getName().substring(index + 1);
			}
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
		if (!this.supports(fileExtension, isLoadOnly)) {
			return false;
		}
		// #2620: several readers claim .ubf (UnBBayes File, PR-OWL 2.0, PR-OWL 2 RL...). For an existing .ubf to open,
		// claim it only if this reader is the one for the version the file declares, so File > Open does not ask.
		// A subclass that does not declare its own rule (a PR-OWL 2 or RL reader built before this change, installed
		// with this MEBN) would inherit "up to 0.04" and refuse its own files, so it keeps claiming every .ubf.
		if (isLoadOnly && FILE_EXTENSION.equalsIgnoreCase(fileExtension) && file.isFile()
				&& declaresUbfVersionRule(this.getClass())) {
			Double declared = readDeclaredUbfVersion(file);
			if (declared != null) {
				return this.claimsUbfVersion(declared.doubleValue());
			}
		}
		return true;
	}

	/**
	 * Whether this reader opens a .ubf file that declares the given version (#2620). Every UBF reader writes its
	 * own version in the file's first line ({@code Version=0.04} for this one, {@code 2.0} for PR-OWL 2,
	 * {@code 2.5} for PR-OWL 2 RL), so the version names the reader that wrote the file. This reader takes the
	 * UBF versions up to its newest ({@value #VERSION_WITH_NUMBERS}); readers of newer formats override this method.
	 *
	 * @param declared the version in the file's {@code Version=} line
	 * @return true if this reader should be offered to open the file
	 * @see #readDeclaredUbfVersion(File)
	 */
	protected boolean claimsUbfVersion(double declared) {
		return declared <= VERSION_WITH_NUMBERS;
	}

	/**
	 * Whether {@link #claimsUbfVersion(double)} applies to readers of this class (#2620): true for UbfIO itself and
	 * for a subclass that declares (or inherits from a class below UbfIO) its own {@code claimsUbfVersion}. A
	 * subclass compiled before #2620, such as UbfIO2 of PR-OWL 2 1.2.14 or the text-mode UbfIO2Simple of 1.1.0, has
	 * none: with UbfIO's rule it would refuse the PR-OWL 2 files it reads, so it keeps claiming every .ubf, as
	 * before. MEDGUBFIO, which reads the files UbfIO reads, has none either, and keeps that behaviour too.
	 *
	 * @param readerClass the reader's runtime class
	 * @return true if the reader's own version rule decides which .ubf files it claims
	 */
	static boolean declaresUbfVersionRule(Class<?> readerClass) {
		for (Class<?> c = readerClass; c != null && c != UbfIO.class; c = c.getSuperclass()) {
			try {
				c.getDeclaredMethod("claimsUbfVersion", double.class);
				return true;
			} catch (NoSuchMethodException e) {
				// not declared here: look at the superclass
			}
		}
		return readerClass == UbfIO.class;
	}

	/**
	 * Reads the version a .ubf file declares: the value of its first declaration, {@code Version=<number>},
	 * skipping blank lines and {@code %} comments (#2620).
	 *
	 * @param file the .ubf file
	 * @return the version, or null if the file cannot be read or does not start with a readable version; callers
	 *         then fall back to the file extension
	 */
	public static Double readDeclaredUbfVersion(File file) {
		BufferedReader reader = null;
		try {
			reader = new BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(file),
					java.nio.charset.StandardCharsets.ISO_8859_1));
			for (int i = 0; i < 50; i++) {
				String line = reader.readLine();
				if (line == null) {
					return null;
				}
				line = line.trim();
				if (line.length() == 0 || line.startsWith("%")) {
					continue;
				}
				java.util.regex.Matcher m = java.util.regex.Pattern
						.compile("Version\\s*=\\s*([0-9]+(\\.[0-9]+)?)").matcher(line);
				return m.lookingAt() ? Double.valueOf(m.group(1)) : null;
			}
			return null;
		} catch (Exception e) {
			Debug.println(UbfIO.class, "Could not read the version of " + file, e);
			return null;
		} finally {
			if (reader != null) {
				try {
					reader.close();
				} catch (IOException e) {
					// nothing to do
				}
			}
		}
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
	
	/**
	 * This boolean attribute indicates that this {@link UbfIO} must
	 * reorder the loaded MEBN elements respecting its appearance order
	 * in the original UBF file.
	 * @return the toUseOrderOfUBFFile
	 */
	public boolean isToUseOrderOfUBFFile() {
		return toUseOrderOfUBFFile;
	}
	
	/**
	 * This boolean attribute indicates that this {@link UbfIO} must
	 * reorder the loaded MEBN elements respecting its appearance order
	 * in the original UBF file.
	 * @param toUseOrderOfUBFFile the toUseOrderOfUBFFile to set
	 */
	public void setToUseOrderOfUBFFile(boolean toUseOrderOfUBFFile) {
		this.toUseOrderOfUBFFile = toUseOrderOfUBFFile;
	}
	/**
	 * @return the prowlIO
	 */
	public MebnIO getProwlIO() {
		return prowlIO;
	}
	/**
	 * @param prowlIO the prowlIO to set
	 */
	public void setProwlIO(MebnIO prowlIO) {
		this.prowlIO = prowlIO;
	}
	/**
	 * @return the tokens
	 */
	public String[][] getTokens() {
		return tokens;
	}
	/**
	 * @param tokens the tokens to set
	 */
	public void setTokens(String[][] tokens) {
		this.tokens = tokens;
	}

	/** @return the file that is written: a name without extension gets .ubf */
	private static File withExtension(File file) {
		return file.getName().lastIndexOf(".") < 0 ? new File(file.getPath() + "." + SUPPORTED_EXTENSIONS[0]) : file;
	}

	/** @return the PR-OWL file that is saved beside a .ubf file */
	private static File prowlFileOf(File file) {
		return new File(file.getPath().substring(0, file.getPath().lastIndexOf(FILE_EXTENSION)) + PROWL_EXTENSION);
	}

	/**
	 * Saving writes X.ubf, and the files of the PR-OWL format beside it: X.owl, which has the model (issue #3047). This overrides a method that
	 * BaseIO has since core 4.52.0. The module builds against an older core, so there is no Override annotation yet.
	 */
	public List<File> getFilesWritten(File output, Graph graph) {
		File file = withExtension(output);
		List<File> files = new ArrayList<File>();
		files.add(file);
		if (file.getPath().lastIndexOf(FILE_EXTENSION) >= 0) {
			File prowlFile = prowlFileOf(file);
			MebnIO io = getProwlIO(); // subclasses save with another one
			files.addAll(io instanceof PrOwlIO ? ((PrOwlIO) io).getFilesWritten(prowlFile, graph) : Collections.singletonList(prowlFile));
		}
		return files;
	}

	/** Choosing this format over a PR-OWL 2 model's own files loses the ontology's OWL properties and facts (#2223). */
	@Override
	public String getSaveOverQuestion(Graph graph) {
		// not for the PR-OWL 2 formats, which extend this class and keep the ontology
		return getClass() == UbfIO.class && graph instanceof unbbayes.prs.mebn.OwlLinkedNetwork
				? unbbayes.util.ResourceController.newInstance()
						.getBundle(unbbayes.io.mebn.resources.IoUbfResources.class.getName()).getString("SaveOverOwl")
				: null;
	}

	/**
	 * A line for <i>Save as</i> only where something would be lost: the model is linked with an OWL ontology. The
	 * readers that keep the ontology say their own line instead.
	 */
	@Override
	public String getSaveSummary(Graph graph) {
		return graph instanceof OwlLinkedNetwork ? resource.getString("SaveSummaryWithoutOwl") : null;
	}
}
