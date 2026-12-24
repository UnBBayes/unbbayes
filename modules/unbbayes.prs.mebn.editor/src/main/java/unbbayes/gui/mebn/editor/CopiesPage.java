package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractAction;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.ResidentNode;

/** <b>Copies › Choose…</b> in the inspector (#2878): the resident nodes of the model, which a field filters, for an input node to copy. */
class CopiesPage extends PartPanel {

	private static final long serialVersionUID = 1L;

	private final transient InputNode node;
	private final transient NodeEdits edits;
	private final transient PartHost host;
	private final transient Runnable back;
	private final JTextField filter = new JTextField();
	private final DefaultListModel<ResidentNode> found = new DefaultListModel<ResidentNode>();
	private final JList<ResidentNode> list = new JList<ResidentNode>(found);
	private final JButton use;

	CopiesPage(InputNode node, Words words, NodeEdits edits, PartHost host, Runnable back) {
		super(node, words);
		this.node = node;
		this.edits = edits;
		this.host = host;
		this.back = back;
		setName("copiesPage");
		add(0, back(back));
		filter.setName("filterResidents");
		filter.putClientProperty("JTextField.placeholderText", words.get("filter"));
		filter.getAccessibleContext().setAccessibleName(words.get("filter"));
		filter.setMaximumSize(new Dimension(Integer.MAX_VALUE, filter.getPreferredSize().height));
		filter.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				refresh();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				refresh();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only a style
			}
		});
		filter.addActionListener(e -> useSelected()); // Enter takes the only one, or the one that is selected
		add(12, filter);
		list.setName("residents");
		list.getAccessibleContext().setAccessibleName(words.get("copies"));
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setVisibleRowCount(12);
		list.setCellRenderer(new DefaultListCellRenderer() {

			private static final long serialVersionUID = 1L;

			{
				putClientProperty("html.disable", Boolean.TRUE); // a name is text
			}

			@Override
			public Component getListCellRendererComponent(JList<?> of, Object value, int index, boolean selected, boolean focus) {
				String text = Part.label((ResidentNode) value, words);
				super.getListCellRendererComponent(of, text, index, selected, focus);
				setToolTipText(text + " \u00b7 " + ((ResidentNode) value).getMFrag().getName());
				return this;
			}
		});
		list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "use");
		list.getActionMap().put("use", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				useSelected();
			}
		});
		list.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					useSelected();
				}
			}
		});
		JScrollPane scroll = new JScrollPane(list);
		scroll.setPreferredSize(new Dimension(UIScale.scale(120), UIScale.scale(260)));
		scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, UIScale.scale(260)));
		add(8, scroll);
		use = Look.button("useResident", words.get("copyThis"), null);
		use.addActionListener(e -> useSelected());
		list.addListSelectionListener(e -> use.setEnabled(list.getSelectedIndex() >= 0));
		add(10, use);
		refresh();
	}

	@Override
	String getTitleKey() {
		return "copies";
	}

	@Override
	final void refresh() {
		ResidentNode selected = found.isEmpty() && filter.getText().isEmpty() ? MFragNodeShape.homeOf(node) : list.getSelectedValue();
		String wanted = filter.getText().trim().toLowerCase(Locale.ROOT);
		found.clear();
		List<ResidentNode> all = edits.residents();
		for (ResidentNode one : all) {
			if (one.getName().toLowerCase(Locale.ROOT).contains(wanted)
					|| one.getMFrag().getName().toLowerCase(Locale.ROOT).contains(wanted)) {
				found.addElement(one);
				if (one == selected) {
					list.setSelectedIndex(found.size() - 1);
				}
			}
		}
		if (found.size() == 1) {
			list.setSelectedIndex(0);
		}
		list.ensureIndexIsVisible(list.getSelectedIndex());
		use.setEnabled(list.getSelectedIndex() >= 0);
	}

	private void useSelected() {
		ResidentNode chosen = list.getSelectedValue();
		if (chosen != null && (chosen == node.getInputInstanceOf()
				|| host.edit(null, null, () -> edits.setCopied(node, chosen), words.get("nowCopies", chosen.getName())))) {
			back.run();
		}
	}
}
