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
