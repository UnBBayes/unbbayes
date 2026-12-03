package unbbayes.prs.mebn.ssbn;

import unbbayes.prs.mebn.entity.Type;

/**
 * @author Shou Matsumoto
 *
 */
public class LiteralEntityInstance implements ILiteralEntityInstance {
	private String instanceName = null;
	private Type type = null;
	
	private LiteralEntityInstance () {
		super();
	}
	
	public static LiteralEntityInstance getInstance ( String instanceName , Type type) {
		LiteralEntityInstance ei = new LiteralEntityInstance();
		ei.setInstanceName(instanceName);
		ei.setType(type);
		return ei;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.ILiteralEntityInstance#getInstanceName()
	 */
	public String getInstanceName() {
		return instanceName;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.ILiteralEntityInstance#setInstanceName(java.lang.String)
	 */
	public void setInstanceName(String instanceName) {
		this.instanceName = instanceName;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.ILiteralEntityInstance#getType()
	 */
	public Type getType() {
		return type;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.ILiteralEntityInstance#setType(unbbayes.prs.mebn.entity.Type)
	 */
	public void setType(Type type) {
		this.type = type;
	}
	
	public boolean equals(Object obj) {
		
		if (obj == this) {
			return true;
		}
		
		if((obj != null)&&(obj instanceof ILiteralEntityInstance)){
			ILiteralEntityInstance entityInstance = (ILiteralEntityInstance) obj;
		   return ((entityInstance.getInstanceName().equalsIgnoreCase(this.getInstanceName())) && //The knowledge information is upper case
		            (entityInstance.getType().equals(this.getType())));
		}else{
			return false; //obj == null && this != null 
		}
		
	}
	
	public String toString(){
		return "LitEntInst:" + instanceName + "[" + type + "]";
	}
	
	
}
