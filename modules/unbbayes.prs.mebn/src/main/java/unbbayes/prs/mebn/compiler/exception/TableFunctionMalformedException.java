package unbbayes.prs.mebn.compiler.exception;

import java.util.ResourceBundle;

import unbbayes.prs.mebn.exception.MEBNException;

public class TableFunctionMalformedException extends MEBNException {
	
	/**
	 * 
	 */
	private static final long serialVersionUID = 4621101714330356143L;

	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.prs.mebn.compiler.resources.Resources.class.getName());

	
	public TableFunctionMalformedException() {
		super(resource.getString("UnexpectedTokenFound"));
	}
	
	public TableFunctionMalformedException(String msg) {
		super(msg + " : " + resource.getString("UnexpectedTokenFound"));
	}
	
	public TableFunctionMalformedException(Throwable t) {
		super(resource.getString("UnexpectedTokenFound"),t);
	}
	
	public TableFunctionMalformedException(String msg, Throwable t) {
		super(msg + " : " + resource.getString("UnexpectedTokenFound"),t);
	}

}
