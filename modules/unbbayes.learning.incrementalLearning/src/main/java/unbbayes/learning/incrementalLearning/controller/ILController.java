/*
 *  UnBBayes
 *  Copyright (C) 2002, 2008 Universidade de Brasilia - http://www.unb.br
 *
 *  This file is part of UnBBayes.
 *
 *  UnBBayes is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  UnBBayes is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with UnBBayes.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package unbbayes.learning.incrementalLearning.controller;

import java.util.ArrayList;
import java.util.List;

import unbbayes.learning.incrementalLearning.util.ILToolkit;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;

/**
 * 
 * 
 * @author Danilo Custódio da Silva
 */
public class ILController extends ILToolkit {
    
    private ProbabilisticNetwork pn;

    private List<Object>  ssList = new ArrayList<Object> ();
    
    private ArrayList<Node> variables;

    //ConstructionController constructionController;

    /**
     * Revises the structure of {@code pn} with a new data set.
     * <p>
     * The data set is the one read by {@code ConstructionController}: one row per case, one
     * column per variable (column = {@link LearningNode#getPos()}), with {@code -1} for a
     * missing value. The frontier statistics in {@code ssList} are updated in place with the
     * counts of the new data, so they can be saved for the next update.
     *
     * @param pn the network to revise (changed in place)
     * @param ssList the frontier set of sufficient statistics from the previous update
     *        (an empty list for the first update)
     * @param variables the {@link LearningNode}s of the data set, one per node of {@code pn}
     * @param dataBase the new cases, {@code dataBase[case][variable position]} = state index
     * @param vector repetition count of each row when {@code compacted}, else ignored
     * @param caseNumber number of rows of {@code dataBase} to use
     * @param compacted whether each row of {@code dataBase} stands for {@code vector[row]} cases
     */
    public ILController(ProbabilisticNetwork pn, List<Object> ssList, ArrayList<Node> variables,
    		int[][] dataBase, int[] vector, long caseNumber, boolean compacted) {
    	if (dataBase == null) {
    		throw new IllegalArgumentException("The new data set is required for incremental learning");
    	}
    	if (compacted && vector == null) {
    		throw new IllegalArgumentException("A compacted data set needs the repetition vector");
    	}
    	if (caseNumber > dataBase.length) {
    		throw new IllegalArgumentException("caseNumber (" + caseNumber
    				+ ") is larger than the number of rows (" + dataBase.length + ")");
    	}
    	this.pn = pn;
    	this.ssList = (ssList == null) ? new ArrayList<Object>() : ssList;
    	this.variables = variables;
    	// fields inherited from LearningToolkit, read by getFrequencies and g
    	this.dataBase = dataBase;
    	this.vector = vector;
    	this.caseNumber = caseNumber;
    	this.compacted = compacted;
        chooseBetterNet();
    }

    /**
     * @deprecated this constructor does not receive the new data set, so every count is zero
     * and the structure never changes (LEARN-01, issue #359). Use
     * {@link #ILController(ProbabilisticNetwork, List, ArrayList, int[][], int[], long, boolean)}.
     */
    @Deprecated
    public ILController(ProbabilisticNetwork pn,List<Object> ssList, ArrayList<Node> variables) {
    	this(pn, ssList, variables, new int[0][0], null, 0, false);
    }

    /**
     * @return the frontier set of sufficient statistics, updated with the new data. This is the
     * list to save for the next update.
     */
    public List<Object> getFrontierSet() {
    	return ssList;
    }
    
    /**
     * @return
     */
    public ArrayList<Node> getListaVariaveis() {
    	ArrayList<Node> listaVariaveis = new ArrayList<Node>();
        for(int i = 0; i< pn.getNodeCount(); i++){
            listaVariaveis.add(getTVariavel(pn.getNodeAt(i),true));
        }
        return listaVariaveis;
    }

    private void getFrontier() {
        ssList.removeAll(ssList);
        Node node;
        for (int i = 0; i < pn.getNodeCount(); i++) {
            node = pn.getNodeAt(i);
            makeNodeFrontier(node);
        }
    }

