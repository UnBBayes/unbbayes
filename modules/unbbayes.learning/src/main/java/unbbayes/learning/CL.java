
package unbbayes.learning;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.exception.InvalidParentException;

/**
 * TAN
 * @version 1.0
 * @author Gabriel Guimarï¿½es - aluno de IC 2005-2006
 * @author Marcelo Ladeira - Orientador
 * @author Patricia Marinho
 */
public class CL extends CBLToolkit{
	/**
	 * Variaveis do objeto CL
	 */
	public List<Node> variaveis;
	public int classe;					// index of user-chosen most important node
	public int caseNumber;				// can be understood as rows of dataBase
	public int raiz;					// most probable root node, excluding classe
	protected int[][] dataBase;			// data built from learning data file
    protected int[] vector;				// punctuation of each element
    protected boolean compacted;
    protected double [][] matrizinfo;	// matrix of conditional mutual informations
    public int[] arvore,ramo;
    public int[] enderecos;				// indexes of "variaveis", excluding classe. Last index is raiz.
    public int[] melhorarvore;
    public double melhorinfo;
    protected int notestado,posicao;
    protected int nvar;
    protected boolean houveciclo;
    public ArrayList ls;
	public ConstructionController controller;
	/**
	 * Construtor
	 */
	public CL(){
		
	}
	/*
	 * Prepara e faz tudo.
	 */
	public void preparar(List<Node> vetordevariaveis, int classei, int numerodecasos, int[] vetor,boolean comp,int[][]dados) {
		int i;
		//copiar os parametros
		nvar=vetordevariaveis.size();
		ramo=new int[nvar];
		this.variaveis=new ArrayList<Node>(nvar);
		for(i=0;i<nvar;i++)variaveis.add(vetordevariaveis.get(i));
		classe=classei;
		caseNumber=numerodecasos;
		this.vector=vetor;
		dataBase=dados;
		compacted=comp;
		
		prepara_memoria();
		detecta_arvore();
		desenharede();
		}
	/**
	 * log na base 2
	 * @param numero
	 * @return
	 */
	public double log2(double numero){
        return Math.log(numero)/Math.log(2);
    }
	/*
	 * Informaï¿½ï¿½o mutua da variavel xk para a xi
	 */	
//	public double mutualInformation(TVariavel xi,TVariavel xk){    	
//    	int nt = 0;
//    	int il = 0;    	
//    	int kl = 0;
//    	double im = 0;    	
//    	double pik = 0;
//        int ri = xi.getEstadoTamanho();
//        int rk = xk.getEstadoTamanho();
//        int nik[][] = new int[ri][rk];
//        int ni[] = new int[ri];
//        int nk[] = new int[rk];       
//        int f = 0;
//        double pi, pk;        
//        for(int ic = 0; ic < caseNumber; ic++){    		
//        	f  = compacted?vector[ic]:1;
//        	il = dataBase[ic][xi.getPos()];
//        	kl = dataBase[ic][xk.getPos()];        	        	
//        	nik[il][kl] += f;
//        	ni[il] += f;
//        	nk[kl] += f;    
//        	nt += f;    	
//        }        
//        for(il = 0 ; il < ri; il++){
//        	pi = (1+ni[il])/((double)ri+nt);
//        	for(kl = 0 ; kl < rk; kl++){
//        		pk = (1+nk[kl])/((double)rk+nt);
//        		pik = (1+nik[il][kl])/((double)(ri*rk)+nt);        			
//        		im += pik*(log2(pik) - log2(pi) - log2(pk));
//        	}        		
//        }                
//        return im;    	
//    }
	
