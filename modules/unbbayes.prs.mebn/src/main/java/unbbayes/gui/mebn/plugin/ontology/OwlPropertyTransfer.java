package unbbayes.gui.mebn.plugin.ontology;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The properties that the user drags from the list to the canvas. */
final class OwlPropertyTransfer implements Transferable {

	/** Its own class, so that it can't be taken for the data of another plug-in; only inside this program. */
	static final DataFlavor FLAVOR = new DataFlavor(
			DataFlavor.javaJVMLocalObjectMimeType + ";class=\"" + OwlPropertyTransfer.class.getName() + "\"", "OWL properties") {
		@Override
		public boolean equals(DataFlavor other) {
			return this == other; // as text, two plug-ins with their own copies of this class would be the same
		}
	};

	private final List<OwlProperty> properties;

	OwlPropertyTransfer(List<OwlProperty> properties) {
		this.properties = Collections.unmodifiableList(new ArrayList<OwlProperty>(properties));
	}

	@Override
	public DataFlavor[] getTransferDataFlavors() {
		return new DataFlavor[] {FLAVOR};
	}

	@Override
	public boolean isDataFlavorSupported(DataFlavor flavor) {
		return FLAVOR.equals(flavor);
	}

	/** @return a list of {@link OwlProperty} */
	@Override
	public List<OwlProperty> getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
		if (!isDataFlavorSupported(flavor)) {
			throw new UnsupportedFlavorException(flavor);
		}
		return properties;
	}
}
