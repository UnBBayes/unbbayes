package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.border.Border;

import unbbayes.util.ApplicationPropertyHolder;
import unbbayes.util.ResourceController;

/**
 * About pane with informations of the program. 
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @author Rommel Novaes Carvalho (rommel.carvalho@gmail.com)
 */
public class AboutPane extends JDialog{

	private static final long serialVersionUID = -4899450284495188960L;

	private Color backgroundColor; 
	
	private String version; 
	private String buildID; 
	private String stableStatus; 
	
	private static final String COLABORATORS_PAGE = "/html/Colaborators.html"; 
	private static final String LOGO_PICTURE = "/img/logo_small.png"; 
	private static final String GNU_LICENCE_PREVIEW_PAGE = "/html/GNULicencePreview.html"; 
	
	private ResourceBundle resource = ResourceController.RS_GUI; 
	
	/**
	 * Makes an HTML pane of this dialog use the look and feel's text colour and font (#1854). An
	 * {@link JEditorPane} showing HTML paints with the HTML kit's own defaults (black text), or with a colour the
	 * page hard-codes, so in the dark theme the Collaborators list was dark blue on dark grey. With
	 * {@link JEditorPane#HONOR_DISPLAY_PROPERTIES} the page takes the pane's foreground and font instead; set it
	 * before the page is loaded.
	 *
	 * @param pane the pane, before {@link JEditorPane#setPage(java.net.URL)}
	 */
	static void applyThemeColours(JEditorPane pane) {
		pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
		java.awt.Color text = javax.swing.UIManager.getColor("Label.foreground");
		if (text != null) {
			pane.setForeground(text);
		}
		java.awt.Font font = javax.swing.UIManager.getFont("Label.font");
		if (font != null) {
			pane.setFont(font);
		}
	}

	public AboutPane(){
		super(UnBBayesFrame.getIUnBBayes(), true); 
		initialize(); 
		setTitle(resource.getString("AboultPane")); 
	
		this.setLocation(GUIUtils.getCenterPositionForComponent(400,270));	

		BorderLayout borderLayout = new BorderLayout(); 
		setLayout(borderLayout);
		add(new MainPane(), BorderLayout.CENTER); 
		add(new LogoPane(), BorderLayout.LINE_START); 
		
		setMinimumSize(new Dimension(400, 270)); 
		setMaximumSize(new Dimension(400, 270));
		pack(); 
		backgroundColor = getBackground(); 
	}
	
	/**
	 * The build id to show. Maven stamps {@code buildId} into application.properties at build time (#1402); a run
	 * from an IDE or a plain class folder sees the raw {@code ${build.id}} placeholder, which is shown as
	 * "development" instead.
	 * @param raw the {@code buildId} property
	 * @return {@code raw}, or "development" when it is empty or still an unfiltered placeholder
	 */
	static String displayBuildId(String raw) {
		if (raw == null || raw.trim().isEmpty() || raw.contains("${")) {
			return "development";
		}
		return raw.trim();
	}

	private void initialize(){
	    version = ApplicationPropertyHolder.getProperty().getProperty("version", ""); 
	    buildID = displayBuildId(ApplicationPropertyHolder.getProperty().getProperty("buildId", "")); 
	    stableStatus = ApplicationPropertyHolder.getProperty().getProperty("stableStatus", ""); 	
	}
	
	class MainPane extends JPanel{
		
		public MainPane(){
			super();
			setLayout(new BorderLayout()); 
			add(buildHelpPanel(), BorderLayout.NORTH); 
			setPreferredSize(new Dimension(400, 300)); 
			setResizable(false);
		}
		
		private JPanel buildHelpPanel(){
			JPanel helpPanel = new JPanel(); 
			helpPanel.setLayout(new BorderLayout()); 
			
			JEditorPane editorPane = new JEditorPane();
			editorPane.setEditable(false);
			applyThemeColours(editorPane);
			java.net.URL helpURL = AboutPane.class.getResource(
					GNU_LICENCE_PREVIEW_PAGE);
			
			if (helpURL != null) {
			    try {
			        editorPane.setPage(helpURL);
			    } catch (IOException e) {
			        System.err.println("Attempted to read a bad URL: " + helpURL);
			    }
			} else {
			    System.err.println("Attempted to read a bad URL: " + helpURL);
			}
			
			editorPane.setBackground(backgroundColor); 
			
			Border etched = BorderFactory.createLoweredBevelBorder(); 
			Border empty = BorderFactory.createEmptyBorder(5, 5, 5, 5); 
			Border compound = BorderFactory.createCompoundBorder(empty, etched); 
			editorPane.setBorder(compound); 
			
			helpPanel.add(editorPane, BorderLayout.NORTH); 
			helpPanel.add(new CollaboratorPane(), BorderLayout.CENTER); 
			helpPanel.add(new InformationPane(), BorderLayout.SOUTH); 
			
			return helpPanel; 
		}
		
	}
	
