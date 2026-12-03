package unbbayes.prs.mebn.compiler.exception;

import java.util.ResourceBundle;

import unbbayes.prs.mebn.exception.MEBNException;

public class InconsistentTableSemanticsException extends MEBNException {
	
	private static final long serialVersionUID = 346643383279L;
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.prs.mebn.compiler.resources.Resources.class.getName());

	
	public InconsistentTableSemanticsException () {
		super (resource.getString("UnexpectedTokenFound"));
	}
	
	public InconsistentTableSemanticsException(String msg) {
		super(msg + " : " + resource.getString("UnexpectedTokenFound"));
	}
	
	public InconsistentTableSemanticsException(String msg, Throwable cause) {
		super(msg, cause);
	}
	
	public InconsistentTableSemanticsException(Throwable cause) {
		super(resource.getString("UnexpectedTokenFound"), cause);
	}
}