    private void makeNodeFrontier(Node node) {
        List<Object[]> lista = new ArrayList<Object[]>();
        makeNullFrontier(node, lista);
        makeAddFrontier(node, lista);   
        makeRemoveFrontier(node, lista); 
        ssList.add(lista);
    }

    private void makeNullFrontier(Node node, List<Object[]> lista) {
        Object[] frontier = new Object[3];
        frontier[0] = node.getName();
        frontier[1] = makeAddParentsStructure(node, null);
        frontier[2] = makeAddNijksStructure(node, null);        
        lista.add(frontier);
    }

    private void makeAddFrontier(Node node, List<Object[]> lista) {
        for (int i = 0; i < pn.getNodeCount(); i++) {
            if (!node.getDescription().equals(pn.getNodeAt(i).getDescription())
                    && !isParent(node, pn.getNodeAt(i)) && !isDescendent(node,pn.getNodeAt(i)) ){
                Object[] frontier = new Object[3];
                frontier[0] = node.getName();
                frontier[1] = makeAddParentsStructure(node, pn.getNodeAt(i));
                frontier[2] = makeAddNijksStructure(node, pn.getNodeAt(i));
                lista.add(frontier);
            }
        }
    }

    private void makeRemoveFrontier(Node node, List<Object[]> lista) {
        for (int i = 0; i < pn.getNodeCount(); i++) {
            if (isParent(node, pn.getNodeAt(i))) {
                Object[] frontier = new Object[3];
                frontier[0] = node.getName();
                frontier[1] = makeRemoveParentsStructure(node, pn.getNodeAt(i));
                frontier[2] = makeRemoveNijksStructure(node, pn.getNodeAt(i));
                lista.add(frontier);
            }
        }
    }

    private List<String> makeRemoveParentsStructure(Node node, Node lastParent) {
        List<String> parentsName = new ArrayList<String>();
        for (int i = 0; i < node.getParents().size(); i++) {
            String parentName = ((Node) node.getParents().get(i))
                    .getDescription();
            if (!parentName.equals(lastParent.getDescription())) {
                parentsName.add(parentName);
            }
        }
        return parentsName;
    }

    private int[][] makeRemoveNijksStructure(Node node, Node lastParent) {
        LearningNode v = getTVariavel(node, true);
        ArrayList<Node> parents = v.getPais();
        for (int i = 0; i < parents.size(); i++) {
            Node parent = (Node) node.getParents().get(i);
            if (parent.getDescription().equals(lastParent.getDescription())) {
                // the learning variable of that name: lastParent is the network's node, another object
                parents.remove(getTVariavel(lastParent, false));
                break;
            }
        }
        int[][] nijk = toIntArray(getFrequencies(v, parents));
        parents.add(getTVariavel(lastParent,true));
        return nijk;
    }

    private List<String> makeAddParentsStructure(Node node, Node lastParent) {
        List<String> parentsName = new ArrayList<String>();
        for (int i = 0; i < node.getParents().size(); i++) {
            String parentName = ((Node) node.getParents().get(i))
                    .getDescription();
            parentsName.add(parentName);
        }
        if (lastParent != null) {
            parentsName.add(lastParent.getDescription());
        }
        return parentsName;
    }

    private int[][] makeAddNijksStructure(Node node, Node lastParent) {
        LearningNode v = getTVariavel(node, true);
        ArrayList<Node> parents = v.getPais();
        if (lastParent != null) {
            parents.add(getTVariavel(lastParent, true));
        }
        int[][] nijk = toIntArray(getFrequencies(v, parents));
        if (lastParent != null) {
            parents.remove(parents.size() - 1);
        }
        return nijk;
    }

