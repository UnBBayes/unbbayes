package unbbayes.prs.mebn;

import java.util.Arrays;
import java.util.Vector;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;

/**
 * 
 * This class work as a pointer to the resident node, setting the correspondent
 * arguments into the input node.
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 *
 */

public class ResidentNodePointer {

	private ResidentNode residentNode;

	/*
	 * This vector contains the ordinary variables of the input nodes. The vector
	 * should have a correspondence with the arguments of the resident node: -> the
	 * element of index i of the input node vector should be of the same type of the
	 * element of the index i in the resident node vector -> the input node argument
	 * vector have the same size of the argument vector of the resident node
	 */

	private OrdinaryVariable ordinaryVariableList[];
	private Type typesOfOrdinaryVariableList[];

	private int numberArguments;

	private Node node;

	/**
	 * 
	 * Nota: o numero de argumentos do no residente bem como o tipo de cada
	 * argumento indice i n�o pode ser alterado. Caso o seja, outro objeto dever�
	 * ser criado para estar de acordo com a nova configura��o.
	 * 
	 * @param _residentNode
	 * 
	 */

	public ResidentNodePointer(ResidentNode _residentNode, Node _node) {
		residentNode = _residentNode;
		node = _node;
		residentNode.addResidentNodePointer(this);

		numberArguments = residentNode.getOrdinaryVariableList().size();

		typesOfOrdinaryVariableList = new Type[numberArguments];
		ordinaryVariableList = new OrdinaryVariable[numberArguments];

		buildTypeOfOVList();
	}

	/** Takes this pointer out of the lists of its resident node and of the types of its arguments (#3580). */
	public void delete() {
		residentNode.removeResidentNodePointer(this);
		for (Type type : typesOfOrdinaryVariableList) {
			type.removeUserObject(this);
		}
	}

	/*
	 * Cria uma lista de variaveis ordinarias do mesmo tamanho que a lista presente
	 * no n� do qual este n� input � instancia. Atualiza a lista de tipos para
	 * permitir a checagem das entidades que o usuario utilizar para preencher os
	 * argumentos.
	 */

	private void buildTypeOfOVList() {

		int index = 0;
		for (OrdinaryVariable ov : residentNode.getOrdinaryVariableList()) {
			Type type = ov.getValueType();
			typesOfOrdinaryVariableList[index] = type;
			type.addUserObject(this);

			index++;
		}

	}

	/**
	 * Add an ordinary variable in the list of arguments of this input node.
	 * 
	 * @throws OVDontIsOfTypeExpected The type isn't equal to the type of argument
	 *                                expected in the node father of this input
	 *                                node.
	 */

	public void addOrdinaryVariable(OrdinaryVariable ov, int index) throws OVDontIsOfTypeExpected {

		// FIXME: This if should also verify if the OV is a subclass of the expected
		// class.
		// For now I will remove this condition to verify if the rest works as expected.
//		if(!typesOfOrdinaryVariableList[index].equals(ov.getValueType())){
//			throw new OVDontIsOfTypeExpected(typesOfOrdinaryVariableList[index].toString()); 
//		}
//		else{
		ordinaryVariableList[index] = ov;
		ov.addIsArgumentOfList(this);
//		}

	}

	/**
	 * Remove the ordinary variable present in the index choice. The position of
	 * this ordinary variable will be fill with null
	 * 
	 * @param index
	 */

	public void removeOrdinaryVariable(int index) {

		if (ordinaryVariableList[index] != null) {
			ordinaryVariableList[index].removeIsArgumentOfList(this);
		}

		ordinaryVariableList[index] = null;

	}

	/**
	 * Return the index of a ordinary variable
	 * 
	 * @param ov
	 * @return indice or -1 if the ov don't is an argument.
	 */
	public int getOrdinaryVariableIndex(OrdinaryVariable ov) {

		int result = -1;

		for (int i = 0; i < ordinaryVariableList.length; i++) {
			if (ordinaryVariableList[i].equals(ov)) {
				result = i;
				break;
			}
		}

		return result;

	}

	/**
	 * Return the ordinary variable at the resident node that corresponds to the
	 * ordinary variable at the input node
	 * 
	 * @param inputNodeOV
	 */
	public OrdinaryVariable getCorrespondentOrdinaryVariable(OrdinaryVariable inputNodeOV) {

		int index;

		index = getOrdinaryVariableIndex(inputNodeOV);

		return this.residentNode.getOrdinaryVariableByIndex(index);

	}

	/**
	 * Remove from the list of arguments all the references for the ordinary
	 * variable.
	 */

	public void removeOrdinaryVariable(OrdinaryVariable ov) {

		for (int i = 0; i < ordinaryVariableList.length; i++) {
			if (ordinaryVariableList[i] != null) {
				if (ordinaryVariableList[i].equals(ov)) {
					ordinaryVariableList[i] = null;
				}
			}
		}

		if (node instanceof InputNode) {
			((InputNode) node).updateLabel();
		} else {
			if (node instanceof ContextNode) {
				((ContextNode) node).updateLabel();
			}
		}

	}

