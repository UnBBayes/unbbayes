package unbbayes.gui.table.extension;

import java.awt.BorderLayout;
import java.awt.Dimension;

import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.TitledBorder;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;

import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.IGUIPotentialTableFactory;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;

/**
 * Builder of a panel for probabilistic nodes so that we can edit the table of
 * absolute frequency (counts) instead of relative frequency (probabilities) to
 * model second-order uncertainty.
 * 
 * @author cardialfly
 *
 */
public class CountTablePanelBuilder implements IProbabilityFunctionPanelBuilder {

	/** This will be used to normalize a count table to values between 0 and 1 */
	private static final ITableFunction TABLE_NORMALIZER = new NormalizeTableFunction();

	private IGUIPotentialTableFactory guiTableFactory = new PagedGUIPotentialTableFactoryImpl();

	private Node node = null;

	private Graph network;

	/**
	 * Default constructor must be kept public so that the plug-in library can
	 * instantiate it.
	 */
	public CountTablePanelBuilder() {
		// there's no need to initialize anything here
	}

	@Override
	public void setProbabilityFunctionOwner(Node node) {
		this.node = node;
	}

	@Override
	public Node getProbabilityFunctionOwner() {
		return node;
	}

	@Override
	public JPanel buildProbabilityFunctionEditionPanel() {
		IGUIPotentialTableFactory factory = getGuiTableFactory();

		factory.setPotentialTable(getCountTable());

		IGUIPotentialTable table = factory.makeTable();

		JTable jTable = table.getTable();

		// Do not allow column 0 (state names) to be edited
		jTable.getColumnModel().getColumn(0).setCellEditor(null);

		// update the original CPT if the count table was changed
		jTable.getModel().addTableModelListener(new TableModelListener() {
			@Override
			public void tableChanged(TableModelEvent e) {

				// extract the count table
				PotentialTable countTable = getCountTable();
				if (countTable == null) {
					// no change can be extracted from a null table
					Debug.println(getClass(), "No count table was found");
					return;
				}

				// normalize the count table
				// use a clone so that original is not changed
				countTable = (PotentialTable) countTable.clone();
				TABLE_NORMALIZER.applyFunction(countTable);

				// extract the CPT
				PotentialTable probTable = getProbTable();
				if (probTable == null) {
					Debug.println(getClass(), "No CPT was found");
					return;
				}

				// fill the CPT with the normalized count table
				for (int cellIndex = 0; cellIndex < countTable.tableSize(); cellIndex++) {
					// set the current cell
					probTable.setValue(
							// translate the index of the cells,
							// because the 2 tables may have cells in different order
							probTable.translateTableIndex(countTable, cellIndex), countTable.getValue(cellIndex));
				}
			}
		});

		// wrap to a JPanel and return it
		JPanel ret = new JPanel(new BorderLayout(0, 0));
		ret.add(table.getTopComponent(), BorderLayout.CENTER);
		ret.setSize(table.getTable().getWidth(), table.getTable().getHeight());
		ret.setPreferredSize(new Dimension(table.getTable().getWidth(), table.getTable().getHeight()));
		ret.setBorder(new TitledBorder("Absolute frequency"));
		ret.setToolTipText("Edit the absolute frequency (counts) learned from data.");
		return ret;
	}

	/**
	 * @return the count (absolute frequency) table of
	 *         {@link #getProbabilityFunctionOwner()}
	 */
	public PotentialTable getCountTable() {

		Node owner = getProbabilityFunctionOwner();
		if (owner == null) {
			return null;
		}

		Graph graph = getNetwork();
		if (graph != null) {
			return (PotentialTable) graph
					.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + owner.getName());
		}

		return null;
	}

	/**
	 * 
	 * @return the conditional probability table (relative frequency) of
	 *         {@link #getProbabilityFunctionOwner()}
	 */
	public PotentialTable getProbTable() {
		Node owner = getProbabilityFunctionOwner();
		if (owner instanceof ProbabilisticNode) {
			return ((ProbabilisticNode) owner).getProbabilityFunction();
		}

		return null;
	}

	/**
	 * @return the factory to instantiate a {@link JTable} for visualizing and
	 *         editing the count (absolute frequency) table.
	 */
	public synchronized IGUIPotentialTableFactory getGuiTableFactory() {
		if (guiTableFactory == null) {
			guiTableFactory = new PagedGUIPotentialTableFactoryImpl();
		}
		return guiTableFactory;
	}

	/**
	 * @param guiTableFactory : the factory to instantiate a {@link JTable} for
	 *                        visualizing and editing the count (absolute frequency)
	 *                        table.
	 */
	public synchronized void setGuiTableFactory(IGUIPotentialTableFactory guiTableFactory) {
		this.guiTableFactory = guiTableFactory;
	}

	@Override
	public void setNetwork(Graph network) {
		this.network = network;
	}

	/**
	 * @return the network set with {@link #setNetwork(Graph)}
	 */
	public Graph getNetwork() {
		return this.network;
	}

}
