package unbbayes.gui;

import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.text.ParseException;
import java.util.function.Consumer;
import java.util.ResourceBundle;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.gui.table.CasesPerPage;
import unbbayes.gui.table.CptTableListener;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl;

/**
 * The pages of a table on its title line (#2039): <i>&lsaquo; Cases [1] to 100 of 4,096 &rsaquo;</i> and <i>Cases on a page
 * [100]</i>. They count cases, which are the columns of numbers, not cells.
 */
final class CasePager extends JPanel {

	private static final long serialVersionUID = 1L;

	private final transient PagedGUIPotentialTableImpl pages;

	/** why the number of cases on a page was limited, until it is said */
	private transient String sayMost;

	private final transient ResourceBundle words;

	/** run after another page was built, to bring the keyboard to it */
	private final transient Runnable turned;

	/** takes the number that is being typed; false when it was refused, and then the page stays */
	private final transient Predicate<JTable> taken;

	/** @param keys where Alt and the arrows turn the page: the panel that holds the table */
	CasePager(PagedGUIPotentialTableImpl pages, ResourceBundle words, JComponent keys, Predicate<JTable> taken,
			Runnable turned) {
		this.taken = taken;
		this.words = words;
		this.pages = pages;
		this.turned = turned;
		setName("modelTablePages");
		setLayout(new BoxLayout(this, BoxLayout.LINE_AXIS));
		NumberFormat whole = NumberFormat.getIntegerInstance();
		int states = states();
		int cases = pages.getPotentialTable().tableSize() / states;
		int first = pages.getCurrentPageCell() / states + 1;
		int onPage = pages.getTable().getColumnCount() - 1;

		JButton previous = arrow("\u2039", words.getString("modelPagePrevious"), "modelPagePrevious", first > 1, () -> turn(-1));
		JButton next = arrow("\u203a", words.getString("modelPageNext"), "modelPageNext", first + onPage - 1 < cases,
				() -> turn(1));
		add(previous);
		gap();
		JLabel label = new JLabel(words.getString("modelPageCases"));
		add(label);
		gap();
		add(field("modelPageFirst", label, whole.format(first), whole, this::showCase));
		gap();
		add(new JLabel(MessageFormat.format(words.getString("modelPageTo"), whole.format(first + onPage - 1), whole.format(cases))));
		gap();
		add(next);
		add(Box.createHorizontalStrut(UIScale.scale(16)));
		JLabel perPage = new JLabel(words.getString("modelPagePerPage"));
		add(perPage);
		gap();
		add(field("modelPagePerPage", perPage, whole.format(CasesPerPage.get()), whole, this::setCasesOnAPage));

		key(keys, KeyEvent.VK_LEFT, "previousCases", () -> {
			if (previous.isEnabled() && pages.getTable().isShowing()) { // not under a plug-in's tab
				turn(-1);
			}
		});
		key(keys, KeyEvent.VK_RIGHT, "nextCases", () -> {
			if (next.isEnabled() && pages.getTable().isShowing()) {
				turn(1);
			}
		});
	}

	private int states() {
		return ((unbbayes.prs.Node) pages.getPotentialTable().getVariableAt(0)).getStatesSize();
	}

	/** @param step 1 for the next page, -1 for the one before */
	void turn(int step) {
		if (!taken.test(pages.getTable())) { // a new page is a new table
			return;
		}
		pages.setCurrentPageCell(pages.getCurrentPageCell() + step * pages.getPageSize());
		turned.run();
	}

	/** Opens the page that has this case; a number that is too large opens the last one. */
	private void showCase(int number) {
		if (!taken.test(pages.getTable())) {
			return;
		}
		int states = states();
		int cases = pages.getPotentialTable().tableSize() / states;
		int perPage = pages.getPageSize() / states;
		pages.setCurrentPageCell((Math.max(1, Math.min(number, cases)) - 1) / perPage * perPage * states);
		turned.run();
	}

	private void setCasesOnAPage(int number) {
		if (!taken.test(pages.getTable())) {
			return;
		}
		CasesPerPage.set(number);
		if (number > CasesPerPage.MOST) {
			sayMost = MessageFormat.format(words.getString("modelPageMost"), CasesPerPage.MOST);
		}
		int states = states();
		pages.setPageSize((int) Math.min((long) CasesPerPage.get() * states, pages.getPotentialTable().tableSize()));
		turned.run();
		if (sayMost != null) {
			String why = sayMost;
			sayMost = null;
			// after the new page is followed, as in turned
			SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> tell(why)));
		}
	}

	/** Says it where the table says why something typed changed nothing. */
	@SuppressWarnings("unchecked")
	private void tell(String why) {
		Object place = pages.getTable().getClientProperty(CptTableListener.SAY);
		if (place instanceof Consumer) {
			((Consumer<String>) place).accept(why);
		}
	}

	private void gap() {
		add(Box.createHorizontalStrut(UIScale.scale(6)));
	}

	private static JButton arrow(String sign, String name, String id, boolean on, Runnable then) {
		JButton button = new JButton(sign);
		button.setName(id);
		button.setToolTipText(name);
		button.getAccessibleContext().setAccessibleName(name);
		button.putClientProperty("JButton.buttonType", "toolBarButton");
		button.setEnabled(on);
		button.addActionListener(e -> then.run());
		return button;
	}

	/** A field with a number, taken with Enter; what is no number leaves it as it was. */
	private static JTextField field(String name, JLabel label, String text, NumberFormat whole, IntConsumer then) {
		JTextField field = new JTextField(text, 5);
		field.setName(name);
		field.setMaximumSize(field.getPreferredSize());
		label.setLabelFor(field);
		// left without Enter, or with Esc, it says the page's number again
		field.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) {
					field.setText(text);
				}
			}
		});
		field.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "pageNumber");
		field.getActionMap().put("pageNumber", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				field.setText(text);
			}
		});
		field.addActionListener(e -> {
			Integer number = number(field.getText().trim(), whole);
			if (number == null) {
				field.setText(text);
				return;
			}
			then.accept(number);
		});
		return field;
	}

	/**
	 * @return the number that the whole text says, as plain digits or as the field writes it (4,096); null for anything else,
	 *         such as 1,5 or 1 000, which a parser would read in part
	 */
	private static Integer number(String text, NumberFormat whole) {
		try {
			long number = whole.parse(text).longValue();
			if (!text.matches("\\d+") && !text.equals(whole.format(number))) {
				return null;
			}
			return (int) Math.min(Integer.MAX_VALUE, number);
		} catch (ParseException notANumber) {
			return null;
		}
	}

	private static void key(JComponent on, int key, String name, Runnable then) {
		on.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key, InputEvent.ALT_DOWN_MASK), name);
		on.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				then.run();
			}
		});
	}
}
