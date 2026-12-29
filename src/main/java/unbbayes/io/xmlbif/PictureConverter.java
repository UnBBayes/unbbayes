package unbbayes.io.xmlbif;

import java.util.Base64;

import org.apache.ws.jaxme.impl.DatatypeConverterImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * JaxMe's converter of XML values, with another decoder for the pictures of an XMLBIF file ({@code mmedia}, or
 * {@code MMIDIA} in version 0.4). JaxMe 0.5.1 decodes them with {@code sun.misc.BASE64Decoder}, which Java 9 removed, so
 * a file with a picture did not open (issue #3119).
 * <p>
 * UnBBayes does not use the pictures, so a damaged one is logged and read as no picture: the rest of the file still opens.
 */
public class PictureConverter extends DatatypeConverterImpl {

	private static final Logger LOGGER = LoggerFactory.getLogger(PictureConverter.class);

	/**
	 * @param text a picture in base64, which may contain line breaks
	 * @return its bytes, or null if the text is not valid base64
	 */
	@Override
	public byte[] parseBase64Binary(String text) {
		try {
			return Base64.getMimeDecoder().decode(text);
		} catch (IllegalArgumentException e) {
			// not the text itself, which can be very long
			LOGGER.warn("A picture in the XMLBIF file is damaged and was left out: {}", e.getMessage());
			return null;
		}
	}
}
