package unbbayes.prs.mebn.ssbn;

import unbbayes.prs.mebn.OrdinaryVariable;

/**
 * Represents a ordinary variable instanciate for a entity 
 * 
 * @author Shou Matsumoto
 */
public class OVInstance {
	
	private OrdinaryVariable ov = null;
	private ILiteralEntityInstance entity = null;
	
	private OVInstance() {
		super();
	}
	
	public static OVInstance getInstance(OrdinaryVariable ov , ILiteralEntityInstance ei) {
		OVInstance ovi = new OVInstance();
		ovi.setOv(ov);
		ovi.setEntity(ei);
		return ovi;
	}
	
	/**
	 * @return the entity
	 */
	public ILiteralEntityInstance getEntity() {
		return entity;
	}
	/**
	 * @param entity the entity to set
	 */
	private void setEntity(ILiteralEntityInstance entity) {
		this.entity = entity;
	}
	/**
	 * @return the ov
	 */
	public OrdinaryVariable getOv() {
		return ov;
	}
	/**
	 * @param ov the ov to set
	 */
	private void setOv(OrdinaryVariable ov) {
		this.ov = ov;
	}
	
	/**
	 * Sample: 
	 * DistFromOwn((st,ST4)(tPrev,T0)) [F]  [id=10]P=true
	 * Name + OVInstance List + Finding + Id + Permanent
	 */
	public String toString(){
		String ret = "("; 
		
		if(this.getOv() != null){
			ret+= this.getOv().getName(); 
		}
		
		if(this.getEntity() != null){
			ret+="," + this.getEntity().getInstanceName(); 
		}
		
		ret+=")"; 
	
		return ret; 
	}

	/**
	 * Two OVInstances are equals if
	 * - its ov are of the same MFrag 
	 * - its ov have the same name
	 * - its entity instance have the same name
	 */
	@Override
	public boolean equals(Object arg0) {
		if (arg0 instanceof OVInstance) {
			OVInstance ovi = (OVInstance)arg0;
			if(ovi.getOv().getMFrag().equals(this.getOv().getMFrag())){
				if (ovi.getOv().getName().equals(this.getOv().getName()) ) {
					if (ovi.getEntity().getInstanceName().equals(this.getEntity().getInstanceName())) {
						return true;
					}
				}			
			}
		} 
		return false;
	}
	
	
	
}