    private LearningNode getTVariavel(Node node, boolean pais) {
        for (int i = 0; i < variables.size(); i++) {
            LearningNode v = (LearningNode) variables.get(i);
            if (v.getName().equals(node.getName())) {
            	ArrayList<Node> listaPais = node.getParents();
                ArrayList<Node> listaPaisAtual = new ArrayList<Node>();
                for (int j = 0; j < node.getParents().size() && pais; j++) {
                    listaPaisAtual.add(getTVariavel(node.getParents().get(j), false));
                }
                if(listaPaisAtual.size() > 0 ){
                    v.setParents(listaPaisAtual);
                }
                return v;
            }
        }
        return null;
    }

    /*
     * Nome do nó Pais do nó Estatisticas suficientes guardadas0
     */
    private void chooseBetterNet() {
        findBestFrontier();        
        getFrontier();
    }

    /**
     *  
     */
    private void findBestFrontier() {
        float betterValue = Float.MIN_VALUE;
        Object[] frontierObject = null;
        Object[] betterFrontier = null;
        double g = -Double.MAX_VALUE;
        Node node;                
        for (int i = 0; i < ssList.size(); i++) {
            List lista = (List)ssList.get(i);
            for(int j = 0; j < lista.size(); j++){                
                frontierObject = (Object[]) lista.get(j);
                node = getNode((String) frontierObject[0]);
                if(j == 0){
                    if(isEquivalente(frontierObject, node)){
                        Debug.println(ILController.class, "Equivalente - > " + frontierObject[0]);
                        break;
                    }else{
                        Debug.println(ILController.class, "Não Equivalente - > " + frontierObject[0]);
                    }
                    g = g(getTVariavel(node,true), getParents(node,
                            (ArrayList) frontierObject[1]), (int[][]) frontierObject[2]);
                }else{
                    // a family chosen earlier in this update may have made one of these parents a
                    // descendant of node: taking it would close a directed cycle (#543)
                    if (createsCycle(node, (ArrayList) frontierObject[1])) {
                        continue;
                    }
                    double gAux = g(getTVariavel(node,true), getParents(node,
                            (ArrayList) frontierObject[1]), (int[][]) frontierObject[2]);
                    if (gAux > g) {
                        betterFrontier = frontierObject;
                        g = gAux;
                    }                    
                }                
            }
            makeBetterNetwork(betterFrontier);            
            betterFrontier = null;
        }
    }
    
    /**
     * Whether giving {@code node} these parents would close a directed cycle: one of them is
     * {@code node} itself or one of its descendants in the network as revised so far (#543).
     *
     * @param node a node of the network
     * @param parentNames the names of the family's parents, as stored in a frontier
     * @return true if the family is not allowed
     */
    private boolean createsCycle(Node node, List<?> parentNames) {
        for (Object name : parentNames) {
            Node parent = getNode((String) name);
            if (parent != null && (parent == node || isDescendent(node, parent))) {
                return true;
            }
        }
        return false;
    }

