package unbbayes.io.mebn.exceptions;

import unbbayes.io.exception.UBIOException;

public class IOMebnException extends UBIOException{
	
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	

	String object; /* what thing is the causing of the exception */
	
	public IOMebnException (String e){
		super(e); 
	}
	
	public IOMebnException (String e, String extra){
		super(e + ": " + extra); 
		this.object = extra; 
	}

	public IOMebnException (String message, Exception e){
		super(message, e); 
		this.object = message; 
	}

	public IOMebnException (Exception e) {
		super(e);
	}
	
	/**
	 * Verify if the exception have an extra description
	 * @return true if exist description extra or false otherwise. 
	 */
	public boolean hasDescriptionExtra(){
		if (object == null){
			return false; 
		}
		else{
			return true; 
		}
	}
	
	public String getDescriptionExtra(){
		return object;
	}
	
	public String setDescriptionExtra(String extra){
		return this.object = extra; 
	}
	
	

}