	protected double conditionalMutualInformation(int v1, int v2, int classe){
    	
//		int qj = getQ(sep);
//		//this.classe = classe;
//		//int qj = classe;
//    	if(qj == 0 ){
//		  return mutualInformation((TVariavel)variaveis.get(v1),
//    		                        (TVariavel)variaveis.get(v2));    		
//    	} 
    	
    	int ri = ((LearningNode)variaveis.get(v1)).getEstadoTamanho();
    	int rk = ((LearningNode)variaveis.get(v2)).getEstadoTamanho();
    	int rj = ((LearningNode)variaveis.get(classe)).getEstadoTamanho();
    	double pjik;
    	double cpjik;
    	double im = 0.0;    	
    	int[] nj = new int[rj];
    	int[][][] njik = new int[rj][ri][rk];
    	int[][] nji = new int[rj][ri];    	
    	int[][] njk = new int[rj][rk];
    	double[][] pji = new double[rj][ri];
    	double[][] pjk = new double[rj][rk];
    	int j  = 0 ; 
    	int f; 
    	int il;
    	int kl;
    	int nt =0;  	
    	for(int id = 0 ; id < caseNumber; id ++){
    		f = compacted?vector[id]:1;
    		il = dataBase[id][v1];    		
    		kl = dataBase[id][v2];
    		j=dataBase[id][classe];
    		njik[j][il][kl] += f;
    		nji[j][il] += f;
    		njk[j][kl] += f;
    		nj[j] += f;
    		nt += f;    		
    	}
    	for(j = 0 ; j < rj; j++){
    		for(il = 0 ; il < ri; il++){
    			pji[j][il] = (1+nji[j][il])/(double)(ri+nj[j]);   			
    		}
    		for(kl = 0 ; kl < rk ; kl++){
    		    pjk[j][kl] = (1+njk[j][kl])/(double)(rk+nj[j]);   			   
    		}
    		for(il = 0; il < ri; il ++){
                for(kl = 0 ; kl < rk; kl++){
                    pjik =  (1+njik[j][il][kl])/(double)(ri*rk*rj+nt);
                    cpjik =  (1+njik[j][il][kl])/(double)(ri*rk+nj[j]);
                    im += pjik*(log2(cpjik) - log2(pji[j][il]) - log2(pjk[j][kl]));
                }
    		}                       		
    	}
    	nj = null;
    	njk = null;
    	nji = null;
    	njik = null;
    	pji = null;
    	pjk = null;    	
    	return im;
    }
    
	
	/*
	 * Cria matriz de informaï¿½ï¿½es mutuas
	 */	
	public void calculainformacoes() {
	for(int i=0;i<nvar;i++){
	for(int j=0;j<nvar;j++){
		if (i!=j){matrizinfo[i][j]=conditionalMutualInformation(i ,j, classe);
	//	System.out.println(variaveis.get(i).getName()+" e "+variaveis.get(j).getName()+" = "+String.valueOf(matrizinfo[i][j]));
		}}
	}
	}
	/*
	 * Seleciona melhor variavel independente para raiz da arvore
	 */
	public void calculaRaiz(){
		double maiorResultadoAtual=0,resultado=0;
		int posicao=0;
		for(int i=0;i<nvar;i++){
			if(i!=classe){
				resultado=matrizinfo[classe][i];
				//System.out.println(variaveis.get(i).getName()+" = "+String.valueOf(matrizinfo[classe][i]));
				if(resultado>maiorResultadoAtual){
					maiorResultadoAtual=resultado;
					posicao=i;					
				}}raiz=posicao;	}

		// Caution: sometimes, when matrizinfo's variation is too low, raiz becomes equal to classe.
		// We shall never allow this to happen, since it is an erroneous condition.
		if (raiz == classe) {
			try {
				// Forcing the "raiz" to be different to "classe".	
				raiz = calculateAlternativeRootValue(classe, nvar, matrizinfo);
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
	}
	
	/**
	 * This method gives the alternative value of root (raiz).
	 * This is mostly called when {@link #calculaRaiz()} gives
	 * root == classValue (raiz == classe), which is an erroneous state.
	 * @param classValue : the user-chosen most important variable (classe)
	 * @param totalSize : total number of random variables
	 * @param informationMatrix : matrix to be used to decide the alternative root value (optional)
	 * @return : a new value for root (raiz), which is the computed value representing
	 * the random variable which is the most probable root of a (sub)tree. 
	 * @see #calculaRaiz()
	 * @throws IllegalStateException : when a new value could not be computed
	 */
	protected int calculateAlternativeRootValue(int classValue, int totalSize,
			double[][] informationMatrix) throws IllegalStateException {
		// return the first available variable (we do not need complex evaluation by now).
		// I do not want to use "random", since 2 executions of same input must return the same configuration
		for (int i = 0; i < totalSize; i++) {
			if (i != classValue) {
				return i;
			}
		}
		throw new IllegalStateException(
				"The classValue equals to rootValue (classe == raiz) and could not calculate alternative value, because the number of variables is not enough. This is an erroneous situation.");
	}
	/**
	 * Builds the tree over the attributes (every variable except {@link #classe}): a maximum
	 * spanning tree of {@link #matrizinfo} (conditional mutual information given the class),
	 * rooted at {@link #raiz}, with Prim's algorithm (Chow-Liu / Friedman et al. 1997).
	 * <p>
	 * The result is stored as before: for each {@code d} in {@code 0..nvar-3},
	 * {@code melhorarvore[d]} is the index in {@link #enderecos} of the parent of
	 * {@code enderecos[d]}; {@code enderecos[nvar-2]} is the root and has no parent.
	 * {@link #melhorinfo} is the total weight of the tree.
	 * <p>
	 * This replaces the enumeration of every parent assignment (about (n-2)^(n-3) trees), which
	 * also skipped the last attribute and ignored its own cycle check (LEARN-02, LEARN-03).
	 */
	protected void detecta_arvore(){
		int n = nvar - 1;	// number of attributes; enderecos[n-1] is the root
		melhorinfo = 0;
		if (n <= 1) {
			return;		// only the root: no arc
		}
		boolean[] inTree = new boolean[n];
		double[] bestWeight = new double[n];
		int[] bestParent = new int[n];
		int root = n - 1;
		inTree[root] = true;
		for (int d = 0; d < root; d++) {
			bestWeight[d] = matrizinfo[enderecos[root]][enderecos[d]];
			bestParent[d] = root;
		}
		for (int added = 1; added < n; added++) {
			// attribute outside the tree with the strongest link to it (lowest index on ties)
			int next = -1;
			for (int d = 0; d < root; d++) {
				if (!inTree[d] && (next < 0 || bestWeight[d] > bestWeight[next])) {
					next = d;
				}
			}
			inTree[next] = true;
			melhorarvore[next] = bestParent[next];
			melhorinfo += bestWeight[next];
			for (int d = 0; d < root; d++) {
				if (!inTree[d]) {
					double weight = matrizinfo[enderecos[next]][enderecos[d]];
					if (weight > bestWeight[d]) {
						bestWeight[d] = weight;
						bestParent[d] = next;
					}
				}
			}
		}
		melhorarvore[root] = root;
	}

	/**
	 * Replaces the parents and children of every variable with the arcs of the tree found by
	 * {@link #detecta_arvore()}: each attribute except the root gets its tree parent. The arcs
	 * from the class are added by the caller ({@link AlgorithmController}).
	 */
	private void desenharede(){
		for(int i=0;i<nvar;i++){
			variaveis.get(i).getChildNodes().clear();
			variaveis.get(i).getParentNodes().clear();
		}
		for (int d = 0; d < nvar - 2; d++) {
			Node child = variaveis.get(enderecos[d]);
			Node parent = variaveis.get(enderecos[melhorarvore[d]]);
			try {
				child.addParent(parent);
				parent.addChild(child);
			} catch (InvalidParentException e) {
				throw new IllegalArgumentException(e);
			}
		}
	}
	private void prepara_memoria(){
		int h=0;
		enderecos=new int[nvar-1];
		matrizinfo=new double[nvar][nvar];
		calculainformacoes();
		calculaRaiz();
		arvore=new int[nvar-1];
		melhorarvore=new int[nvar-1];
		melhorinfo=0;
		for(int i=0;i<nvar;i++){
			if((i==classe)||(i==raiz)){
				
			if(i==raiz)enderecos[nvar-2]=i;
			}
			else{
				enderecos[h]=i;
				h++;
			}
		}
		//reservar memoria		
	}
	
	
}//objeto
