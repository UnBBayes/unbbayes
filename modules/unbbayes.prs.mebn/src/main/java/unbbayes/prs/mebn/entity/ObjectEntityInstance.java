package unbbayes.prs.mebn.entity;

import unbbayes.prs.mebn.ssbn.ILiteralEntityInstance;


/**
 * Instance of one Object Entity. 
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 */
public class ObjectEntityInstance extends Entity implements ILiteralEntityInstance{

	private ObjectEntity instanceOf; 
	
	/**
	 * Note: this constructor doesn't add the new instance into the ObjectEntity's list
	 * of instances.
	 * @see ObjectEntity#addInstance(String)
	 * @param name
	 * @param instanceOf
	 */
	public ObjectEntityInstance(String name, ObjectEntity instanceOf){
		super(name, instanceOf.getType()); 
		this.instanceOf = instanceOf; 
	}
	
	public String toString(){
	    return name + " (" + instanceOf.getName() + ")";
	}

	public ObjectEntity getInstanceOf() {
		return instanceOf;
	}
	
	public void setName(String name){
		this.name = name; 
	}
	
	public boolean equals(Object obj) {
		if (obj == this) {
			return true;
		}
		
		if((obj != null)&&(obj instanceof ObjectEntityInstance)){
			ObjectEntityInstance node = (ObjectEntityInstance) obj;
		   return (node.name.equals(this.name));
		}
		
		return false; //obj == null && this != null 
		
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.ILiteralEntityInstance#getInstanceName()
	 */
	public String getInstanceName() {
		return this.getName();
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.ILiteralEntityInstance#setInstanceName(java.lang.String)
	 */
	public void setInstanceName(String instanceName) {
		this.setName(instanceName);
	}
	

//	@Override
//	public int compareTo(Entity ent) {
//		if (ent instanceof ObjectEntityInstance) {
//			ObjectEntityInstance inst = (ObjectEntityInstance) ent;
//			int objEntityCompare = this.getInstanceOf().compareTo(inst.getInstanceOf());
//			if (objEntityCompare != 0) {
//				// if they are different object entities, then return the comparison of the object entities
//				return objEntityCompare;
//			}
//			// else they are same object entity. Use superclass' compareTo
//		}
//		
//		
//		return super.compareTo(ent);
//	}

}