    private boolean isEquivalente(Object[] fronteira, Node node){
        int[][] novo = toIntArray(getFrequencies(getTVariavel(node,true), getParents(node,(ArrayList) fronteira[1])));
        int[][] velho = (int[][]) fronteira[2];
        int numeroCelulas = 0;
        double valorQuiQuadrado = 0.0d;
        double numeroCasos = (double)getTotalCases(novo);
        double fator = numeroCasos/(double)getTotalCases(velho);
        Debug.println(ILController.class, "Numero de caso = " + numeroCasos);
        Debug.println(ILController.class, "Numero de caso Antigo = " + getTotalCases(velho));
        Debug.println(ILController.class, "Nó " + node.getName());        
        double intervalosNovos[] = null;
        double intervalosAntigos[] = null;
        double maiorDiferenca = Double.MIN_VALUE;
        
        for(int i = 0; i < velho.length; i++){            
            if(i == 0){
                numeroCelulas = velho.length*velho[i].length;
                intervalosNovos = new double[numeroCelulas];
                intervalosAntigos = new double[numeroCelulas];
            }            
            for(int j = 0; j < velho[i].length && velho[i][j] > 0; j++){
                int indice = (i*velho[i].length)+j;
                if(i >= novo.length){                                        
                    intervalosNovos[indice] = 0;
                    intervalosAntigos[indice] = (double)velho[i][j]*fator/(double)numeroCasos;
                }else{                    
                    if(j >= novo[i].length){
                        intervalosNovos[indice] = 0;
                        intervalosAntigos[indice] = (double)velho[i][j]*fator/(double)numeroCasos;                        
                    }else{
                        intervalosNovos[indice] = (double)novo[i][j]/(double)numeroCasos;
                        intervalosAntigos[indice] = (double)velho[i][j]*fator/(double)numeroCasos;                        
                    }
                }
                if(i != 0  || j != 0){
                    intervalosNovos[indice] += intervalosNovos[indice-1];                    
                    intervalosAntigos[indice] += intervalosAntigos[indice-1];
                }
                if(Math.abs(intervalosNovos[indice] - intervalosAntigos[indice]) > maiorDiferenca){
                    maiorDiferenca = Math.abs(intervalosNovos[indice] - intervalosAntigos[indice]);
                }
            }
        }
        double tabela = 1.92/Math.sqrt(numeroCasos);
        Debug.println(ILController.class, "Numero de caso = " + numeroCasos);
        Debug.println(ILController.class, "Valor da tabela = " + tabela);
        Debug.println(ILController.class, "Valor da maior diferenca = " + maiorDiferenca);
        if(maiorDiferenca < tabela){
            return true;
        }
        /* QUI QUADRADO
        for(int i = 0; i < velho.length; i++){            
            if(i == 0){
                numeroCelulas = velho.length*velho[i].length;
            }            
            for(int j = 0; j < velho[i].length; j++){
                if(velho[i][j] == 0){
                    continue;
                }
                if(i >= novo.length){
                    valorQuiQuadrado +=  Math.pow(Math.abs((double)(0 - velho[i][j]*fator )),2)/(double)velho[i][j]*fator ;
                    //Debug.println(ILController.class, "0 - " + velho[i][j] );
                }else{                    
                    if(j >= novo[i].length){
                        valorQuiQuadrado +=  Math.pow(Math.abs((double)(0 - velho[i][j]*fator )),2)/(double)velho[i][j]*fator ;
                        //Debug.println(ILController.class, "0 - " + velho[i][j] );
                    }else{
                        valorQuiQuadrado +=  Math.pow(Math.abs((double)(novo[i][j]- velho[i][j]*fator )),2)/(double)velho[i][j]*fator ;
                        //Debug.println(ILController.class, novo[i][j] + " - " + velho[i][j]*fator +"---" + velho[i][j]);
                    }
                }                 
            }
            Debug.println(ILController.class, "Valor Qui quadrado = " + valorQuiQuadrado);
        }
        double confianca = ChiSquareTable.getArea(numeroCelulas - 1,0.05);
        Debug.println(ILController.class, "Confianca = " + confianca + "Valor Qui quadrado = " + valorQuiQuadrado);        
        if(confianca > valorQuiQuadrado){
            return true;
        }*/
        return false;
    }
    
    private double calcularConfianca(double nivelConfianca,int grausLiberdade){
        double confianca = (1/(Math.pow(2,(double)grausLiberdade/2)* fat((grausLiberdade/2)-1)))*Math.pow(nivelConfianca,(grausLiberdade/2)-1)*Math.exp(-nivelConfianca/2);
        return confianca;
    }
    
    private double fat(int n){
        if( n <= 100){
            return fatorial(n);       	
        } else{
        	   return stirling(n);       	       	
        }	   	
    }
    
    private double fatorial(int n){
        double f = 1;
        for(int i = 1 ; i <= n ; i++){
        	   f *= i;       	
        }   	
        return f;
    }
    
    private double stirling(int n){
        return Math.sqrt(2*Math.PI*n)*Math.pow(n,n)*Math.exp(-n);
    }

