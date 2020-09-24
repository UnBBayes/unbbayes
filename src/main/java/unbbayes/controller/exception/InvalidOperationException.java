package unbbayes.controller.exception;

public class InvalidOperationException extends Exception{

	private static final long serialVersionUID = 3981047118476633339L;

	public InvalidOperationException(){
		super();
	}
	
    public InvalidOperationException(String msg){
		super(msg);
	}
}
