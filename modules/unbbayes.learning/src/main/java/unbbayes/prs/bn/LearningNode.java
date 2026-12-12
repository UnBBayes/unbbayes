package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.util.SetToolkit;

/**
 * This node defines a variables/attribute in a database to be used in Bayesian
 * learning. These variables have a list of parents, an array of possible
 * states, an array of predecessors which are candidates for parent nodes in the
 * learned BN, and a threshold indicating the maximum number of parents to be
 * allowed.
 * 
 * @version 1.1
 * @author Danilo Custodio da Silva
 * @author Shou Matsumoto
 */

public class LearningNode extends ProbabilisticNode implements Cloneable {

	private static final long serialVersionUID = 353281334816257740L;

	private List<Node> predecessors;
//	private LearningNode variavelAux;
	private int numMaxParents;
	private int pos;
	private boolean rep = false;
	private boolean participates;

	/**
	 * Default constructor
	 * 
	 * @param name - Name and identifier of this LearningNode(<code>String<code>)
	 * @param pos  - position of this LearningNode in the original data
	 *             (<code>int<code>)
	 */
	public LearningNode(String name, int pos) {
		super();
		setName(name);
		predecessors = new ArrayList<Node>();
		numMaxParents = 10;
		participates = true;
		this.pos = pos;
		setDescription(name);
	}

	/**
	 * @param rep : true if this variable represents an attribute/column which
	 *            indicates how many times the entry repeats in the training data.
	 *            False otherwise.
	 * @see #getRep()
	 */
	public void isRep(boolean rep) {
		this.rep = rep;
	}

	/**
	 * @return true if this variable represents an attribute/column which indicates
	 *         how many times the entry repeats in the training data. False
	 *         otherwise.
	 * @see #isRep(boolean)
	 */
	public boolean getRep() {
		return rep;
	}

	/**
	 * @return a copy of this variable, but with new references.
	 * @see LearningNode
	 */
	public Object clone() {
		LearningNode var = new LearningNode(this.name, this.pos);
		var.setParents(SetToolkit.clone(parents));

		var.setStates(SetToolkit.clone(states));
		/*
		 * direct access to the protected attribute "states" such as the above should be
		 * eventually substituted with the following, which is more flexible and
		 * friendly to subclasses, although the solution belo may not properly clone the
		 * customized behaviors of extensions of List.
		 */
		// var.setStates(getStatesCopy());

		var.setPredecessors(SetToolkit.clone(predecessors));
		var.setNumMaxParents(this.numMaxParents);
		return var;
	}

	/**
	 * @return int - position of this LearningNode in the original data
	 *         (<code>int<code>)
	 */
	public int getPos() {
		return this.pos;
	}

	/**
	 * @param pos - position of this LearningNode in the original data
	 *            (<code>int<code>)
	 */
	public void setPos(int pos) {
		this.pos = pos;
	}

	/**
	 * Metodo que coloca na variavel o numero maximo de pais permitidos a ela.
	 * 
	 * @param numero - Numero maximo de pais(<code>int<code>)
	 * 
	 * @deprecated use {@link #setNumMaxParents(int)}
	 */
	@Deprecated
	public void setNumeroMaximoPais(int numero) {
		numMaxParents = numero;
	}

	/**
	 * @param max - threshold for the maximum number of parents allowed for this
	 *            node (<code>int<code>)
	 */
	public void setNumMaxParents(int max) {
		numMaxParents = max;
	}

	/**
	 * Metodo que indica o numero maximo de pais que uma variavel pode ter.
	 * 
	 * @return int - Retorna o numero maximo de pais que uma variavel pode conter
	 * 
	 * @deprecated use {@link #getNumMaxParents()} instead.
	 */
	@Deprecated
	public int getNumeroMaximoPais() {
		return this.numMaxParents;
	}

	/**
	 * @return int - threshold for the maximum number of parents allowed for this
	 *         node (<code>int<code>)
	 */
	public int getNumMaxParents() {
		return this.numMaxParents;
	}

