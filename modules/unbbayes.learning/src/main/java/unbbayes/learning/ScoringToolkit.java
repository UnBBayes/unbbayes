package unbbayes.learning;

import java.util.ArrayList;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.learning.score.LocalScore;
import unbbayes.learning.score.Scores;

public abstract class ScoringToolkit extends LearningToolkit{
  	
    private final int GH  = 0;
    private final int MDL = 1;
    private final int GHS = 2;    
    private final int BDEU = 3;
    /** BIC, AIC or K2 through {@link #localScore} (#829). */
    private final int LOCAL_SCORE = 4;

    /** The score of {@link AlgorithmController.METRICS#BIC}, {@code AIC} or {@code K2}; null otherwise. */
    private LocalScore localScore;

    /** Equivalent sample size used by {@link AlgorithmController.METRICS#BDEU} when the metric names none (#377). */
    public static final double DEFAULT_EQUIVALENT_SAMPLE_SIZE = 1.0;

    /** Separates the metric name from its equivalent sample size, as in {@code "BDEU:10"}. */
    public static final String METRIC_PARAMETER_SEPARATOR = ":";

    private int metric;    

    /** The switch that stops the search, or null (issue #1687). */
    private CancelFlag cancelFlag;

    /** The time budget, or null for none (issue #1090). */
    private LearningBudget budget;

    private double equivalentSampleSize = DEFAULT_EQUIVALENT_SAMPLE_SIZE;
    
    
    protected double gMDL(LearningNode variable, ArrayList<Node> parents){
		double riSum = 0;
		double qiSum = 0;
        float  nij  = 0;
        float  nijk = 0;
        int  ri   = variable.getEstadoTamanho();
        int  qi   = 1;
        float ArrayNijk[][] = getFrequencies(variable,parents);
        if (parents != null && parents.size() > 0){
           qi = getQ(parents);
        }
        for (int j = 0 ; j < qi ; j++ ){
            for(int k = 0 ; k < ri ; k++){
               nij+= ArrayNijk[k][j];
            }
            for (int k = 0; k < ri  ; k++ ){
                nijk = ArrayNijk[k][j];
                if(nij != 0 && nijk != 0){
                    riSum += (nijk*(log(nijk)-log(nij)));
                }
            }
            qiSum += riSum;
            nij = 0;
            riSum = 0;
        }
        qiSum -= 0.5*qi*(ri -1)*log(getCaseCount());
        return qiSum;
	}

	/** @return how many cases the rows stand for: with counts, their sum */
	private double getCaseCount() {
		if (!compacted) {
			return caseNumber;
		}
		double cases = 0;
		for (int row = 0; row < caseNumber; row++) {
			cases += vector[row];
		}
		return cases;
	}
	
   
   protected double gGH(LearningNode variable, ArrayList<Node> parents){
       double rSum;
       double sSum;
       double tSum;
       double qiSum = 0;              
       float nij;
       float nijk;
       int qi = 1;
       int  ri   = variable.getEstadoTamanho();
       float ArrayNijk[][] = getFrequencies(variable,parents);
        if (parents != null && parents.size() > 0){
           qi = getQ(parents);
        }
       for (int j = 0 ; j < qi ; j++ ){            
            rSum = fatorialLog(ri-1);
            nij = 0;            
            for(int k = 0 ; k < ri; k++){
                nij += ArrayNijk[k][j];   	
            }
            sSum = fatorialLog(nij+ri-1);            
            tSum = 0;                                  
            for (int k = 0 ; k < ri ; k++){ 
            	nijk = ArrayNijk[k][j];            	               
                tSum += fatorialLog(nijk);                 
            }
            qiSum += (rSum - sSum + tSum); 
       }       
       return qiSum;              
   }
   
   protected double gGHS(LearningNode variable, ArrayList<Node> parents){
       double rSum;
       double sSum;
       double tSum;
       double qiSum = 0;              
       float nij;
       float nijk;
       int qi = 1;
       int  ri   = variable.getEstadoTamanho();
       float ArrayNijk[][] = getFrequencies(variable,parents);
        if (parents != null && parents.size() > 0){
           qi = getQ(parents);
        }
       for (int j = 0 ; j < qi ; j++ ){            
            rSum = fatLog(ri-1);
            nij = 0;            
            for(int k = 0 ; k < ri; k++){
                nij += ArrayNijk[k][j];   	
            }
            sSum = fatLog(nij+ri-1);            
            tSum = 0;                                  
            for (int k = 0 ; k < ri ; k++){ 
            	nijk = ArrayNijk[k][j];            	               
                tSum += fatLog(nijk);                 
            }
            qiSum += (rSum - sSum + tSum); 
       }       
       return qiSum;
   }	
   
