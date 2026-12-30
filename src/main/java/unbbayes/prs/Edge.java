package unbbayes.prs;

import java.util.Objects;
import java.awt.Color;
import java.awt.geom.Point2D;

import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;
import unbbayes.util.GeometricUtil;


/**
 *  This class represents an edge between two nodes.
 *
 *@author Michael Onishi
 *@author Rommel Carvalho
 */
public class Edge implements java.io.Serializable {
	
	private static Color color = Color.black;
	
	/**
	 * 
	 */
	private static final long serialVersionUID = -3912210617648282346L;

	/**
     *  Guarda o primeiro n�. Quando h� orienta��o assume sem�ntica como origem.
     */
    private Node node1;

    /**
     *  Guarda o segundo n�. Quando h� orienta��o assume sem�ntica como destino.
     */
    private Node node2;

    /**
     *  Status de sele��o. Utilizado pela interface.
     */
    private boolean bSelected;
    
    /**
     *  Status que indica se existe ou n�o dire��o no arco. Utilizado pela interface.
     */
    private boolean direction;

	private boolean isChangeDirectionSupported = true;


    /**
     *  Creates an edge from node1 to node2.
     *
     *@param  node1  starting node
     *@param  node2  destination node
     */
    public Edge(Node no1, Node no2) {
        this.node1 = no1;
        this.node2 = no2;
        
        // assert node1 != node2 : "arco malfeito";
        direction = true;
    }

    
    /**
     *  Modifica o status de dire��o do arco.
     *
     *@param  direction  status de exist�ncia de dire��o.
     */
    public void setDirection(boolean direction) {
        this.direction = direction;
    }
  
//    /**
//     *  Modified by Young
//     */
//    public boolean getDirection() {
//        return this.direction;
//    }
    
    /**
     *  Retorna o primeiro n� associado ao arco.
     *
     *@return    o primeiro n� associado ao arco.
     */
    public Node getOriginNode() {
        return node1;
    }


    /**
     *  Retorna o segundo n� associado ao arco.
     *
     *@return    o segundo n� associado ao arco.
     */
    public Node getDestinationNode() {
        return node2;
    }
    
    /**
     *  Retorna o status de dire��o do arco.
     *
     *@return    status de dire��o.
     */
    public boolean hasDirection() {
        return direction;
    }
 
 	/**
 	 *  Swaps the direction of this arc. 
 	 *  The parent becomes a child, and the child becomes the parent
 	 *  @throws IllegalArgumentException if one of the nodes refuses the new parent or child; the arc is as before then
 	 *  @see #isChangeDirectionSupported()
 	 *  @see unbbayes.prs.undo.ArcTurnEdit
 	 */   
    public void changeDirection() {
    	if (!isChangeDirectionSupported()) {
    		Debug.println(getClass(), "Change direction not supported: " + this);
    		return;
    	}
    	// Faz a troca na lista de pais e filhos de node1 e node2
    	node1.removeChild(node2);
	    node2.removeParent(node1);
	    try {
			node1.addParent(node2);
			node2.addChild(node1);
		} catch (InvalidParentException e) {
			// don't leave the arc without a parent or a child
			node1.removeParent(node2);
			node2.removeChild(node1);
			try {
				node1.addChild(node2);
				node2.addParent(node1);
			} catch (InvalidParentException impossible) {
				e.addSuppressed(impossible); // they accepted each other before
			}
			throw new IllegalArgumentException(e);
		}
	    
	    // Faz a troca no pr�prio Edge
    	Node aux = node1;
    	node1 = node2;
    	node2 = aux;
    	
    	if (node2 instanceof IRandomVariable) {
			IRandomVariable v2 = (IRandomVariable) node2;
			IProbabilityFunction auxTab = v2.getProbabilityFunction();
			auxTab.addVariable(node1);
		}
    	 if (node1 instanceof IRandomVariable) {
    		IRandomVariable auxTabledVariable = (IRandomVariable)node1;
    		IProbabilityFunction auxPotentialTable = (IProbabilityFunction)auxTabledVariable.getProbabilityFunction();
    		auxPotentialTable.removeVariable(node2, true);
 	    }
    }
       
    /**
	 * @see java.lang.Object#toString()
	 */
	public String toString() {
		return "Edge: " + node1.toString() + " -> " + node2.toString();
	}
	
	/**
     *  Get the edge's color.
     *	@return The edge's color.
     */
    public static Color getColor() {
        return color;
    }
    
    /**
     *  Set the edge's color.
     *
     *@param rgb The edge's RGB color.
     */
    public static void setColor(int rgb) {
        color = new Color(rgb);
    }
    