    private ArrayList<Node> getParents(Node node, ArrayList parents) {
    	ArrayList<Node> parentsAux = new ArrayList<Node>();
        LearningNode v = getTVariavel(node,true);
        for (int i = 0; i < parents.size(); i++) {
            String parent = (String) parents.get(i);
            for (int j = 0; j < pn.getNodeCount(); j++) {
                if (pn.getNodeAt(j).getName().equals(parent)) {
                    parentsAux.add(getTVariavel(pn.getNodeAt(j),true));
                    break;
                }
            }
        }
        return parentsAux;
    }

    private Node getNode(String nodeName) {
        for (int i = 0; i < pn.getNodeCount(); i++) {
            if (pn.getNodeAt(i).getDescription().equals(nodeName)) {
                return pn.getNodeAt(i);
            }
        }
        return null;

    }

    private void makeBetterNetwork(Object[] betterNet) {
        if (betterNet != null) {
            Debug.println(ILController.class, "Mudou Familia do Nó " + betterNet[0]);
            Node node = getNode((String) betterNet[0]);            
            ArrayList<Node> parents = getParents(node, (ArrayList) betterNet[1]);
            // getParents gives the learning nodes; link the network's own nodes of the same names
            ArrayList<Node> newParents = new ArrayList<Node>();
            for (Node parent : parents) {
                newParents.add(pn.getNode(parent.getName()));
            }
            // keep the parents' child lists in step, so isDescendent sees the new arcs (#543)
            for (Node oldParent : node.getParents()) {
                oldParent.getChildren().remove(node);
            }
            node.getParents().clear();
            node.getParents().addAll(newParents);
            for (Node parent : newParents) {
                if (!parent.getChildren().contains(node)) {
                    parent.getChildren().add(node);
                }
            }
            //hillClibing(betterNet);
        }
    }

    private void hillClibing(Object[] frontierObject) {
        Node node = getNode((String) frontierObject[0]);
        Node pai = null;
        int[][] news = null;
        double g = g(getTVariavel(node, true), getParents(node,
                (ArrayList) frontierObject[1]),
                (int[][]) frontierObject[2]);
        for (int i = 0; i < pn.getNodeCount(); i++) {
            if (!pn.getNodeAt(i).getName().equals(node.getName())) {
                Node nodeAux = pn.getNodeAt(i);                
                /* Verifica se é pai */
                if (!isParent(node, nodeAux) && !isDescendent(node,nodeAux)) {
                    /* Verifica se há uma melhora na pontuacao para aquele nó */
                    node.getParents().add(nodeAux);
                    /* Atualiza pais da fronteira */
                    ((ArrayList) frontierObject[1]).add(nodeAux.getName());
                    /* Novas estatisticas suficientes */
                    int[][] aux = factoreJ(frontierObject);                    
                    double gAux = g(getTVariavel(node,true), getParents(node,
                            (ArrayList) frontierObject[1]), aux);
                    if (gAux > g) {
                        pai = nodeAux;
                        news = aux;
                        g = gAux;
                    }
                    node.getParents().remove(node.getParents().size() - 1);
                    ((ArrayList) frontierObject[1])
                            .remove(((ArrayList) frontierObject[1]).size() - 1);
                }
            }
        }
        if (pai != null) {
            node.getParents().add(pai);
            ((ArrayList) frontierObject[1]).add(node.getName());
            frontierObject[2] = news;
            //hillClibing(frontierObject);
        }
        return;
    }
    
    private boolean isDescendent(Node node, Node nodeTest){
    	ArrayList<Node> filhos = node.getChildren();
        for(int i = 0; i < filhos.size(); i++){
            if(filhos.get(i).getName().equalsIgnoreCase(nodeTest.getName()) || isDescendent(filhos.get(i),nodeTest)){
                return true;
            }
        }
        return false;
    }
    

