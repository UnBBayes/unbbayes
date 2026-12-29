package unbbayes.prs.mebn.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import unbbayes.prs.mebn.IMultiEntityNode;
import unbbayes.prs.mebn.MultiEntityNode;
import unbbayes.util.Debug;

/**
 * This class represents the MEBN theory entity. MEBN logic treats the world as
 * being comprised of entities that have attributes and are related to other
 * entities. The logic assumes uniqueness or each concept (i.e. unique name
 * assumption), so each entity in a MEBN model has a unique identifier and no
 * unique identifier can be assigned to more than one entity.
 * 
 * @author Rommel Carvalho
 * 
 */
public abstract class Entity implements Comparable<Entity>{
	
	protected String name;

	protected Type type;

	private List<MultiEntityNode> listIsPossibleValueOf = new ArrayList<MultiEntityNode>();
	
	/** Default name pattern for {@link INameChecker#isValidName(String)} */
	public static final Pattern DEFAULT_INSTANCE_NAME_PATTERN = Pattern.compile("[a-zA-Z_0-9]*");
	
	private List<INameChecker> instanceNameCheckChainOfResponsibility = new ArrayList<Entity.INameChecker>();
	
	private String description = "";
	
	private String label = "";
	
	/**
	 * Create a new Entity. 
	 * @param _container
	 * @param _name
	 * @param _type
	 */
	protected Entity(String _name, Type _type){
		name = _name; 
		type = _type; 
		this.getInstanceNameCheckChainOfResponsibility().add(new INameChecker() {
			public boolean isValidName(String name) {
				if (name == null || name.trim().length() <= 0) {
					// do now allow null or empty names
					return false;
				}
				return DEFAULT_INSTANCE_NAME_PATTERN.matcher(name).matches();
			}
		});
	}
	

	/**
	 * Returns the entity's type.
	 * 
	 * @return The entity's type.
	 */
	public Type getType() {
		return type;
	}

	/**
	 * Adds the given node to the list where this entity is a possible value of.
	 * 
	 * @param node
	 *            The node to be added.
	 */
	public void addNodeToListIsPossibleValueOf(MultiEntityNode node) {
		listIsPossibleValueOf.add(node);
	}

	/**
	 * Removes the given node from the list where this entity is a possible
	 * value of.
	 * 
	 * @param node
	 *            The node to be removed.
	 */
	public void removeNodeFromListIsPossibleValueOf(IMultiEntityNode node) {
		listIsPossibleValueOf.remove(node);
	}
	
	public boolean isPossibleValueOf(IMultiEntityNode node) {
		return listIsPossibleValueOf.contains(node);
	}
	