	private class InformationPane extends JPanel{
		
		JButton btnClose; 
		JButton btnLicence; 
		JButton btnFeatures; 
		JButton btnHistoric; 
		
		public InformationPane(){
			
			setLayout(new BorderLayout()); 
			this.setPreferredSize(new Dimension(100, 50)); 
			
			btnLicence = new JButton(resource.getString("ReadLicense")); 
			btnLicence.setEnabled(false); 
			btnFeatures = new JButton(resource.getString("Features"));
			btnFeatures.setEnabled(false); 
			btnHistoric = new JButton(resource.getString("VersionHistory")); 
			btnHistoric.setEnabled(false); 
			btnClose = new JButton(resource.getString("CloseAboultPane")); 
			
			JToolBar jtb = new JToolBar();
			jtb.setLayout(new FlowLayout(FlowLayout.TRAILING)); 
//			jtb.add(btnLicence); 
//			jtb.add(btnFeatures); 
//			jtb.add(btnHistoric); 
			jtb.add(btnClose); 
			jtb.setFloatable(false); 
			
			add(jtb, BorderLayout.NORTH); 
			
			addListeners(); 
		}
		
		private void addListeners(){
			btnClose.addActionListener(new ActionListener(){

				public void actionPerformed(ActionEvent e) {
					AboutPane.this.dispose(); 
				}
				
			}); 
		}
		
	}
	
	/**
	 * Pane that show a html with the list of colaborators of this project
	 * 
	 * @author Laecio
	 */
	private class CollaboratorPane extends JPanel{
		
		public CollaboratorPane(){
			
			super(); 
			this.setPreferredSize(new Dimension(100, 150)); 
			this.setLayout(new BorderLayout()); 
			
			JEditorPane editorPane = new JEditorPane();
			editorPane.setEditable(false);
			applyThemeColours(editorPane);
			java.net.URL helpURL = AboutPane.class.getResource(COLABORATORS_PAGE);
			
			if (helpURL != null) {
			    try {
			        editorPane.setPage(helpURL);
			    } catch (IOException e) {
			        System.err.println("Attempted to read a bad URL: " + helpURL);
			    }
			} else {
			    System.err.println("Attempted to read a bad URL: " + helpURL);
			}
			
			editorPane.setBackground(backgroundColor); 
			
  	        JScrollPane scrollPane =
  	            new JScrollPane(editorPane,
  	                            JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,
  	                            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
  	        scrollPane.setBorder(BorderFactory.createTitledBorder(
  	        		resource.getString("Collaborators"))); 
			this.add(scrollPane, BorderLayout.CENTER); 

		}
	}
	
	private class LogoPane extends JPanel{

		ImageIcon imgLogo = new ImageIcon(getClass().getResource(LOGO_PICTURE)); 
		
		public LogoPane(){
			super(new BorderLayout()); 
			setPreferredSize(new Dimension(200, 300)); 
			
			JLabel labelImg = new JLabel(imgLogo); 
			this.add(labelImg, BorderLayout.CENTER);
			this.add(new VersionPane(), BorderLayout.SOUTH); 
		}
		
	}
	
	private class VersionPane extends JPanel{
		
		public VersionPane(){
			super(new GridLayout(4,1)); 
			
			String status; 
			if(stableStatus.equals("0")){
				status = resource.getString("stableStatusAlpha"); 
			}else{
				if(stableStatus.equals("1")){
					status = resource.getString("stableStatusBeta"); 
				}else{
					if(stableStatus.equals("2")){
						status = resource.getString("stableStatusStable"); 
					}else{
						status = ""; 
					}
				}
			}
			
			JLabel labelVersion = new JLabel(("   " + resource.getString("Version") + ": " + version + " (" + status + ")")); 
			JLabel labelBuildID= new JLabel("   " + resource.getString("Buildid") + ": " + buildID); 
			
			add(labelVersion); 
			add(labelBuildID); 
			add(new JLabel()); 
			add(new JLabel()); 
		}
		
	}
	
}
