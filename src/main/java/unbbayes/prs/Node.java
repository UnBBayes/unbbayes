package unbbayes.prs;

import java.awt.Color;
import java.awt.Point;
import java.awt.geom.Point2D;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.ArrayMap;
import unbbayes.util.Debug;
import unbbayes.util.SerializablePoint2D;

/**
 * A class representing a generic node containing graphical/visual information.
 * <p>
 * <b>Equality and hashing (issue #37).</b> Two nodes are {@link #equals(Object) equal} when
 * they have the same {@linkplain #getName() name}, and {@link #hashCode()} is the hash of the
 * name. The name is mutable ({@link #setName(String)}), so:
 * <ul>
 * <li>do not rename a node while it is a key of a {@link java.util.HashMap}, an element of a
 * {@link java.util.HashSet} or of any other hash-based collection: after the rename it sits
 * in the bucket of its old name, and lookups, {@code contains} and {@code remove} miss it;</li>
 * <li>two different node objects with the same name (a deleted node and the node that took
 * its name, a node and its clone in another network) are equal, so a hash map keyed by
 * nodes keeps only one of them;</li>
 * <li>for a map or set that means "this very node object" (shapes, undo snapshots, paste
 * bookkeeping), use {@link java.util.IdentityHashMap} or
 * {@code Collections.newSetFromMap(new IdentityHashMap<>())}, or compare with {@code ==};</li>
 * <li>where matching by name is the point (e.g. finding the node with the same name in a
 * cloned network), say so with {@link SameName}: from Core 5.0 on a node is to be equal only
 * to itself.</li>
 * </ul>
 * {@link Network} keeps its own name index up to date through
 * {@link NodeNameChangedListener}; other caches keyed by nodes must either be rebuilt
 * after a rename or be keyed by identity.
 * 
 * @author Michael 
 * @author Rommel Carvalho (rommel.caralho@gmail.com)
 * 
 * @version 04/18/2009
 * @author Shou Matsumoto
 * 		   Refactor: interface extraction -> INode
 */
