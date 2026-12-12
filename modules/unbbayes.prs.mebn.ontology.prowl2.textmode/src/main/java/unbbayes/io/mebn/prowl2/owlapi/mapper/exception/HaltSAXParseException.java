package unbbayes.io.mebn.prowl2.owlapi.mapper.exception;


/**
 * This is an exception that will be thrown by {@link unbbayes.io.mebn.prowl2.owlapi.mapper.AutoVersionIRIMapper}
 * to force SAX parsing to be halted, therefore substituting the {@link org.xml.sax.SAXException}
 * which is thrown by the superclass of {@link unbbayes.io.mebn.prowl2.owlapi.mapper.AutoVersionIRIMapper}
 * when XML parsing is being cancelled.
 * By throwing this exception (different from {@link org.xml.sax.SAXException}),
 * the exception can be caught by {@link unbbayes.io.mebn.prowl2.owlapi.mapper.AutoVersionIRIMapper}
 * instead of by private methods in its superclass.
 * @author Shou Matsumoto
 */
public class HaltSAXParseException extends RuntimeException {

	private static final long serialVersionUID = 7591533194302306977L;

	public HaltSAXParseException() {}
	
	public HaltSAXParseException(String message) { super(message); }

	public HaltSAXParseException(Throwable cause) { super(cause); }

	public HaltSAXParseException(String message, Throwable cause) { super(message, cause); }
}
