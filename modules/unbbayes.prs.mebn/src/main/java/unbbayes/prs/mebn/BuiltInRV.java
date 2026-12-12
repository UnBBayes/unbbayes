package unbbayes.prs.mebn;

import java.util.ArrayList;
import java.util.List;

/**
 * This represents the general built-in random variable.
 * TODO create a common interface with {@link ResidentNode} or {@link ResidentNodePointer}
 * in order to be used as context node instance (see isContextNodeInstanceOf property)
 */
public class BuiltInRV {
 
	private String name; 
	private String mnemonic; 
	
	// TODO Verify if it is ever used. It seams that UnBBayes is not ready for this.
	private List<InputNode> inputInstanceFromList;
	
	private List<ContextNode> contextInstanceFromList; 
	
	protected int numOperandos; 
	
	public BuiltInRV(String name, String mnemonic){
		this.name = name; 
		this.mnemonic = mnemonic; 
		inputInstanceFromList = new ArrayList<InputNode>();
		contextInstanceFromList = new ArrayList<ContextNode>();		
	}
	
	public String getName(){
		return name; 
	}
	
	public void addInputInstance(InputNode input){
		inputInstanceFromList.add(input); 
	}
	
	public void addContextInstance(ContextNode context){
		contextInstanceFromList.add(context); 
	}
	
	public List<InputNode> getInputInstanceFromList(){
		return inputInstanceFromList; 
	}
	
	public List<ContextNode> getContextFromList(){
		return contextInstanceFromList; 
	}
	
	public int getNumOperandos(){
	   return numOperandos; 	
	}
	
	public void setNumOperandos(int num){
		numOperandos = num;
	}

	public String getMnemonic() {
		return mnemonic;
	}

	public void setMnemonic(String mnemonic) {
		this.mnemonic = mnemonic;
	}
	
	public String toString(){
		return name; 
	}
	
}
 
