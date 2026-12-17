package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.JViewport;

import unbbayes.controller.IconController;
import unbbayes.draw.UCanvas;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;


/**
 * The dialog where the learned structure is reviewed (arcs added, reversed or removed) before the probabilities are
 * learned. It opens modal, over the UnBBayes window, sized to the whole learned network up to the screen (#491).
 * @version 1.0
 */
public class LearningPNEditionDialog extends JDialog {
	
//TODO REMOVER ESSA CLASSE!!!
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;		
	
    private JToolBar jtb;
    private JViewport view;
    
    //by young
    //private LearningPNEditionPane rede;
    private GraphPane rede;
    private JButton insereArco;
    private JButton reaprende;
    private JScrollPane jspView;
    private ProbabilisticNetwork net;

    protected IconController iconController = IconController.getInstance();

	/** Load resource file from this package */
  	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.gui.resources.GuiResources.class.getName());

    /** The smallest the dialog opens, in pixels (what it always was before #491). */
    static final Dimension MINIMUM_SIZE = new Dimension(550, 470);

    /** Space kept around the dialog on the screen's usable area, in pixels. */
    static final int SCREEN_MARGIN = 20;

    /**
     * Space the window's own parts take around the drawing: the title bar and the borders, in pixels. The toolbar and
     * the scroll bars are measured, not guessed.
     */
    private static final int WINDOW_FRAME = 60;

    /** Room left right and below the farthest nodes, in pixels. */
    private static final int DRAWING_MARGIN = 30;

    public LearningPNEditionDialog(ProbabilisticNetwork _net) {
		super(owner(), resource.getString("aprendizagemTitle"), true);
        Container contentPane = getContentPane();
        net = _net;

        setResizable(true);

        insereArco = new JButton(iconController.getEdgeIcon());
        reaprende  = new JButton(iconController.getCompileIcon());
        view       = new JViewport();
        jtb        = new JToolBar();
                
     
        rede       = new LearningPNEditionPane(this, net);
        
        
        jspView    = new JScrollPane(view);

        view.setView(rede);

        insereArco.setToolTipText(resource.getString("arcToolTip"));
        reaprende.setToolTipText(resource.getString("calculateProbabilitiesFromLearningToEditMode"));

        //setar defaults para jspDesenho
        jspView.setHorizontalScrollBar(jspView.createHorizontalScrollBar());
        jspView.setVerticalScrollBar(jspView.createVerticalScrollBar());
        jspView.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
        jspView.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);

        //ao clicar no botao reaprende, mostra-se o menu para escolha do arquivo para o aprendizado.
        reaprende.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae) {
            	List edgeList = net.getEdges();
            	Edge edge;
            	Node node;
            	boolean close = true;
            	for(int i = 0; i < edgeList.size() && close; i++){
                     edge = (Edge)edgeList.get(i);
                    if(!edge.hasDirection()){
                    	JOptionPane.showMessageDialog(LearningPNEditionDialog.this,resource.getString("learningArcsMustBeDirected"),resource.getString("error"),JOptionPane.ERROR_MESSAGE);
                    	return;
                    }
               	}
            	// following restriction is not valid anymore, because core now supports disconnected BN
//               	for(int i = 0; i < net.getNodeCount() && close; i++){
//                     node = net.getNodeAt(i);
//                    if(node.getChildren().size() == 0 && node.getParents().size() == 0){
//                    	JOptionPane.showMessageDialog(null,"Todo no deve tem que ter pelo menos um adjacente.","ERROR",JOptionPane.ERROR_MESSAGE);
//                    	return;
//                    }
//               	}
                setVisible(false);
                dispose();
            }
        });

        insereArco.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae) {
            //by young
           //     rede.setbArco(true);
            	rede.setState(UCanvas.STATE_CONNECT_COMP);
            }
        });

        jtb.add(insereArco);
        jtb.add(reaprende);
        contentPane.add(jtb, BorderLayout.NORTH);
        contentPane.add(jspView, BorderLayout.CENTER);

        // the whole network, up to the screen, and over the UnBBayes window (#491)
        Dimension drawing = drawingSize(net);
        Dimension chrome = new Dimension(
        		jspView.getVerticalScrollBar().getPreferredSize().width + WINDOW_FRAME / 3,
        		jtb.getPreferredSize().height + jspView.getHorizontalScrollBar().getPreferredSize().height + WINDOW_FRAME);
        setSize(fittedSize(drawing, chrome, usableScreen()));
        setLocationRelativeTo(getOwner());
        this.addWindowListener(closeFunction);
        this.setVisible(true);

    }

    /**
     * The extent of the drawn nodes: the right and bottom edges of the farthest ones, plus {@link #DRAWING_MARGIN}.
     * Not {@code GraphPane.getGraphDimension()}, which is the canvas's default size (a large square), not the
     * network's.
     */
    static Dimension drawingSize(ProbabilisticNetwork network) {
        double right = 0;
        double bottom = 0;
        for (Node node : network.getNodes()) {
            right = Math.max(right, node.getPosition().x + node.getWidth());
            bottom = Math.max(bottom, node.getPosition().y + node.getHeight());
        }
        return new Dimension((int) Math.ceil(right) + DRAWING_MARGIN, (int) Math.ceil(bottom) + DRAWING_MARGIN);
    }

    /** The UnBBayes window if there is one, so the dialog opens over it; else a new hidden frame. */
    private static Frame owner() {
        Frame main = UnBBayesFrame.getIUnBBayes();
        return main != null ? main : new Frame();
    }

    /** The screen's usable area (menu bar and Dock left out) of the default screen. */
    private static Rectangle usableScreen() {
        Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        return bounds;
    }

    /**
     * The dialog's size: big enough to show the whole drawing, never smaller than {@link #MINIMUM_SIZE} and never
     * bigger than the screen's usable area less {@link #SCREEN_MARGIN} on each side. Past that, the scroll bars show
     * the rest. The floor wins over the cap: on a screen smaller than 550 x 470 the dialog is still 550 x 470 and
     * runs off the screen, as it always did. That is intended: no supported screen is that small, and a dialog too
     * small to hold its toolbar and a node is worse than one a little too big.
     *
     * @param drawing the size of the learned network's drawing
     * @param chrome  what the window adds around it (toolbar, scroll bars, title bar, borders)
     * @param screen  the screen's usable area
     */
    static Dimension fittedSize(Dimension drawing, Dimension chrome, Rectangle screen) {
        int maxWidth = Math.max(MINIMUM_SIZE.width, screen.width - 2 * SCREEN_MARGIN);
        int maxHeight = Math.max(MINIMUM_SIZE.height, screen.height - 2 * SCREEN_MARGIN);
        int width = Math.min(maxWidth, Math.max(MINIMUM_SIZE.width, drawing.width + chrome.width));
        int height = Math.min(maxHeight, Math.max(MINIMUM_SIZE.height, drawing.height + chrome.height));
        return new Dimension(width, height);
    }

    /**
     *  Retorna o painel da tela de edicao.
     *
     *@return    retorna o jspView (<code>JScrollPane</code>)
     *@see       JScrollPane
     */
    public JScrollPane getJspView() {
        return this.jspView;
    }

    /**
     *  Retorna o painel o view.
     *
     *@return    retorna o view (<code>JViewport</code>)
     *@see       JViewport
     */
    public JViewport getView() {
        return this.view;
    }

    WindowAdapter closeFunction = new WindowAdapter(){
        public void windowClosing(WindowEvent we){}
    };
}