	/**
	 * @return List - list of possible states of this variable
	 * 
	 * @deprecated use {@link #getStatesCopy()} instead.
	 */
	@Deprecated
	public List<String> getEstados() {
		return states;
	}

	/**
	 * Metodo que retorna os predecessores de uma variavel, ou seja, as variaveis
	 * que podem ser pais dessa variavel.
	 * 
	 * @return List - Array de predecessores da variavel
	 * @see List
	 * 
	 * @deprecated use {@link #getPredecessors()} instead.
	 */
	@Deprecated
	public ArrayList<Node> getPredecessores() {
		if (predecessors instanceof ArrayList) {
			return (ArrayList<Node>) predecessors;
		}
		return new ArrayList<>(predecessors);
	}
	
	/**
	 * @return predecessors of this variable (potential candidates for parents).
	 */
	public List<Node> getPredecessors() {
		return predecessors;
	}

	/**
	 * Metodo que retorna os pais de uma variavel.
	 * 
	 * @return List - Array de pais da variavel
	 * @see List
	 * 
	 * @deprecated use {@link #getParents()} or {@link #getParentNodes()} instead
	 */
	public ArrayList<Node> getPais() {
		return getParents();
	}

	/**
	 * Metodo que retorna a tabela com todas as probabilidades possiveis para as
	 * variaveis dependendo dos pais.
	 * 
	 * @return TTabPot - Tabela com as probabilidades(<code> TTabPo<code>)
	 * 
	 * @deprecated use {@link #getProbabilityFunction()} instead.
	 */
	public PotentialTable getProbabilidades() {
		return this.getProbabilityFunction();
	}

	/**
	 * @return int - Number of de predecessors
	 * 
	 * @deprecated use {@link #getPredecessors()} and {@link List#size()} instead.
	 */
	public int getTamanhoPredecessores() {
		return predecessors.size();
	}
	

	/**
	 * @return int - Numero de pais de uma variavel
	 * 
	 * @deprecated use {@link #getParentsSize()} instead
	 */
	public int getTamanhoPais() {
		return getParentsSize();
	}
	
	/**
	 * @return number of parents
	 * @see #getParents()
	 */
	public int getParentsSize() {
		ArrayList<Node> parents = getParents();
		if (parents == null) {
			parents = new ArrayList<Node>();
			setParents(parents);
		}
		return parents.size();
	}

	/**
	 * Metodo que retorna o estado que esta em um determinado indice do vetor de
	 * estados.
	 * 
	 * @param indexo - Indice do estado no vetor de estados (<code>int<code>
	 * @return String - Nome do estado
	 * @see String
	 * 
	 * @deprecated use {@link #getStateAt(int)} instead.
	 */
	@Deprecated
	public String getEstado(int index) {
		return (String) states.get(index);
	}

	/**
	 * @return int - number of possible states of this node.
	 * 
	 * @deprecated use {@link #getStatesSize()} instead.
	 */
	@Deprecated
	public int getEstadoTamanho() {
		return states.size();
	}

	/**
	 * Metodo para adicionar um predecessor a variavel.
	 * 
	 * @param predecessor - Variavel que sera inserida no vetor de
	 *                    predecessores(<code>LearningNode<code>)
	 * 
	 * @deprecated use {@link #addPredecessor(LearningNode)} instead
	 */
	@Deprecated
	public void adicionaPredecessor(LearningNode predecessor) {
		predecessors.add(predecessor);
	}

	/**
	 * @param predecessor : node to be added to {@link #getPredecessors()}
	 */
	public void addPredecessor(LearningNode predecessor) {
		predecessors.add(predecessor);
	}

	/**
	 * Metodo para adicionar um estado a variavel.
	 * 
	 * @param predecessor - Estado que sera inserido no vetor de
	 *                    estados(<code>String<code>)
	 * 
	 * @deprecated use {@link #appendState(String)} instead.
	 */
	public void adicionaEstado(String estado) {
		states.add(estado);
	}
	
	/**
	 * Appends a state without updating probability tables
	 */
	@Override
	public void appendState(String state) {
		states.add(state);
	}