	public boolean isPossibleValueOf(String nodeName) {
		for (MultiEntityNode node : listIsPossibleValueOf) {
			if (node.getName().equals(nodeName)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Get the entity's name.
	 * @return The entity's name.
	 */
	public String getName() {
		return name;
	}
	
	public String toString(){
		return name; 
	}
	
	/**
	 * @param instanceName : name to check validity
	 * @return true if the given instanceName matches {@link #getInstanceNamePattern()}.
	 * False otherwise.
	 * @see #getInstanceNameCheckChainOfResponsibility()
	 */
	public boolean isValidInstanceName (String instanceName) {
		try {
			// do boolean AND operation (i.e. return false on first occurrence of "false")
			for (INameChecker check : this.getInstanceNameCheckChainOfResponsibility()) {
				if (!check.isValidName(instanceName)) {
					return false;
				}
			}
			// all check returned true
			// Note: if the chain of responsibility is empty, no check is done, and it will return true.
			return true;
		} catch (Exception e) {
			// exception is considered as a "false"
			Debug.println(getClass(), e.getMessage(), e);
		}
		return false;
	}


	

	/**
	 * Objects implementing this interface will adhere to
	 * chain of responsibility design pattern in order for {@link #isValidName()}
	 * to check whether an instance name is valid or not.
	 */
	public interface INameChecker {
		/**
		 * @return true if the name is valid
		 */
		public boolean isValidName(String name);
	}


	/**
	 * The content of this list will be executed in {@link #isValidInstanceName(String)}
	 * in order to check whether a name is valid as an instance of this entity.
	 * If this list contains more than 1 object, they will be aggregated with boolean AND
	 * operation.
	 * @return the instanceNameCheckChainOfResponsibility
	 */
	public List<INameChecker> getInstanceNameCheckChainOfResponsibility() {
		return instanceNameCheckChainOfResponsibility;
	}


	/**
	 * The content of this list will be executed in {@link #isValidInstanceName(String)}
	 * in order to check whether a name is valid as an instance of this entity.
	 * If this list contains more than 1 object, they will be aggregated with boolean AND
	 * operation.
	 * @param instanceNameCheckChainOfResponsibility the instanceNameCheckChainOfResponsibility to set
	 */
	public void setInstanceNameCheckChainOfResponsibility(
			List<INameChecker> instanceNameCheckerChainOfResponsibility) {
		this.instanceNameCheckChainOfResponsibility = instanceNameCheckerChainOfResponsibility;
	}
	
	/**
	 * A quick look at how a name starts, so that {@link #compareTo(Entity)} doesn't pay for an exception each time it
	 * compares names that are not numbers, which is most of them (#2617).
	 * @return false only if {@link Float#parseFloat(String)} refuses the name
	 */
	static boolean mayBeNumber(String name) {
		int start = 0;
		while (start < name.length() && name.charAt(start) <= ' ') {
			start++;	// parseFloat trims the name
		}
		if (start == name.length()) {
			return false;
		}
		char first = name.charAt(start);
		return (first >= '0' && first <= '9') || first == '.' || first == '-' || first == '+'
				|| name.startsWith("NaN", start) || name.startsWith("Infinity", start);
	}

	/**
	 * If label/name is numeric, order by numeric order.
	 * Otherwise, order by alphabetic order
	 */
	@Override
	public int compareTo(Entity ent) {
		if (ent == null
				|| ent.getName() == null) {
			// leave null to end
			return -1;
		}
		if (this.getName() == null) {
			// leave null to end
			return 1;
		}
		
		// check if it's a number
		if (mayBeNumber(this.getName()) && mayBeNumber(ent.getName())) {
			try {
				float subtraction = Float.parseFloat(this.getName()) - Float.parseFloat(ent.getName());
				if (subtraction < 0) {
					return -1;
				} else if (subtraction > 0) {
					return 1;
				} else {
					// a float can't tell long numbers apart, such as 16777216 and 16777217 (#3229)
					BigDecimal first = exactValue(this.getName());
					BigDecimal second = exactValue(ent.getName());
					return first == null || second == null ? 0 : first.compareTo(second);
				}
			} catch (Exception e) {
				// at least one of the entities is not a number
			}
		}
		
		// alphabetic order of name
		return this.getName().compareTo(ent.getName());
	}
	
	/**
	 * The exact value of a name that {@link Float#parseFloat(String)} accepts, so that 1 and 1.0 are still the same number.
	 *
	 * @return null for a name without an exact value here, such as NaN, Infinity or a hexadecimal number
	 */
	private static BigDecimal exactValue(String name) {
		String number = name.trim();
		if (number.endsWith("f") || number.endsWith("F") || number.endsWith("d") || number.endsWith("D")) {
			number = number.substring(0, number.length() - 1);
		}
		try {
			return new BigDecimal(number);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	@Override
	public boolean equals(Object obj) {
		if (obj instanceof Entity) {
			return this.compareTo((Entity) obj) == 0;
		}
		return super.equals(obj);
	}


	/**
	 * @return a textual description for the purpose of explanation.
	 */
	public String getDescription() {
		return description;
	}


	/**
	 * @param description : 
	 * a textual description for the purpose of explanation.
	 */
	public void setDescription(String description) {
		this.description = description;
	}


	/**
	 * @return an alternative label for the purpose of explanation.
	 */
	public String getLabel() {
		return label;
	}


	/**
	 * @param label :
	 * an alternative label for the purpose of explanation.
	 */
	public void setLabel(String label) {
		this.label = label;
	}
}
