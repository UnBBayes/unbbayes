package unbbayes.gui.mebn.auxiliary;

import java.awt.Color;

import javax.swing.BorderFactory;
import javax.swing.border.TitledBorder;


/** 
 * This class contains auxiliary objects for the MEBN edition panes
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com). 
 */

public class MebnToolkit {

	/** The colour of the panels' titled borders; null (the default) means the theme's colours (#573). */
	private static Color borderColor = null; 
	
	private static Color colorContext = new Color(176, 252, 131); 
	private static Color colorResident = new Color(254, 250, 158);
	private static Color colorInput = new Color(220, 220, 220); 
	
	/** The background of the tab and option buttons; null (the default) means the theme's colours (#2316). */
	private static Color colorTabPanelButton = null; 
	
	private static Color colorTextFieldUnselected = Color.WHITE; 
	private static Color colorTextFieldSelected = new Color(53, 253, 193); //light green 
	private static Color colorTextFieldError = new Color(232, 13, 13); //light red 
	
	//System of color of MEBN GUI
	
	//Color 1: Buttons that open edition panes. 
	private static Color color1 = new Color(187,224,227); //light blue
	
	
	private static Color color2 = new Color(0,0,0); 
	private static Color color3 = new Color(0,0,0); 
	private static Color color4 = new Color(0,0,0); 
	private static Color color5 = new Color(0,0,0); 
	private static Color color6 = new Color(0,0,0); 
	
	/**
	 * A centred titled border for the MEBN panels (the MTheory tree, the findings editor). It used to be blue
	 * line and title, which is dark blue on near-black in the dark theme. Unless {@link #setBorderColor(Color)}
	 * set a colour, the line and the title now take the theme's colours (#573).
	 *
	 * @param title the border's title
	 * @return the border
	 */
	public static TitledBorder getBorderForTabPanel(String title){
		
		TitledBorder titledBorder; 
		
		titledBorder = BorderFactory.createTitledBorder(BorderFactory.createLineBorder(getBorderColor()), title); 
		titledBorder.setTitleColor(borderColor != null ? borderColor : themeColor("TitledBorder.titleColor", "Label.foreground")); 
		titledBorder.setTitleJustification(TitledBorder.CENTER); 
		
		return titledBorder;  
	}
	
	public static void setBorderColor(Color newColor){
		borderColor = newColor; 
	}
	
	/**
	 * The first colour the look and feel defines among {@code keys}, or the label colour.
	 *
	 * @param keys UIManager colour keys, in order of preference
	 * @return a colour of the current theme
	 */
	public static Color themeColor(String... keys) {
		for (String key : keys) {
			Color color = javax.swing.UIManager.getColor(key);
			if (color != null) {
				return color;
			}
		}
		Color label = javax.swing.UIManager.getColor("Label.foreground");
		return label != null ? label : Color.BLACK;
	}

	/**
	 * Whether the current theme is dark: its panel background is closer to black than to white.
	 *
	 * @return true in a dark theme
	 */
	public static boolean isDarkTheme() {
		Color background = javax.swing.UIManager.getColor("Panel.background");
		if (background == null) {
			return false;
		}
		double luminance = (0.299 * background.getRed() + 0.587 * background.getGreen() + 0.114 * background.getBlue()) / 255;
		return luminance < 0.5;
	}

	/**
	 * A colour as an HTML hex string, for labels that colour part of their text.
	 *
	 * @param color the colour
	 * @return e.g. {@code #4a88c7}
	 */
	public static String toHtml(Color color) {
		return String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
	}

	/**
	 * @return the colour set with {@link #setBorderColor(Color)}, or the theme's border colour (#573)
	 */
	public static Color getBorderColor(){
		if (borderColor == null) {
			return themeColor("Component.borderColor", "Separator.foreground");
		}
		return borderColor; 
	}

	public static Color getColorContext() {
		return colorContext;
	}

	public static void setColorContext(Color colorContext) {
		MebnToolkit.colorContext = colorContext;
	}

	public static Color getColorInput() {
		return colorInput;
	}

	public static void setColorInput(Color colorInput) {
		MebnToolkit.colorInput = colorInput;
	}

	public static Color getColorResident() {
		return colorResident;
	}

	public static void setColorResident(Color colorResident) {
		MebnToolkit.colorResident = colorResident;
	}

	public static Color getColorTextFieldError() {
		return colorTextFieldError;
	}

	public static void setColorTextFieldError(Color colorTextFieldError) {
		MebnToolkit.colorTextFieldError = colorTextFieldError;
	}

	public static Color getColorTextFieldSelected() {
		return colorTextFieldSelected;
	}

	public static void setColorTextFieldSelected(Color colorTextFieldSelected) {
		MebnToolkit.colorTextFieldSelected = colorTextFieldSelected;
	}

	public static Color getColorTextFieldUnselected() {
		return colorTextFieldUnselected;
	}

	public static void setColorTextFieldUnselected(Color colorTextFieldUnselected) {
		MebnToolkit.colorTextFieldUnselected = colorTextFieldUnselected;
	}

	public static Color getColor1() {
		return color1;
	}

	public static void setColor1(Color color1) {
		MebnToolkit.color1 = color1;
	}

	public static Color getColor2() {
		return color2;
	}

	public static void setColor2(Color color2) {
		MebnToolkit.color2 = color2;
	}

	public static Color getColor3() {
		return color3;
	}

	public static void setColor3(Color color3) {
		MebnToolkit.color3 = color3;
	}

	public static Color getColor4() {
		return color4;
	}

	public static void setColor4(Color color4) {
		MebnToolkit.color4 = color4;
	}

	public static Color getColor5() {
		return color5;
	}

	public static void setColor5(Color color5) {
		MebnToolkit.color5 = color5;
	}

	public static Color getColor6() {
		return color6;
	}

	public static void setColor6(Color color6) {
		MebnToolkit.color6 = color6;
	}

	/**
	 * The background for the MEBN tab and option buttons (the five buttons above the MTheory tree filter,
	 * the resident node options, the OWL property tabs). It used to be a fixed white, which stayed white in
	 * the dark theme. It is now null unless {@link #setColorTabPanelButton(Color)} set a colour: callers pass
	 * it to {@code setBackground}, and a null background lets the look and feel paint the button in the
	 * theme's colours, selected state included (#2316).
	 *
	 * @return the colour set on purpose, or null for the theme's colours
	 */
	public static Color getColorTabPanelButton() {
		return colorTabPanelButton;
	}

	public static void setColorTabPanelButton(Color colorTabPanelButton) {
		MebnToolkit.colorTabPanelButton = colorTabPanelButton;
	}

}