    private int[][] factoreJ(Object[] frontierObject) {
        ArrayList parents = (ArrayList) frontierObject[1];
        int[][] matrix = (int[][]) frontierObject[2];
        int[][] cloneMatrix = new int[matrix.length][matrix[0].length];
        for (int i = 0; i < matrix.length; i++) {
            for (int j = 0; j < matrix[i].length; j++) {
                cloneMatrix[i][j] = matrix[i][j];
            }
        }
        /* Pega o ultimo pai */
        Node node = getNode((String) parents.get(parents.size() - 1));
        /* Cria um vetor com as instancias do novo pai */
        int[][] old = new int[matrix.length][matrix[0].length
                * node.getStatesSize()];
        long jota = 0;
        for (int i = 0; i < ssList.size(); i++) {
            Object[] fronteira = (Object[]) ssList.get(i);
            long[] marginalVector = makeMarginal((int[][]) fronteira[2]);
            /*
             * Encontrou-se um nó com a distribuição marginal da variável
             * escolhida
             */
            if (fronteira[0].equals(parents.get(parents.size() - 1))) {
                long totalCases = getTotalCases((int[][]) fronteira[2]);
                long caseNumber = totalCases;
                for (int j = 0; j < totalCases; j++) {
                    double[] marginal = getMarginal(marginalVector, caseNumber);
                    int estado = getEstado(marginal);
                    marginalVector[estado]--;
                    double[] distribution = makeDistribution(cloneMatrix,
                            caseNumber);
                    int acumulado = getEstado(distribution);
                    jota = acumulado * node.getStatesSize() + estado;
                    old[(int) jota / old[0].length][(int) jota % old[0].length]++;
                    cloneMatrix[(int) acumulado / cloneMatrix[0].length][(int) acumulado
                            % cloneMatrix[0].length]--;
                    caseNumber--;
                }
                break;
            }
        }
        return old;
    }

    private long[] makeMarginal(int[][] matrix) {
        long[] marginalVector = new long[matrix.length];
        for (int i = 0; i < matrix.length; i++) {
            for (int j = 0; j < matrix[i].length; j++) {
                marginalVector[i] += matrix[i][j];
            }
        }
        return marginalVector;
    }

    private double[] makeDistribution(int[][] matrix, long totalCases) {
        if (matrix.length > 0) {
            int k = 0;
            double[] distribution = new double[matrix.length * matrix[0].length];
            for (int i = 0; i < matrix.length; i++) {
                for (int j = 0; j < matrix[i].length; j++, k++) {
                    distribution[k] = (double)matrix[i][j] / (double)totalCases;
                }
            }
            return distribution;
        } else {
            return null;
        }        
    }

    private long getTotalCases(int[][] array) {
        long totalCases = 0;
        for (int i = 0; i < array.length; i++) {
            for (int j = 0; j < array[i].length; j++) {
                totalCases += array[i][j];
            }
        }
        return totalCases;
    }

    /**
     * Pega a distribuição marginal associada ao array. O tamanho do vetor é
     * igual ao número de linhas do array.
     * 
     * @param array
     * @return
     */
    private double[] getMarginal(long[] array, long totalCases) {
        double[] marginais = new double[array.length];
        for (int i = 0; i < array.length; i++) {
            marginais[i] = (double)array[i] / (double)totalCases;
        }
        return marginais;
    }

    private int getEstado(double[] coluna) {
        double[][] faixa;
        double numero = Math.random();
        faixa = criarFaixasIntervalo(coluna);
        for (int i = 0; i < faixa.length; i++) {
            if (i == 0) {
                if (numero <= faixa[i][1] || faixa[i][1] == 0.0) {
                    return i;
                }
                continue;
            } else {
                if (numero <= faixa[i][1] && numero > faixa[i][0]) {
                    return i;
                }
            }
        }
        return -1;
    }

    private double[][] criarFaixasIntervalo(double[] coluna) {
        double[][] faixa = new double[coluna.length][2];
        double atual = 0.0d;
        for (int i = 0; i < coluna.length; i++) {
            faixa[i][0] = atual;
            faixa[i][1] = coluna[i] + atual;
            atual = faixa[i][1];
        }
        return faixa;
    }

    private boolean isParent(Node node, Node nodeAux) {
        int numberParents = node.getParents().size();
        for (int i = 0; i < numberParents; i++) {
            Node parentNode = (Node) node.getParents().get(i);
            if (parentNode.getDescription().equals(nodeAux.getDescription())) {
                return true;
            }
        }
        return false;
    }

