package unbbayes.prs.mebn.compiler.exception;

import java.util.ResourceBundle;


public class SomeStateUndeclaredException extends
		InconsistentTableSemanticsException {

	private static final long serialVersionUID = -3141592653589793238L;
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.prs.mebn.compiler.resources.Resources.class.getName());

	public SomeStateUndeclaredException() {
		super(resource.getString("SomeStateUndeclared"));
	}
	
	public SomeStateUndeclaredException(String msg) {
		super(msg + " : " + resource.getString("SomeStateUndeclared"));
		// TODO Auto-generated constructor stub
	}

	public SomeStateUndeclaredException(String msg, Throwable cause) {
		super(msg + " : " + resource.getString("SomeStateUndeclared"), cause);
		// TODO Auto-generated constructor stub
	}
	
	public SomeStateUndeclaredException(Throwable cause) {
		super(resource.getString("SomeStateUndeclared"));
	}

}
