package unbbayes.prs.mln;

import tuffy.db.RDB;
import tuffy.infer.DataMover;
import tuffy.main.Infer;
import tuffy.mln.MarkovLogicNetwork;
import tuffy.mln.Predicate;
import tuffy.parse.CommandOptions;
import tuffy.util.ExceptionMan;
import tuffy.util.UIMan;


/**
 * Tuffy's inference, as the MLN plug-in runs it: it loads the program, the queries and the evidence, and keeps
 * a {@link NewDataMover} that returns the answers as text.
 * <p>
 * Loading this class makes Tuffy work on PostgreSQL 14 or later ({@link TuffyCompatibility}, issue #652).
 */
public class NewInfer extends Infer{
	
	static {
		// before any subclass sets up Tuffy's schema (#652)
		TuffyCompatibility.install();
	}
	
	protected NewDataMover dmover = null;

	protected void loadMLN(MarkovLogicNetwork mln, RDB adb, CommandOptions opt){
		
		String[] progFiles = opt.fprog.split(",");
		mln.loadPrograms(progFiles);

		if(opt.fquery != null){
			String[] queryFiles = opt.fquery.split(",");
			mln.loadQueries(queryFiles);
		}
		
		if(opt.queryAtoms != null){
			UIMan.verbose(2, ">>> Parsing query atoms in command line");
			mln.parseQueryCommaList(opt.queryAtoms);
		}

		if(opt.cwaPreds != null){
			String[] preds = opt.cwaPreds.split(",");
			for(String ps : preds){
				Predicate p = mln.getPredByName(ps);
				if(p == null){
					mln.closeFiles();
					ExceptionMan.die("COMMAND LINE: Unknown predicate name -- " + ps);
				}else{
					p.setClosedWorld(true);
				}
			}
		}
		
		mln.prepareDB(adb);
		
		String[] evidFiles = opt.fevid.split(",");
		mln.loadEvidences(evidFiles);

		dmover = new NewDataMover(mln);
	}
	
}