    private void paramRecalc() {
        for (int i = 0; i < pn.getNodeCount(); i++) {
            LearningNode node = getTVariavel(pn.getNodeAt(i),true);
            int[][] news = toIntArray(getFrequencies(node, node.getPais()));
            getProbability(news, node);
        }
    }    
}

/*
 * Os objetos vindos do arquivo de fronteira sao: Nome da variavel Nome dos pais
 * da variavel matriz de contadores
 * 
 * 
 * 
 * private Object[] getBetterFamilyPonctuation(TVariavel node){ Object[]
 * frontierObject = (Object[])ssList.get(0); double g = Double.MIN_VALUE;
 * Object[] betterFrontier;
 * while(node.getDescription().equals((String)frontierObject[0])){ double gAux =
 * g((TVariavel)node,getParents(node,(ArrayList)frontierObject[1]),(int[][])frontierObject[2]);
 * if(gAux > g){ betterFrontier = frontierObject; g = gAux; } frontierObject =
 * new Object[]{(Object[])ssList.get(0)}; } } return frontierObject; }
 * 
 * 
 * private Object[] getChangedNode(TVariavel node, int[][]nijk){ Object f[] =
 * new Object[2]; f[0] = getAddFrontier(node,nijk); f[1] =
 * getRemoveFrontier(node,nijk); Object[] o0 = (Object[])f[0]; Object[] o1 =
 * (Object[])f[1]; if(((Float)o0[1]).floatValue() >
 * ((Float)o1[1]).floatValue()){ return new Object[]{o0,new Byte((byte)1)}; }
 * return new Object[]{o1, new Byte((byte)0)}; }
 * 
 * private Object[] getAddFrontier(TVariavel node, int[][] nijk){ NodeList
 * parents = node.getParents(); float betterValue = Float.MIN_VALUE; float g =
 * 0.0f; TVariavel betterNode = null; for(int i = 0 ; i < pn.getNodeCount();
 * i++){ TVariavel iNode = (TVariavel)pn.getNodeAt(i);
 * if(iNode.getName().equals(node.getName()) || isParent(iNode,node)){
 * parents.add(iNode); g = (float)g((TVariavel)node,parents,nijk); } if(g >
 * betterValue){ betterValue = g; betterNode = iNode; } parents.remove(iNode); }
 * return new Object[]{betterNode,new Float(betterValue)}; }
 */

/*
 * private Object[] getRemoveFrontier(TVariavel node,int[][]nijk){ NodeList
 * parents = node.getParents(); int numberParents = parents.size(); float
 * betterValue = Float.MIN_VALUE; float g = 0.0f; TVariavel betterNode = null;
 * TVariavel iNode; for(int i = 0; i < numberParents; i++){ iNode =
 * (TVariavel)parents.remove(i); g = (float)g((TVariavel)node,parents,nijk);
 * if(g > betterValue){ betterValue = g; betterNode = iNode; }
 * parents.add(iNode); } return new Object[]{betterNode,new Float(betterValue)}; }
 * 
 * private Object getReverseFrontier(TVariavel node){ int numberParents =
 * node.getParents().size(); for(int i = 0; i < numberParents; i++){ } return
 * null; }
 * 
 * private void getNet(){ try{ String[] nets = new String[] { "net" };
 * JFileChooser chooser = new JFileChooser(".");
 * chooser.setMultiSelectionEnabled(false); chooser.addChoosableFileFilter( new
 * SimpleFileFilter(nets,"Carregar .net")); int option =
 * chooser.showOpenDialog(null); if (option == JFileChooser.APPROVE_OPTION) { if
 * (chooser.getSelectedFile() != null) { file = chooser.getSelectedFile(); pn =
 * io.load(file); } } }catch(LoadException le){ le.printStackTrace();
 * }catch(IOException ie){ ie.printStackTrace(); } }
 */

