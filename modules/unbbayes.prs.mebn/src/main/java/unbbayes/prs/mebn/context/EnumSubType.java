package unbbayes.prs.mebn.context;

public enum EnumSubType{

	/* DON'T CARE */
	NOTHING, 
	
	/* OPERAND */
	OVARIABLE, 
	NODE, 
	ENTITY, 
	VARIABLE, 
	SKOLEN, 
			
	/* SIMPLE OPERATOR */
	AND, 
	OR, 
	NOT, 
	EQUALTO, 
	IMPLIES, 
	IFF, 
	
	/* QUANTIFIER	 */
	FORALL, 
	EXISTS
	
}