   /**
    * BDeu score of a family (Heckerman, Geiger and Chickering 1995): the Bayesian Dirichlet score with
    * a uniform prior whose total weight is the equivalent sample size, spread evenly over the
    * {@code qi * ri} cells of the family's table. Score-equivalent, so Markov-equivalent networks
    * score the same. In base-10 logarithms, like the other metrics (see {@link #log(double)}).
    *
    * @see #getEquivalentSampleSize()
    */
   protected double gBDeu(LearningNode variable, ArrayList<Node> parents){
       int ri = variable.getEstadoTamanho();
       int qi = 1;
       float arrayNijk[][] = getFrequencies(variable, parents);
       if (parents != null && parents.size() > 0){
           qi = getQ(parents);
       }
       double alphaIj = equivalentSampleSize / qi;
       double alphaIjk = alphaIj / ri;
       double lnGammaAlphaIj = lnGamma(alphaIj);
       double lnGammaAlphaIjk = lnGamma(alphaIjk);
       double score = 0;
       for (int j = 0; j < qi; j++){
           double nij = 0;
           for (int k = 0; k < ri; k++){
               double nijk = arrayNijk[k][j];
               nij += nijk;
               if (nijk > 0){
                   score += lnGamma(alphaIjk + nijk) - lnGammaAlphaIjk;
               }
           }
           if (nij > 0){
               score += lnGammaAlphaIj - lnGamma(alphaIj + nij);
           }
       }
       return score / Math.log(10);
   }

   /**
    * Natural logarithm of the gamma function, for x &gt; 0 (Lanczos approximation, g = 7, n = 9;
    * relative error below 1e-13). Kept, not commons-math3's Gamma.logGamma like the rest of the
    * learning module (#883): BDeu is score-equivalent, so equivalent networks tie in exact arithmetic
    * and the last bits of this function decide which one HillClimbing keeps; switching moved
    * HillClimbingBDeuTest's Asia run from SHD 2 / 1 to 9 / 6.
    */
   static double lnGamma(double x){
       if (x < 0.5){
           // reflection formula
           return Math.log(Math.PI / Math.abs(Math.sin(Math.PI * x))) - lnGamma(1 - x);
       }
       x -= 1;
       double a = LANCZOS[0];
       double t = x + 7.5;
       for (int i = 1; i < LANCZOS.length; i++){
           a += LANCZOS[i] / (x + i);
       }
       return 0.5 * Math.log(2 * Math.PI) + (x + 0.5) * Math.log(t) - t + Math.log(a);
   }

   private static final double[] LANCZOS = {
       0.99999999999980993, 676.5203681218851, -1259.1392167224028,
       771.32342877765313, -176.61502916214059, 12.507343278686905,
       -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7 };

   /**
    * Scores a family with {@link #localScore} (BIC, AIC or K2, issue #829) from the counts of
    * {@link #getFrequencies}, so missing values are handled as for the other metrics. Unlike them,
    * the result is a natural logarithm.
    */
   protected double gLocalScore(LearningNode variable, ArrayList<Node> parents){
       float[][] arrayNijk = getFrequencies(variable, parents);
       int ri = arrayNijk.length;
       int qi = ri == 0 ? 0 : arrayNijk[0].length;
       double[][] counts = new double[qi][ri];
       for (int k = 0; k < ri; k++){
           for (int j = 0; j < qi; j++){
               counts[j][k] = arrayNijk[k][j];
           }
       }
       return localScore.score(counts);
   }

   /**
    * Sets the flag that stops the search (issue #1687); null for none. The thread's interrupt status
    * stops it either way.
    */
   protected void setCancelFlag(CancelFlag cancelFlag){
       this.cancelFlag = cancelFlag;
   }

   /**
    * Throws if the search was cancelled: the {@link CancelFlag} was set or the running thread was
    * interrupted (its interrupt status is left as it is). Called before every score, which is the unit
    * of work of both learners, so a cancel is seen within one score and never waits for a whole step.
    *
    * @throws LearningCancelledException if the search was cancelled.
    */
   protected void checkCancelled(){
       if ((cancelFlag != null && cancelFlag.isCancelled()) || Thread.currentThread().isInterrupted()) {
           throw new LearningCancelledException();
       }
       if (budget != null && budget.shouldStop()) {
           throw new OutOfTime();
       }
   }