public abstract class Node implements Serializable, 
                                      Comparable<Node>, INode{

	/**
	 * 
	 */
	private static final long serialVersionUID = 6852804931629660275L;
	
	static {
		EqualByName.start();
	}
	
	private String description;
	protected String name;
	protected String label;

	//by young	
	public static Point DEFAULT_SIZE = new Point(80,60); 
	
	protected SerializablePoint2D position;
	//by young	
	protected Color backColor;
	//by young
	protected SerializablePoint2D size = new SerializablePoint2D(DEFAULT_SIZE.getX(), DEFAULT_SIZE.getY());
	protected SerializablePoint2D sizeVariable = new SerializablePoint2D();
	protected boolean sizeIsVariable = false;

	protected ArrayList<Node> parents;
	private ArrayList<Node> children;
	
	/**
	 * @deprecated direct access to this list is discouraged. Should use methods like {@link #getStateAt(int)} or {@link #appendState(String)} instead.
	 */
	protected List<String> states;
	
	private ArrayList<Node> adjacents;
	private boolean bSelected;
	private String explanationDescription;
	private ArrayMap<String, ExplanationPhrase> phrasesMap;
	private int informationType;
	public int infoestados[];

    //by young
 	public static final String DISPLAY_MODE_ELLIPSE		= "Display Mode Ellipse";
 	public static final String DISPLAY_MODE_BAR			= "Display Mode BAR";
 	private String m_displayMode = DISPLAY_MODE_ELLIPSE;
  

	public static final int PROBABILISTIC_NODE_TYPE = 0;
	public static final int UTILITY_NODE_TYPE = 1;
	public static final int DECISION_NODE_TYPE = 2;

	public static final int DESCRIPTION_TYPE = 3;
	public static final int EXPLANATION_TYPE = 4;
	
	public static final int CONTINUOUS_NODE_TYPE = 5;
	
	public static final Pattern DEFAULT_NODE_NAME_PATTERN = Pattern.compile("[a-zA-Z_0-9]*"); //Pattern.compile("[a-zA-Z_0-9(),]*");

	/**
	 * Holds the mean of the values for each class if this is a numeric
	 * attribute node
	 */
	protected double[] mean;

	/**
	 * Holds the standard deviation of the values for each class if this is a
	 * numeric attribute node.
	 */
	protected double[] standardDeviation;

	/**
	 * Builds a new node and makes the expected
	 * initializations.
	 */
	public Node() {
		name = "";
		label = ""; // text inside node
		description = "";
		explanationDescription = "";
		adjacents = new ArrayList<Node>();
		parents = new SetList<Node>();
		children = new SetList<Node>();
		states = new ArrayList<String>();

		// width
		size.x = DEFAULT_SIZE.getX();
		// height
		size.y = DEFAULT_SIZE.getY();

		position = new SerializablePoint2D();
		bSelected = false;
		phrasesMap = new ArrayMap<String, ExplanationPhrase>();
		informationType = DESCRIPTION_TYPE;
		
		//by young
		setColor(Color.white); 
	}

	public static Point getDefaultSize(){
		return DEFAULT_SIZE;
	}
	
	

	/**
	 * Returns the type of information of this node.
	 * 
	 * @return Type of the information.
	 */
	public int getInformationType() {
		return informationType;
	}

	/**
	 * Modify the node's type of information.
	 * The types can be:
	 * 		DESCRIPTION_TYPE: for description nodes.
	 * 		EXPLANATION_TYPE: for explanation nodes.
	 * @param informationType
	 *            type of information
	 * @throws Exception
	 *            if the type of information is invalid
	 */
	public void setInformationType(int informationType) /* throws Exception */{
		if ((informationType > 2) && (informationType < 5)) {
			int old = this.informationType;
			this.informationType = informationType;
			// a node still in the description colour takes the explanation colour. Compared by value:
			// the colour objects are not shared by every node (issue #130)
			if (informationType == Node.EXPLANATION_TYPE && getNodeDescriptionColor().equals(getColor())) {
				this.setColor(getNodeExplanationColor());
			} else if (old == Node.EXPLANATION_TYPE && informationType == Node.DESCRIPTION_TYPE
					&& getNodeExplanationColor().equals(getColor())) {
				// and back: a former explanation node still in the explanation colour (issue #970)
				this.setColor(getNodeDescriptionColor());
			}
		}

	}

	/**
	 * @return colour of this node as a description node: the class-wide
	 * {@link ProbabilisticNode#getDescriptionColor()}, unless a subclass keeps one per node.
	 * @see #setInformationType(int)
	 */
	protected Color getNodeDescriptionColor() {
		return ProbabilisticNode.getDescriptionColor();
	}

	/**
	 * @return colour of this node as an explanation node: the class-wide
	 * {@link ProbabilisticNode#getExplanationColor()}, unless a subclass keeps one per node.
	 * @see #setInformationType(int)
	 */
	protected Color getNodeExplanationColor() {
		return ProbabilisticNode.getExplanationColor();
	}

	public void addExplanationPhrase(ExplanationPhrase explanationPhrase) {
		phrasesMap.put(explanationPhrase.getNode(), explanationPhrase);
	}

	public ExplanationPhrase getExplanationPhrase(String node) throws Exception {
		ExplanationPhrase ep = phrasesMap.get(node);
		if (ep == null) {
			throw new Exception("Node was not found.");
		} else {
			return (ExplanationPhrase) ep;
		}
	}

	/**
	 * Changes node's description.
	 * 
	 * @param texto
	 *            node's description.
	 */
	public void setDescription(String texto) {
		this.description = texto;
	}

	/**
	 * Set the node's name. It also causes the nodeNameChanged event to be fired.
	 * <p>
	 * The name is what {@link #equals(Object)} and {@link #hashCode()} use, so renaming a
	 * node changes its hash code: do not call this while the node is a key of a hash-based
	 * map or an element of a hash-based set (see the class comment, issue #37).
	 * 
	 * @param name
	 *            Node's name.
	 */
	public void setName(String name) {
		NodeNameChangedEvent event = new NodeNameChangedEvent(this.name, name);
		this.name = name;
		this.nameHash = name.hashCode();
		try {
			// reset label
			this.setLabel(null);	
			this.updateLabel();
		} catch (Exception e) {
			Debug.println(getClass(), "Could not reset label", e);
		}
		this.nameChanged(event);
	}

	/**
	 * Set the node's label (text of the node).
	 * 
	 * @param label
	 *            Node's label.
	 */
	public void setLabel(String label) {
		this.label = label;
	}

	/**
	 * Return the node's label (text of the node).
	 * 
	 */
	public String getLabel() {
		return label;
	}
	
	//by young
	public String updateLabel() {
		if (label == null || label.isEmpty()) {
			label = getName();
		}
		return label;
	}

	/**
	 * Sets a new list of children.
	 * @param children
	 * 			List of nodes representing the children.
	 */
	public void setChildren(ArrayList<Node> children) {
		this.children = children;
	}
	
	

	/**
	 * Sets a new list of parents.
	 * @param parents
	 * 			List of nodes representing the parents.
	 */
	public void setParents(ArrayList<Node> parents) {
		this.parents = parents;
	}
	
	public void addChild(Node child) throws InvalidParentException{
		if (child == null) {
			Debug.println(this.getClass(), "Attempt to insert null child");
			return;
		}
		if (this.children.contains(child)) {
			Debug.println(this.getClass(), "Attempt to insert duplicate child: " + child);
			return;
		}
		this.children.add(child);
	}
	
	public void removeChild(Node child) {
		this.children.remove(child);
	}
	
	public void addParent(Node parent) throws InvalidParentException{
		if (this.parents.contains(parent)) {
			Debug.println(this.getClass(), "Attempt to insert duplicate parent: " + parent);
			return;
		}

		this.parents.add(parent);
	}
	
	public void removeParent(Node parent) {
		this.parents.remove(parent);
	}

	public boolean isParentOf(Node child) {
		// boolean result=children.contains(child);
		boolean result = false;
		int j = children.size();
		try {
			for (int i = 0; i < j; i++) {
				result = ((result) || ((child.getName()) == (children.get(i)
						.getName())));
			}
		} catch (Exception ee) {
		}
		return result;
	}

	public boolean isChildOf(Node parent) {
		// boolean result=parents.contains(parent);
		boolean result = false;
		int j = parents.size();
		for (int i = 0; i < j; i++) {
			result = ((result) || ((parent.getName()) == (parents.get(i)
					.getName())));
		}
		return result;
	}

	/**
	 * Modifies the description of the explanation of the node.
	 * @param text
	 * 			A text representing the node's explanation's description.
	 */
	public void setExplanationDescription(String text) {
		this.explanationDescription = text;
	}

	/**
	 * Modifies the ArrayMap with the phrases
	 * @param phrasesMap
	 *            a new ArrayMap to be set
	 * @return the old phrasesMap.
	 */
	public ArrayMap<String, ExplanationPhrase> setPhrasesMap(
			ArrayMap<String, ExplanationPhrase> phrasesMap) {
		ArrayMap<String, ExplanationPhrase> old = this.phrasesMap;
		this.phrasesMap = phrasesMap;
		return old;
	}

	/**
	 * Obtains the name of this node.
	 * @return node's description.
	 */
	public String getDescription() {
		return description;
	}

	/**
	 * Obtains a list of adjacents.
	 * @return reference for this node's adjacents.
	 */
	public ArrayList<Node> getAdjacents() {
		return adjacents;
	}

	/**
	 * Returns the node's literal symbol.
	 * 
	 * @return node's literal abbreviation.
	 */
	public String getName() {
		return name;
	}

	/**
	 * Obtains a list of children.
	 * @return list of children.
	 */
	public ArrayList<Node> getChildren() {
		return children;
	}

	/**
	 * Obtains a list of parents.
	 * @return list of parents.
	 */
	public ArrayList<Node> getParents() {
		return parents;
	}

	/**
	 * Obtains the description of the explanation of the node.
	 * @return description of the explanation of the node
	 */
	public String getExplanationDescription() {
		return explanationDescription;
	}

	/**
	 * Obtains the ArrayMap with the phrases.
	 * @return ArrayMap with the phrases.
	 */
	public ArrayMap<String, ExplanationPhrase> getPhrasesMap() {
		return this.phrasesMap;
	}
	
	public Node getClone() throws CloneNotSupportedException{
		throw(new CloneNotSupportedException("Clone Operation not developed for node of type " + this.getType()));
	}
	
	public void clone(Node clone){
		clone.setName(this.getName());
		clone.setDescription(this.getDescription());
		clone.setSelected(this.isSelected());
		clone.setExplanationDescription(this.getExplanationDescription());
		clone.setPhrasesMap(this.getPhrasesMap());
		clone.setInformationType(this.getInformationType());	
	}
	
	/**
	 * Used within dalgo2
	 */
	public void atualizatamanhoinfoestados() {
		int i = states.size();
		infoestados = new int[i];

		/*
		 * nao precisa, pois o array eh criado sempre com o valor 0 for (int j =
		 * 0; j < i; j++) infoestados[j] = 0;
		 */
	}
	
	// by young2010
	/**
	 * Verifies if the node has a given state.
	 * @param state The state name to look for.
	 * @return true if the node has the given state, false otherwise.
	 */
	public boolean hasState(String state) {
		for (int i = 0; i < states.size(); i++) {
			if (states.get(i).equals(state))
				return true;
		}
		return false;
	}

	/**
	 * Inserts a state with the specified name at the end of the list.
	 * @param state
	 *            Name of the state to be added.
	 */
	public void appendState(String state) {
		updateTables();
		states.add(state);
	}

	/**
	 * Deletes the node's last inserted state (i.e the last element inside the list of states).
	 */
	public void removeLastState() {
		if (states.size() > 1) {
			updateTables();
			states.remove(states.size() - 1);
		}
	}

	
	/**
	 * Remove every node state.
	 */
	public void removeStates() {
		states.clear();
		this.atualizatamanhoinfoestados();
	}

	
	/**
	 * Used within dalgo2. It should not be used with nodes having potential table's informations.
	 */
	public void removeStateAt(int index) {
		states.remove(index);
		this.atualizatamanhoinfoestados();
	}

	/**
	 * Replaces a state at given position to the specified position.
	 * @param state
	 * 				Name of the new state.
	 * @param index
	 * 				Position of the state being substituted. Starts with 0.
	 */
	public void setStateAt(String state, int index) {
		states.set(index, state);
	}

	/*
	 * public boolean existState(String state) { int size = states.size(); for
	 * (int i=0; i<size; i++) { if (states.get(i).equals(state)) return true; }
	 * return false; }
	 */

	/**
	 * It returns the node's quantity of states.
	 * @return How many states the node has.
	 */
	public int getStatesSize() {
		return states.size();
	}

	/**
	 * Returns the state of the position given by <code>index</code>
	 * @param index
	 *            position of the state to be read.
	 * @return Name of the state at <code>index</code>
	 */
	public String getStateAt(int index) {
		return (String) (states.get(index));
	}

	/**
	 * Builds the list of adjacent nodes.
	 * (the parents and children of this node)
	 */
	public void makeAdjacents() {
		adjacents.addAll(parents);
		adjacents.addAll(children);
	}

	/**
	 * Clears the list of adjacent nodes.
	 */
	public void clearAdjacents() {
		adjacents.clear();
	}

	/**
	 * This should be used to notify the tables which this variable is part of that
	 * there were some modification at this variable's internal structure.
	 */
	private void updateTables() {
		IRandomVariable aux;
		if (this instanceof IRandomVariable) {
			aux = (IRandomVariable) this;
			aux.getProbabilityFunction().notifyModification();
		}

		for (int i = children.size() - 1; i >= 0; i--) {
			if (children.get(i) instanceof IRandomVariable) {
				aux = (IRandomVariable) children.get(i);
				aux.getProbabilityFunction().notifyModification();
			}
		}
	}
	
	 //by young
    public void setDisplayMode(String s) 
	{  
    	m_displayMode = s;
	}	
	
	public String getDisplayMode() 
	{
		return m_displayMode;
	}

	/**
	 * Sets the adjacents.
	 * 
	 * @param adjacents
	 *            The adjacents to set
	 */
	public void setAdjacents(ArrayList<Node> adjacents) {
		if (adjacents == null) {
			this.adjacents = null;
		} else {
			this.adjacents = new ArrayList<Node>(adjacents);
		}
	}

	/**
	 * Sets the states.
	 * 
	 * @param states
	 *            The states to set
	 */
	public void setStates(List<String> states) {
		this.states = states;
	}

	/**
	 * Prints a description of the node using "description (name)" format (without
	 * the quotes). It is used by the Interface's JTree when net is compiled.
	 * 
	 * @return formatted node description.
	 */
	public String toString() {
		return description + " (" + name + ")";
	}
	
	

	/**
	 * Two nodes are equal if they are the same object or if both are nodes with the same
	 * {@linkplain #getName() name} (the node type, states and network are not compared).
	 * <p>
	 * Because the name can change ({@link #setName(String)}), this equality is not stable
	 * over a node's life. Use identity ({@code ==}, {@link java.util.IdentityHashMap}) where
	 * "this very node object" is meant; see the class comment (issue #37).
	 * 
	 * @see java.lang.Object#equals(java.lang.Object)
	 */
	public boolean equals(Object obj) {
		// immediate cases
//		if (obj == this) {
//			return true;
//		}
//		if (obj == null) {
//			return false;
//		}
////		
////		if((obj != null)&&(obj instanceof Node)){
////		   Node node = (Node) obj;
////		   return (node.name.equals(this.name));
////		}
//		
//		// using if-then-else can be faster than using stack operation (lots of boolean operations) in most of machines using lookup program counter
//		if (!(obj instanceof Node)) {
//			return false;
//		}
//		// also make hash check, to reduce mean time for comparison
//		if (nameHash != ((Node) obj).nameHash) {
//			return false;
//		}
//		
//		// the last check is the name (identificator) comparison
//		return ((Node) obj).name.equals(this.name); //obj == null && this != null 
		
		// the above code can be faster than the below, if the VM uses techniques like program counter lookahead and when stack machine operations in boolean op is slower.
		// However, in most of windows+intel architectures and Java 6, the following has shown to be faster in general
		
		// the following check is supposedly equivalent to the above.
		// it will be faster in VM which uses fast operations in boolean operations
		if (obj == this) {
			return true;
		}
		boolean sameName = (obj instanceof Node)
				&& (nameHash == ((Node) obj).nameHash)		// this is just to get better result in the mean case (most of nodes are different each other when there are lots of nodes)
				&& (((Node) obj).name.equals(this.name));	// the last resort is to compare the id
		if (sameName) {
			EqualByName.found();	// does nothing unless somebody counts these places (#37)
		}
		return sameName;
		
	}

	public int compareTo(Node arg0) {
		return this.getName().compareTo(((Node)arg0).getName());	
	}
	
	public boolean isPointInDrawableArea(int x, int y) {
		double x1 = position.x;
		double y1 = position.y;
		double width = size.x / 2;
		double height = size.y / 2;

		if ((x >= x1 - width) && (x <= x1 + width) && (y >= y1 - height)
				&& (y <= y1 + height)) {
			return true;
		}

		return false;
	}

	public boolean isSelected() {
		return bSelected;
	}

	public void setSelected(boolean b) {
		bSelected = b;
	}

	public Point2D.Double getPosition() {
		return position;
	}

	public void setPosition(double x, double y) {
		position.setLocation(x, y);
	}

	//by young
	public Color getColor() {
		return backColor;
	}
 
	//by young
	public void setColor(Color c) {
		backColor = c;
	}

	/**
	 * The colour as {@link Color#getRGB()} (alpha in the top byte), or null if the node has none:
	 * for headless code that must not use AWT, such as the action layer (issue #964).
	 */
	public Integer getColorRGB() {
		// through getColor(), which wrappers override (ProbabilisticNodeWrapper, medg's SSIDNode)
		Color color = getColor();
		return color == null ? null : Integer.valueOf(color.getRGB());
	}

	/** Sets the colour from {@link Color#getRGB()}, or none if null; see {@link #getColorRGB()}. */
	public void setColorRGB(Integer rgb) {
		setColor(rgb == null ? null : new Color(rgb.intValue(), true));
	}

	/**
	 * The colour a node of this kind is drawn in until someone picks another (issue #964), as
	 * {@link Color#getRGB()}: white here; node types with a colour of their own override it.
	 */
	public int getDefaultColorRGB() {
		return Color.white.getRGB();
	}
	
	/**
	 * Get the node's width.
	 * 
	 * @return Node's width.
	 */
	//by young
	public int getWidth() {
		return (int) size.x;
	}

	/**
	 * Get the node's height.
	 * 
	 * @return The node's height.
	 */
	//by young
	public int getHeight() {
		return (int) size.y;
	}
	
	/**
	 * Get the node's width.
	 * 
	 * @return Node's width.
	 */
	//by young
	public static int getDefaultWidth() {
		return (int) DEFAULT_SIZE.x;
	}

	/**
	 * Get the node's height.
	 * 
	 * @return The node's height.
	 */
	//by young
	public static int getDefaultHeight() {
		return (int) DEFAULT_SIZE.y;
	}

	/**
	 * Returns the node's size (x,y) where x = width and y = height.
	 * 
	 * @return The node's size.
	 */
	//by young
	public Point2D.Double getSize() {

		return size;

	}

	/**
	 * Set the node's size.
	 * 
	 * @param width
	 *            The node's width.
	 * @param height
	 *            The node's height.
	 */
	//by young
	public void setSize(double width, double height) {
		size.x = width;
		size.y = height;
	}

	public void setSizeVariable(double width, double height) {
		sizeVariable.setLocation(width, height);
	}

	public void setSizeIsVariable(boolean is) {
		sizeIsVariable = is;
	}

	/**
	 * Set the mean of the values if this is a numeric attribute node.
	 * 
	 * @param mean
	 */
	public void setMean(double[] mean) {
		this.mean = mean;
	}

	/**
	 * Set the mean of the values if this is a numeric attribute node.
	 * 
	 * @param mean
	 */
	public void setStandardDeviation(double[] standardDeviation) {
		this.standardDeviation = standardDeviation;
	}

	/**
	 * Get the mean of the values if this is a numeric attribute node.
	 * 
	 * @param mean
	 */
	public double[] getMean() {
		return mean;
	}

	/**
	 * Get the mean of the values if this is a numeric attribute node.
	 * 
	 * @param mean
	 */
	public double[] getStandardDeviation() {
		return standardDeviation;
	}
	
	/*********** NAME CHANGE LISTENER ***************/
	
	public class NodeNameChangedEvent {
		
		private String oldName;
		private String newName;
		
		public NodeNameChangedEvent(String oldName, String newName) {
			this.oldName = oldName;
			this.newName = newName;
		}

		public String getOldName() {
			return oldName;
		}

		public String getNewName() {
			return newName;
		}
	}
	
	public interface NodeNameChangedListener {
		public void nodeNameChanged(NodeNameChangedEvent event);
	}
	
	protected List<NodeNameChangedListener> nodeNameChangedListenerList = new ArrayList<NodeNameChangedListener>();

	/** The hash of the name is stored for faster comparison in {@link #equals(Object)}. This is changed in {@link #setName(String)} */
	private int nameHash = 0;

	public void addNodeNameChangedListener(NodeNameChangedListener listener) {
		nodeNameChangedListenerList.add(listener);
	}
	
	public void removeNodeNameChangedListener(NodeNameChangedListener listener) {
		nodeNameChangedListenerList.remove(listener);
	}
	
	protected void nameChanged(NodeNameChangedEvent event) {
		for (NodeNameChangedListener listener : nodeNameChangedListenerList) {
			listener.nodeNameChanged(event);
		}
	}

	// TODO create listener to propagate events
	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#addChildNode(unbbayes.prs.INode)
	 */
	public void addChildNode(INode child) throws InvalidParentException {
		this.addChild((Node)child);
	}

	// TODO create listener to propagate events
	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#addParentNode(unbbayes.prs.INode)
	 */
	public void addParentNode(INode parent) throws InvalidParentException {
		this.addParent((Node)parent);
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#getAdjacentNodeList()
	 */
	public List<INode> getAdjacentNodes() {
		ArrayList<Node> ret = this.getAdjacents();
		if (ret == null || ret.isEmpty()) {
			this.makeAdjacents();
			ret = this.getAdjacents();
		}
		return (List)ret;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#getChildrenNodeList()
	 */
	public List<INode> getChildNodes() {
		return (List)this.getChildren();
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#getParentNodeList()
	 */
	public List<INode> getParentNodes() {
		return (List)this.getParents();
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#removeChildNode(unbbayes.prs.INode)
	 */
	public void removeChildNode(INode child) {
		this.removeChild((Node)child);
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#removeParentNode(unbbayes.prs.INode)
	 */
	public void removeParentNode(INode parent) {
		this.removeParent((Node)parent);
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#setChildrenNodeList(java.util.List)
	 */
	public void setChildNodes(List<INode> children) {
		this.setChildren (new SetList(children));
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.INode#setParentNodeList(java.util.List)
	 */
	public void setParentNodes(List<INode> parents) {
		this.setParents(new SetList(parents));
	}
	
	/**
	 * This is just an ArrayList which does not allow duplicate elements
	 * @author Shou Matsumoto
	 *
	 */
	public class SetList<E> extends ArrayList<E> {

		 /**
	     * Constructs an empty list with an initial capacity of ten.
	     */
		public SetList() {
			super();
		}

		 /**
	     * Constructs a list containing the elements of the specified
	     * collection, in the order they are returned by the collection's
	     * iterator.  The <tt>ArrayList</tt> instance has an initial capacity of
	     * 110% the size of the specified collection.
	     *
	     * @param c the collection whose elements are to be placed into this list.
	     * @throws NullPointerException if the specified collection is null.
	     */
		public SetList(Collection c) {
			super(c);
		}

		 /**
	     * Constructs an empty list with the specified initial capacity.
	     *
	     * @param   initialCapacity   the initial capacity of the list.
	     * @exception IllegalArgumentException if the specified initial capacity
	     *            is negative
	     */
		public SetList(int initialCapacity) {
			super(initialCapacity);
		}

		/* (non-Javadoc)
		 * @see java.util.ArrayList#add(java.lang.Object)
		 */
		@Override
		public boolean add(E o) {
			if (this.contains(o)) {
				return false;
			}
			return super.add(o);
		}

		/* (non-Javadoc)
		 * @see java.util.ArrayList#add(int, java.lang.Object)
		 */
		@Override
		public void add(int index, E element) {
			if (this.contains(element)) {
				return;
			}
			super.add(index, element);
		}

		/* (non-Javadoc)
		 * @see java.util.ArrayList#addAll(java.util.Collection)
		 */
		@Override
		public boolean addAll(Collection<? extends E> c) {
			// TODO optimize
			boolean ret = false;
			for (E e : c) {
				ret = this.add(e) || ret;
			}
			return ret;
		}

		/* (non-Javadoc)
		 * @see java.util.ArrayList#addAll(int, java.util.Collection)
		 */
		@Override
		public boolean addAll(int index, Collection<? extends E> c) {
			// TODO optimize
			int addedCount = 0;
			for (E e : c) {
				if (!this.contains(e)) {
					super.add(index + addedCount, e);
					addedCount++;
				}
			}
			return true;
		}
		
	}

	/**
	 * This is a hash of {@link Node#name}, which is changed in {@link Node#setName(String)}.
	 * <p>
	 * So the hash code changes when the node is renamed: a node renamed while it is in a
	 * hash-based collection can no longer be found there. See the class comment (issue #37).
	 * 
	 * @see java.lang.Object#hashCode()
	 */
	public int hashCode() {
		return nameHash;
	}

	/**
	 * @param state
	 * @return the index of the state in this node.
	 * @see #getStateAt(int)
	 * @see #getStatesSize()
	 */
	public int getStateIndex(String nodeState) {
		try {
			int size = getStatesSize();
			for (int i = 0; i < size; i++) {
				String state = getStateAt(i);
				if (state.contentEquals(nodeState)) {
					return i;
				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), getName() + ", " + nodeState, e);
		}
		return -1;
	}

	/**
	 * @return a list containing the states of this node. The returned list is a
	 *         copy of the states in this node, so changes to this list won't
	 *         affect original data.
	 * @see #getStateAt(int)
	 */
	public List<String> getStatesCopy() {

		// do not try to access the list of states directly
		// use methods, so that this method works for subclasses too
		int size = getStatesSize();
		List<String> ret = new ArrayList<String>(size);
		for (int i = 0; i < size; i++) {
			// use getStateAt instead of direct access to a deprecated list
			ret.add(getStateAt(i));
		}

		return ret;
	}
	

	/**
	 * @return a label that can alternatively identify this node, besides of
	 *         {@link #getName()} and {@link unbbayes.prs.Node#getLabel()}.
	 */
	public String getAlternativeLabel() {
		return getExplanationDescription();
	}

	/**
	 * @param label
	 *            a label that can alternatively identify this node, besides of
	 *            {@link #getName()} and {@link unbbayes.prs.Node#getLabel()}.
	 */
	public void setAlternativeLabel(String label) {
		this.setExplanationDescription(label);
	}
	
//	/**
//	 * This method will convert a given name to some valid name,
//	 * by removing invalid characters.
//	 * Classes extending this method may personalize this behavior.
//	 * @param nameToClean
//	 * @return the name with no invalid characters
//	 */
//	public String getCleanName(String nameToClean) {
//		
//		// return "null" if its null or empty
//		if (nameToClean == null) {
//			return "null";
//		}
//		nameToClean = nameToClean.trim();
//		if (nameToClean.isEmpty()) {
//			return "null";
//		}
//		
//		// replace white space and punctuation with underscores
//		nameToClean = nameToClean.replaceAll("[\\p{Punct}\\p{Space}]", "_");
//		
//		// remove redundant underscores
//		nameToClean = nameToClean.replaceAll("_+", "_");
//		
//		// remove underscores in 1st or last character
//		int beginIndex = 0;
//		if (nameToClean.charAt(0) == '_') {
//			beginIndex++;
//		}
//		int endIndex = nameToClean.length();
//		if (nameToClean.charAt(endIndex-1) == '_') {
//			endIndex--;
//		}
//		nameToClean = nameToClean.substring(beginIndex, endIndex);
//		
//		return nameToClean;
//	}

}
