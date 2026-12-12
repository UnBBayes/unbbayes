package unbbayes.prs.mebn.ssbn;

import java.util.Objects;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.util.Debug;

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
	 * Two {@link OVInstance} are equivalent when:
	 * <ul>
	 * <li>The {@link #getOv()} belong to same {@link MFrag}</li>
	 * <li>The {@link #getOv()} have the same name</li>
	 * <li>The {@link #getEntity()} have the same
	 * {@link ILiteralEntityInstance#getInstanceName()}</li>
	 * </ul>
	 * 
	 * @see #hashCode()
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

	/**
	 * This is a combined hash code that reflects the equivalency criteria of
	 * {@link #equals(Object)} (i.e., this hash code combines the hash code of
	 * {@link MFrag} of {@link #getOv()}, the name of {@link #getOv()}, and
	 * {@link ILiteralEntityInstance#getInstanceName()} of {@link #getEntity()}).
	 * 
	 * @see #equals(Object)
	 */
	@Override
	public int hashCode() {
		// the combined hash code
		try {
			return Objects.hash(getOv().getMFrag(), getOv().getName(), getEntity().getInstanceName());
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to generate hash code of " + this, e);
		}
		return super.hashCode();
	}

}