	/**
	 * @param name - name of an ancestor to search (<code>String<code>)
	 * @return String - name of an ancestor if found, or an empty string if not
	 *         found.
	 * 
	 * @deprecated use {@link #getAncestorByName(String)} instead
	 */
	@Deprecated
	public String getPai(String name) {
		for (int i = 0; i < parents.size(); i++) {
			LearningNode variavelAux = (LearningNode) parents.get(i);
			if (variavelAux.getName().equals(name)) {
				return name;
			}
			if ((variavelAux.getPai(name).equals(name))) {
				return name;
			}
		}
		return "";
	}
	
	/**
	 * Recursively searches for an ancestor by name.
	 * 
	 * @param name - Name of a node
	 * @return an ancestor ({@link LearningNode}) if found. Null otherwise.
	 */
	public INode getAncestorByName(String name) {
		for (INode parent : getParentNodes()) {
			if (!(parent instanceof LearningNode)) {
				// only consider learning nodes
				continue;
			}
			
			if (parent.getName().equals(name)) {
				return parent;
			}
			
			// recursive call
			INode ancestor = ((LearningNode)parent).getAncestorByName(name);
			if ((ancestor != null) && (ancestor instanceof LearningNode)) {
				return ancestor;
			}
		}
		return null;
	}

	/**
	 * M�todo para adicionar um pai � vari�vel.
	 * 
	 * @param pai - Vari�vel que ser� inserida no vetor de
	 *            pais(<code>LearningNode<code>)
	 * @see List
	 */
	public void adicionaPai(LearningNode pai) {
		parents.add(pai);
	}

	/**
	 * Method indicating state existence for this node.
	 * 
	 * @param nomeEstado - Name of the state to look for (<code>String<code>)
	 * @return boolean - true if exists. False otherwise.
	 * @see List
	 */
	public boolean existeEstado(String nomeEstado) {
		int tamanho = states.size();
		for (int tamanhoEstado = 0; tamanhoEstado < tamanho; tamanhoEstado++) {
			if (states.get(tamanhoEstado).equals(nomeEstado)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * M�todo que retorna a posi��o de um estado no vetor de estados.
	 * 
	 * @param nomeEstado - Nome do estado que esta sendo procurado
	 *                   (<code>String<code>)
	 * @return int - Posi��o do estado
	 */
	public int getEstadoPosicao(String nomeEstado) {
		int tamanho = states.size();
		for (int tamanhoEstado = 0; tamanhoEstado < tamanho; tamanhoEstado++) {
			if (states.get(tamanhoEstado).equals(nomeEstado)) {
				return tamanhoEstado;
			}
		}
		return 0;
	}

	public void setParticipa(boolean estado) {
		participates = estado;
	}

	public boolean getParticipa() {
		return participates;
	}

	/**
	 * @param parents - list of parents to set.
	 * @see #clone()
	 * 
	 * @deprecated use {@link #setParents(ArrayList)} or {@link #setParentNodes(List)} instead
	 */
	private void setPais(Object parents) {
		this.setParents((ArrayList<Node>) parents);
	}

	/**
	 * Metodo para colocar uma lista de estados na variavel. Serve para o metodo
	 * clone.
	 * 
	 * @param states - Lista de states(<code>Object<code>)
	 * @see #clone()
	 * 
	 * @deprecated use {@link #setStates(List)} instead
	 */
	@Deprecated
	private void setEstados(List<String> states) {
		this.setStates(states);
	}

	/**
	 * @param predecessores - potential parents of this node
	 * @see #clone()
	 * @see #getPredecessors()
	 * @deprecated use {@link #setPredecessors(List)} instead
	 */
	@Deprecated
	private void setPredecessores(Object predecessores) {
		setPredecessors((List<Node>) predecessores);
	}
	/**
	 * @param predecessores - potential parents of this node
	 * @see #clone()
	 * @see #getPredecessors()
	 */
	public void setPredecessors(List<Node> predecessores) {
		this.predecessors = predecessores;
	}
}