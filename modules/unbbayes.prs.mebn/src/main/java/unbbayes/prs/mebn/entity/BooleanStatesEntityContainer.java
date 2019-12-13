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
		} else if (name.equalsIgnoreCase(BooleanStateEntity.FALSE.trim())) {
			return getAbsurdStateEntity();
		}
		
		return null;
	}
	
}