	/**
	 * Takes out one position, because the resident node has lost its argument there. The arguments after it move up, so each
	 * one still stands where the resident node expects it. An input node gets its new label; a formula's context node doesn't,
	 * because the pointer may only know a part of the formula.
	 *
	 * @param index from 0; a position that this pointer doesn't have is ignored
	 */
	void removeArgument(int index) {
		if (index < 0 || index >= numberArguments) {
			return;
		}
		OrdinaryVariable removed = ordinaryVariableList[index];
		typesOfOrdinaryVariableList[index].removeUserObject(this);
		numberArguments--;
		OrdinaryVariable[] variables = new OrdinaryVariable[numberArguments];
		Type[] types = new Type[numberArguments];
		boolean stillUsed = false;
		for (int i = 0; i < numberArguments; i++) {
			int old = i < index ? i : i + 1;
			variables[i] = ordinaryVariableList[old];
			types[i] = typesOfOrdinaryVariableList[old];
			stillUsed |= variables[i] == removed;
		}
		ordinaryVariableList = variables;
		typesOfOrdinaryVariableList = types;
		if (removed != null && !stillUsed) {
			removed.removeIsArgumentOfList(this);
		}
		if (node instanceof InputNode) {
			((InputNode) node).updateLabel();
		}
	}

	/**
	 * Adds an empty position at the end, because the resident node has a new argument there. The others stay. An input node gets
	 * its new label; see {@link #removeArgument(int)} for a formula.
	 *
	 * @param type of the new argument
	 */
	void addArgument(Type type) {
		ordinaryVariableList = Arrays.copyOf(ordinaryVariableList, numberArguments + 1);
		typesOfOrdinaryVariableList = Arrays.copyOf(typesOfOrdinaryVariableList, numberArguments + 1);
		typesOfOrdinaryVariableList[numberArguments] = type;
		type.addUserObject(this);
		numberArguments++;
		if (node instanceof InputNode) {
			((InputNode) node).updateLabel();
		}
	}

	/**
	 * Follows the resident node, whose argument went to another place. An input node gets its new label; see
	 * {@link #removeArgument(int)} for a formula.
	 */
	void moveArgument(int from, int to) {
		if (Math.max(from, to) >= numberArguments) {
			return;
		}
		ResidentNode.moveWithin(Arrays.asList(ordinaryVariableList), from, to);
		ResidentNode.moveWithin(Arrays.asList(typesOfOrdinaryVariableList), from, to);
		if (node instanceof InputNode) {
			((InputNode) node).updateLabel();
		}
	}

	/**
	 * The node that is meant. A node can be cut and pasted back, or deleted and made again, while a formula still holds the one that
	 * is gone: then it is the model's node of that name, as when two nodes with one name were equal (#37). After an Undo that brings
	 * the old node back, it is that one again.
	 * 
	 * @return the node that the pointer was made with, or the one that has its name now if the model no longer has it
	 */
	public ResidentNode getResidentNode() {
		MFrag mfrag = residentNode == null ? null : residentNode.getMFrag();
		if (mfrag == null) {
			return residentNode;
		}
		MultiEntityBayesianNetwork mebn = mfrag.getMultiEntityBayesianNetwork();
		if (mebn.getDomainMFragList().contains(mfrag) && mfrag.getResidentNodeList().contains(residentNode)) {
			return residentNode;
		}
		ResidentNode now = mebn.getDomainResidentNode(residentNode.getName());
		return now == null ? residentNode : now;
	}

	public int getNumberArguments() {
		return numberArguments;
	}

	public Vector<OrdinaryVariable> getOrdinaryVariableList() {
		Vector<OrdinaryVariable> vetor = new Vector<OrdinaryVariable>();

		for (int i = 0; i < ordinaryVariableList.length; i++) {
			vetor.add(i, ordinaryVariableList[i]);
		}

		return vetor;
	}

	public OrdinaryVariable[] getOrdinaryVariableArray() {

		return this.ordinaryVariableList;

	}

	public Type getTypeOfArgument(int index) {
		return typesOfOrdinaryVariableList[index];
	}

	public OrdinaryVariable getArgument(int index) {
		return ordinaryVariableList[index];
	}

	public Vector<Type> getTypesOfOrdinaryVariableList() {

		Vector<Type> vetor = new Vector<Type>();

		for (int i = 0; i < typesOfOrdinaryVariableList.length; i++) {
			vetor.add(i, typesOfOrdinaryVariableList[i]);
		}

		return vetor;
	}

	public void setResidentNode(ResidentNode residentNode) {
		this.residentNode = residentNode;
	}

	@Override
	public String toString() {
		Node owner = getOwnerNode();
		return (owner != null) ? owner.toString() : super.toString();
	}

	/**
	 * @return the node who is using the pointer. While {@link #getResidentNode()}
	 *         is the node this pointer is pointing to, {@link #getOwnerNode()} is
	 *         the node this pointer is originating from.
	 */
	public Node getOwnerNode() {
		return node;
	}

	/**
	 * @param node : the node who is using the pointer. While
	 *             {@link #getResidentNode()} is the node this pointer is pointing
	 *             to, {@link #getOwnerNode()} is the node this pointer is
	 *             originating from.
	 */
	protected void setOwnerNode(Node node) {
		this.node = node;
	}

}
