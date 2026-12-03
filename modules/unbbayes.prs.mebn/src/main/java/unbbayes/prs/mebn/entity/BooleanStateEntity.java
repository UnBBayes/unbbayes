package unbbayes.prs.mebn.entity;

import java.util.ArrayList;
import java.util.List;

/**
 * This class is formed by the Boolean truth-value states and are applied to
 * Boolean random variables.
 * 
 * @author Rommel Carvalho
 * 
 */
public class BooleanStateEntity extends Entity  {
	
	public static final String FALSE = "false";
	public static final String TRUE = "true";
	public static final String ABSURD = "absurd";
	
	/** Specifies the order as {@link #FALSE}, {@link #TRUE}, and {@link #ABSURD} */
	private static final List<String> BOOLEAN_ORDER = new ArrayList<>(3);
	static {
		BOOLEAN_ORDER.add(FALSE);
		BOOLEAN_ORDER.add(TRUE);
		BOOLEAN_ORDER.add(ABSURD);
	}

    protected BooleanStateEntity(String name) {
		super(name, TypeContainer.typeBoolean);
	}

	@Override
	public int compareTo(Entity ent) {
		if (ent instanceof BooleanStateEntity) {
			int indOfEnt = BOOLEAN_ORDER.indexOf(ent.getName());
			if (indOfEnt < 0) {
				// leave unknown booleans to end
				indOfEnt = Integer.MAX_VALUE;
			}
			int indOfThis = BOOLEAN_ORDER.indexOf(this.getName());
			if (indOfThis < 0) {
				// leave unknown booleans to end
				indOfThis = Integer.MAX_VALUE;
			}
			return indOfThis - indOfEnt;
		}
		
		return super.compareTo(ent);
	}

}