	public boolean isPointInDrawableArea(int x, int y) {
		double x1 = node1.getPosition().getX();
        double y1 = node1.getPosition().getY();
        double x2 = node2.getPosition().getX();
        double y2 = node2.getPosition().getY();;
        
        double yTeste = ((y2 - y1) / (x2 - x1)) * x + (y1 - x1 * ((y2 - y1) / (x2 - x1)));
        double xTeste = (y - (y1 - x1 * ((y2 - y1) / (x2 - x1)))) / ((y2 - y1) / (x2 - x1));

        //by young
        Point2D.Double ponto1 = GeometricUtil.getCircunferenceTangentPoint(node1.getPosition(), node2.getPosition(), (node1.getWidth() + node1.getHeight())/4);
        Point2D.Double ponto2 = GeometricUtil.getCircunferenceTangentPoint(node2.getPosition(), node1.getPosition(), (node1.getWidth() + node1.getHeight())/4);

        if (ponto1.getX() < ponto2.getX()) {
            if (((y <= yTeste + 5) && (y >= yTeste - 5)) || ((x <= xTeste + 5) && (x >= xTeste - 5))) {
                if (ponto1.getY() < ponto2.getY()) {
                    if ((y >= ponto1.getY() - 5) && (y <= ponto2.getY() + 5) && (x >= ponto1.getX() - 5) && (x <= ponto2.getX() + 5)) {
                        return true;
                    }
                }
                else {
                    if ((y >= ponto2.getY() - 5) && (y <= ponto1.getY() + 5) && (x >= ponto1.getX() - 5) && (x <= ponto2.getX() + 5)) {
                        return true;
                    }
                }
            }
        }
        else {
            if (((y <= yTeste + 5) && (y >= yTeste - 5)) || ((x <= xTeste + 5) && (x >= xTeste - 5))) {
                if (ponto1.getY() < ponto2.getY()) {
                    if ((y >= ponto1.getY() - 5) && (y <= ponto2.getY() + 5) && (x >= ponto2.getX() - 5) && (x <= ponto1.getX() + 5)) {
                        return true;
                    }
                }
                else {
                    if ((y >= ponto2.getY() - 5) && (y <= ponto1.getY() + 5) && (x >= ponto2.getX() - 5) && (x <= ponto1.getX() + 5)) {
                        return true;
                    }
                }
            }
        }
		return false;
	}
	
	public boolean isSelected() {
        return bSelected;
    }
	
	public Point2D.Double getOriginPosition() {
		return node1.getPosition();
	}
	
	public void setOriginPosition(double x, double y) {
		node1.setPosition(x, y);		
	}
	
	public Point2D.Double getDestinationPosition() {
		return node2.getPosition();
	}
	
	public void setDestinationPosition(double x, double y) {
		node2.setPosition(x, y);
		
	}
	
	/**
	 * Checks if this edge connects the specified nodes.
	 * @param originNode
	 * @param destinationNode
	 * @param isToIgnoreDirection : if true, the direction of this edge will not be considered when checking for link.
	 * @return true if this edge is connecting the specified nodes. False otherwise.
	 * @see #getOriginNode()
	 * @see #getDestinationNode()
	 */
	public boolean isConnectingNodes(INode originNode , INode destinationNode, boolean isToIgnoreDirection) {
		if (getOriginNode().equals(originNode) && getDestinationNode().equals(destinationNode)) {
			// this arc is node1->node2
			return true;
		} else if (isToIgnoreDirection && getOriginNode().equals(destinationNode) && getDestinationNode().equals(originNode)) {
			// this arc is node2->node1
			return true;
		}
		// this arc either doesn't connect the nodes, or the direction was not the same.
		return false;
	}


	/**
	 * Two edges are equal if they connect the same two nodes: from the same origin to the same destination, or in either
	 * direction if neither edge has one. To look for an edge of another network, such as a copy, use
	 * {@link SameName#sameEdge(Edge, Edge)} (issue #37).
	 * @see java.lang.Object#equals(java.lang.Object)
	 */
	public boolean equals(Object obj) {
		
		// initial assertions
		if (obj == null) {
			return false;
		}
		if (this == obj) {
			return true;
		}
		
		boolean ret = false;
		
		// we may consider 2 edges are the same if they point to the same nodes
		if (obj instanceof Edge) {
			Edge ed = (Edge)obj;
			if (this.node1 != null && this.node2 != null) {
				// no node is null
				ret =  this.node1.equals(ed.node1) && this.node2.equals(ed.node2);
				
				// test undirected edge equality as well.
				if (!ret && !ed.hasDirection() && !this.hasDirection()) {
					ret = this.node1.equals(ed.node2) && this.node2.equals(ed.node1);
				}
			} else if (this.node1 != null) {
				// node2 is null
				ret = this.node1.equals(ed.node1) && (ed.node2 == null);
				
				// test undirected edge equality as well.
				if (!ret && !ed.hasDirection() && !this.hasDirection()) {
					ret = this.node1.equals(ed.node2) && (ed.node1 == null);
				}
			} else if (this.node2 != null) {
				//  node 1 is null
				ret = (ed.node1 == null) && this.node2.equals(ed.node2);
				
				// test undirected edge equality as well.
				if (!ret && !ed.hasDirection() && !this.hasDirection()) {
					ret = (ed.node2 == null) && this.node2.equals(ed.node1);
				}
			} else {
				// both nodes are null
				ret = (ed.node1 == null) && (ed.node2 == null);
			}
			
		}
		
		return ret;
	}


	/**
	 * @return if true, {@link #changeDirection()} will be executed. If false,
	 *         {@link #changeDirection()} will be skipped.
	 * @see #changeDirection()
	 */
	public boolean isChangeDirectionSupported() {
		return isChangeDirectionSupported;
	}

	/**
	 * @param isRevertEdgeSupported:
	 *            if true, {@link #changeDirection()} will be executed. If
	 *            false, {@link #changeDirection()} will be skipped.
	 */
	public void setChangeDirectionSupported(boolean isRevertEdgeSupported) {
		this.isChangeDirectionSupported = isRevertEdgeSupported;
	}
	

	/**
	 * Fits {@link #equals(Object)}: it comes from the two nodes, and it is the same in either direction, so that an edge is
	 * still found in a set after {@link #changeDirection()} (issue #37).
	 * <p>
	 * The hash follows the nodes' names, so it changes when a node is renamed: a map that must keep its edges through that
	 * has to go by the object ({@link java.util.IdentityHashMap}).
	 */
	@Override
	public int hashCode() {
		return Objects.hashCode(node1) + Objects.hashCode(node2);
	}

}