   /**
    * Sets the time budget (issue #1090); null for none. Its cancel flag cancels the search too. When
    * its deadline passes, the next score throws {@link OutOfTime}, which the learner catches to stop
    * with what it has.
    */
   protected void setBudget(LearningBudget budget){
       this.budget = budget;
   }

   /** Thrown by {@link #checkCancelled()} when the time budget runs out (issue #1090): control flow only. */
   protected static final class OutOfTime extends RuntimeException {
       private static final long serialVersionUID = 1L;

       OutOfTime() {
           super("the time budget ran out", null, false, false);
       }
   }

   protected double getG(LearningNode variable , ArrayList<Node> parents){
       checkCancelled();
       switch(metric){       
           case 0 : return gGH(variable, parents);
           case 1 : return gMDL(variable, parents);
           case 2 : return gGHS(variable, parents);                  	
           case 3 : return gBDeu(variable, parents);
           case 4 : return gLocalScore(variable, parents);
       }
       return 0;	   	
   }

   /**
    * @return the equivalent sample size of the BDeu metric (default {@value #DEFAULT_EQUIVALENT_SAMPLE_SIZE}).
    */
   public double getEquivalentSampleSize(){
       return equivalentSampleSize;
   }

   /**
    * @param equivalentSampleSize the BDeu prior's total weight; must be positive.
    * @throws IllegalArgumentException if it is not positive.
    */
   public void setEquivalentSampleSize(double equivalentSampleSize){
       if (!(equivalentSampleSize > 0)){
           throw new IllegalArgumentException("the equivalent sample size must be positive: " + equivalentSampleSize);
       }
       this.equivalentSampleSize = equivalentSampleSize;
   }

   /**
    * Chooses the metric by its {@link AlgorithmController.METRICS} name, ignoring case. BDeu may
    * carry its equivalent sample size after {@value #METRIC_PARAMETER_SEPARATOR}, as in
    * {@code "BDEU:10"}; without it, {@link #DEFAULT_EQUIVALENT_SAMPLE_SIZE} is used.
    */
   protected void setMetric(String metric){
       if (metric != null){
           int separator = metric.indexOf(METRIC_PARAMETER_SEPARATOR);
           if (separator >= 0
                   && metric.substring(0, separator).trim().equalsIgnoreCase(AlgorithmController.METRICS.BDEU.name())){
               setEquivalentSampleSize(Double.parseDouble(metric.substring(separator + 1).trim()));
               this.metric = BDEU;
               return;
           }
       }
       if(metric != null && metric.trim().equalsIgnoreCase(AlgorithmController.METRICS.BDEU.name())){
           this.equivalentSampleSize = DEFAULT_EQUIVALENT_SAMPLE_SIZE;
           this.metric = BDEU;
           return;
       }
       localScore = null;
       for (AlgorithmController.METRICS local : new AlgorithmController.METRICS[] {
               AlgorithmController.METRICS.BIC, AlgorithmController.METRICS.AIC, AlgorithmController.METRICS.K2 }){
           if (metric != null && metric.trim().equalsIgnoreCase(local.name())){
               localScore = Scores.parse(local.name());
               this.metric = LOCAL_SCORE;
               return;
           }
       }
       if(metric.equalsIgnoreCase(AlgorithmController.METRICS.GH.name())){
           this.metric = 0;       	
           return;
       } else if(metric.equalsIgnoreCase(AlgorithmController.METRICS.MDL.name())){
       	   this.metric = 1;
       	   return;      	
       } else if(metric.equalsIgnoreCase(AlgorithmController.METRICS.GHS.name())){
       	   this.metric = 2;
       	   return; 
       }	 	
   }
   
   private double fatLog(float n){
       if( n <= 100){
           return fatorialLog(n);       	
       } else{
       	   return stirlingLog(n);       	       	
       }	   	
   }
   
   private double fatorialLog(float n){
       double f = 0;
       for(int i = 1 ; i <= n ; i++){
       	   f += log(i);       	
       }   	
       return f;
   }
   
   private double stirlingLog(float n ){
       return (0.5*log(2*Math.PI) + (n+0.5)*log(n) - n*log(Math.E));	
   }
   
   
   

}
