package unbbayes.gui;

import java.awt.Component;
import java.awt.Container;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.text.JTextComponent;

/**
 * What the fields of a panel say at one moment, so that they can say it again (#3000). It lets the options of Core 5.0 take
 * back and restore the settings of any algorithm, a plug-in's too, without asking the plug-in for more than its panel.
 */
final class FieldValues {

	/** With a point or a comma, because some panels take both. One that doesn't says so when its settings are used. */
	private static final Pattern NUMBER = Pattern.compile("[-+]?(\\d+[.,]?\\d*|[.,]\\d+)([eE][-+]?\\d+)?");

	private final Map<Component, Object> values = new IdentityHashMap<Component, Object>();
	private final Map<Component, Boolean> enabled = new IdentityHashMap<Component, Boolean>();

	private FieldValues() {
	}

	/** @return what the fields in this panel say now */
	static FieldValues of(Container panel) {
		FieldValues now = new FieldValues();
		now.read(panel);
		return now;
	}

	private void read(Container in) {
		for (Component each : in.getComponents()) {
			enabled.put(each, each.isEnabled());
			if (isField(each)) {
				values.put(each, valueOf(each));
			} else if (each instanceof Container) { // the inside of a field is the field's own matter
				read((Container) each);
			}
		}
	}

	private static boolean isField(Component c) {
		return c instanceof JToggleButton || c instanceof JTextComponent || c instanceof JComboBox || c instanceof JSpinner
				|| c instanceof JSlider;
	}

	private static Object valueOf(Component field) {
		if (field instanceof AbstractButton) {
			return ((AbstractButton) field).isSelected();
		} else if (field instanceof JTextComponent) {
			return ((JTextComponent) field).getText();
		} else if (field instanceof JComboBox) {
			return ((JComboBox<?>) field).getSelectedItem();
		} else if (field instanceof JSpinner) {
			return ((JSpinner) field).getValue();
		}
		return ((JSlider) field).getValue();
	}

	/** Makes the fields say it again. A field that already does isn't touched, so its listeners aren't called. */
	void restore() {
		for (Map.Entry<Component, Object> each : values.entrySet()) {
			Component field = each.getKey();
			Object value = each.getValue();
			if (Objects.equals(value, valueOf(field))) {
				continue;
			}
			if (field instanceof AbstractButton) {
				((AbstractButton) field).setSelected((Boolean) value);
			} else if (field instanceof JTextComponent) {
				((JTextComponent) field).setText((String) value);
			} else if (field instanceof JComboBox) {
				((JComboBox<?>) field).setSelectedItem(value);
			} else if (field instanceof JSpinner) {
				((JSpinner) field).setValue(value);
			} else {
				((JSlider) field).setValue((Integer) value);
			}
		}
		for (Map.Entry<Component, Boolean> each : enabled.entrySet()) {
			each.getKey().setEnabled(each.getValue()); // a field that another one turns off
		}
	}

	/** @return whether every field still says the same */
	boolean isUnchanged() {
		for (Map.Entry<Component, Object> each : values.entrySet()) {
			if (!Objects.equals(each.getValue(), valueOf(each.getKey()))) {
				return false;
			}
		}
		return true;
	}

	/** @return the text fields, in no order */
	Iterable<JTextComponent> getTexts() {
		java.util.List<JTextComponent> texts = new java.util.ArrayList<JTextComponent>();
		for (Component each : values.keySet()) {
			if (each instanceof JTextComponent) {
				texts.add((JTextComponent) each);
			}
		}
		return texts;
	}

	/** @return the fields that offer a choice, in no order */
	Iterable<JComboBox<?>> getChoices() {
		java.util.List<JComboBox<?>> choices = new java.util.ArrayList<JComboBox<?>>();
		for (Component each : values.keySet()) {
			if (each instanceof JComboBox) {
				choices.add((JComboBox<?>) each);
			}
		}
		return choices;
	}

	/**
	 * @return whether the field had a number and has something else now. A panel can't say which texts it takes, but one that
	 *         started with a number is asking for a number
	 */
	boolean lostItsNumber(JTextComponent field) {
		return field.isEnabled() && isNumber((String) values.get(field)) && !isNumber(field.getText());
	}

	private static boolean isNumber(String text) {
		return text != null && NUMBER.matcher(text.trim()).matches();
	}
}
