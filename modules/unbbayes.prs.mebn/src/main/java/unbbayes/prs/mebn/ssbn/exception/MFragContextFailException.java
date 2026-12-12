package unbbayes.prs.mebn.ssbn.exception;

import java.util.ResourceBundle;

import unbbayes.prs.mebn.ContextNode;

public class MFragContextFailException extends Exception{

	private static ResourceBundle resource = 
		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());
	
	private ContextNode contextNode;
	
	public MFragContextFailException(ContextNode node, String msg){
		this(msg);
		contextNode = node;
	}
	
	public MFragContextFailException(String msg){
		super(msg); 
	}
	
    public MFragContextFailException(){
		super(); 
	}

	/**
	 * @return the contextNode
	 */
	public ContextNode getContextNode() {
		return contextNode;
	}

	/**
	 * @param contextNode the contextNode to set
	 */
	public void setContextNode(ContextNode contextNode) {
		this.contextNode = contextNode;
	}
}
