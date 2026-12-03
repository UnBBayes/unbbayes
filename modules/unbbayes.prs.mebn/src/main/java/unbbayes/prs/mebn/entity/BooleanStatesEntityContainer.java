package unbbayes.prs.mebn.entity;

public class BooleanStatesEntityContainer {

	private BooleanStateEntity trueStateEntity;

	private BooleanStateEntity falseStateEntity;

	private BooleanStateEntity absurdStateEntity;
	
	public BooleanStatesEntityContainer(){
		trueStateEntity = new BooleanStateEntity(BooleanStateEntity.TRUE);
		falseStateEntity = new BooleanStateEntity(BooleanStateEntity.FALSE);
		absurdStateEntity = new BooleanStateEntity(BooleanStateEntity.ABSURD);
	}
	
	
	public BooleanStateEntity getTrueStateEntity() {
		return trueStateEntity;
	}

	public BooleanStateEntity getFalseStateEntity() {
		return falseStateEntity;
	}

	public BooleanStateEntity getAbsurdStateEntity() {
		return absurdStateEntity;
	}
	
	/**
	 * Finds a boolean state entity based on literal value.
	 * This search is case insensitive
	 * @param name : literal value (case-insensitive "true", "false", or "absurd" expected). 
	 * @return {@link #getTrueStateEntity()}, {@link #getFalseStateEntity()}, {@link #getAbsurdStateEntity()},
	 * or null
	 */
	public BooleanStateEntity getBooleanStateEntityByName(String name) {
		if (name == null) {
			return null;
		}
		name = name.trim();
		if (name.equalsIgnoreCase(BooleanStateEntity.TRUE.trim())) {
			return getTrueStateEntity();
		} else if (name.equalsIgnoreCase(BooleanStateEntity.FALSE.trim())) {
			return getFalseStateEntity();
		} else if (name.equalsIgnoreCase(BooleanStateEntity.ABSURD.trim())) {
			return getAbsurdStateEntity();
		}
		
		return null;
	}
	
}
