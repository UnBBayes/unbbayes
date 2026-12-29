package unbbayes.metaphor.extension;

import java.io.File;

import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;

/**
 * The I/O that a metaphor module shows to the main window: it saves <code>.net</code> and XMLBIF networks, but says that
 * it opens no file (#3116).
 * <p>
 * File &gt; Open asks every module whether it opens the chosen file, and asks the user when more than one does. A
 * metaphor is started from the Tools menu and opens networks with its own button, so it must not compete with the network
 * editor. It still has a window, though, and File &gt; Save asks the same I/O which formats that window can write. That is
 * why the I/O is not simply empty, as it is for the sampling plug-ins, which have no window (#2620).
 */
public class SaveOnlyNetworkIO extends FileExtensionIODelegator {

	/** Creates the I/O for the two formats that a metaphor reads and writes. */
	@SuppressWarnings("deprecation") // the core's factory method can't create a subclass
	public SaveOnlyNetworkIO() {
		this.getDelegators().add(new NetIO());
		this.getDelegators().add(new XMLBIFIO());
	}

	/** @return false when asked about opening the file; otherwise, whether the file can be saved */
	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		return !isLoadOnly && super.supports(file, isLoadOnly);
	}

	/** @return no extension when asked about opening files; otherwise, the extensions that can be saved */
	@Override
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return isLoadOnly ? new String[0] : super.getSupportedFileExtensions(isLoadOnly);
	}
}
