package unbbayes.gui.umpst.resources;

/*
 *  UnBBayes
 *  Copyright (C) 2002, 2008, 2011 Universidade de Brasilia - http://www.unb.br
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

import java.util.ArrayList;

import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.gui.mebn package. Localization = portuguese.</p>
 * <p>Copyright: Copyright (c) 2001</p>
 * <p>Company: UnB</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/13/2010
 * 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @version 1.0 06/18/2011 - (feature:3317031) Added turnToMTheoryViewModeToolTip
 * 
 * TODO gradually move mebn-specific resources from {@link GuiResources} to here.
 */

public class Resources_pt extends GuiResources_pt {
 
    /** 
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		ArrayList<Object[]> list = new ArrayList<Object[]>();
		for (Object[] objects : super.getContents()) {
			list.add(objects);
		}
		for (Object[] objects2 : this.contents) {
			list.add(objects2);
		}
		return list.toArray(new Object[0][0]);
	}
 
	/**
	 * The particular resources for this class
	 */
	static final Object[][] contents =
	{	

		//##############       Mensagens de ajuda (dicas)         ###################//
		{"HpAddHyphotesis" , "Adicionar nova hipótese"},
		{"HpAddSubgoal" , "Adicionar novo subobjetivo"},
		{"hpAddGoal" , "Adicionar novo objetivo"},
		{"hpAddEntity" , "Adicionar nova entidade"},
		{"hpAddRelationship" , "Editar relacionamentos"},
		{"hpAddRule" , "Adicionar nova regra"},
		{"hpAddGroup" , "Adicionar novo grupo"},

		{"HpReuseSubgoal" , "Adicionar subobjetivo existente"},
		{"HpReturnMainPanel" , "Voltar ao painel principal"},
		{"hpReturnMainPanel" , "Voltar ao painel principal"},
		{"HpReuseHypothesis" , "Adicionar hipótese existente"},
		{"HpReturnPreviousPanel" , "Voltar ao objetivo anterior"},

		{"HpSaveGoal" , "Salvar objetivo"},
		{"HpUpdateGoal" , "Atualizar objetivo"},
		{"hpSaveHypothesis" , "Salvar hipótese"},
		{"hpSaveSubHypothesis" , "Salvar sub-hipótese"},
		{"hpUpdateHypothesis" , "Atualizar hipótese"},
		{"hpSaveRelationship" , "Salvar relacionamento"},
		{"hpUpdateRelationship" , "Atualizar relacionamento"},

		{"hpSaveEntity" , "Salvar entidade"},
		{"hpUpdateEntity" , "Atualizar entidade"},

		{"hpSaveAttribute" , "Salvar atributo"},
		{"hpUpdateAttribute" , "Atualizar atributo"},

		{"hpSaveRule" , "Salvar regra"},
		{"hpUpdateRule" , "Atualizar regra"},

		{"hpSaveGroup" , "Salvar grupo"},
		{"hpUpdateGroup" , "Atualizar grupo"},

		{"hpAddAttribute" , "Adicionar atributo"},
		{"hpAddSubAttribute" , "Adicionar subatributo"},
		{"hpReuseAttribute" , "Adicionar atributo existente"},

		{"hpAddBackEntity" , "Adicionar entidade de rastreamento"},
		{"hpAddBackAttribute" , "Adicionar atributo de rastreamento"},
		{"hpAddBackRelationship" , "Adicionar relacionamento de rastreamento"},
		{"hpAddBackRule" , "Adicionar regra de rastreamento"},
		{"hpAddBackGoal" , "Adicionar objetivo de rastreamento"},
		{"hpAddBackHypothesis" , "Adicionar hipótese de rastreamento"},

		{"HpSelectSubHipothesis" , "Selecione uma sub-hipótese"},
		{"HpSelectHipothesis" , "Selecione uma hipótese"},
		{"hpSelectSubGoals" , "Selecione um subobjetivo"},
		{"hpSelectGoals" , "Selecione um objetivo"},
		{"hpSelectAttribute" , "Selecione um atributo"},

		{"hpGoalsTab" , "Editar objetivos, consultas e evidências"},
		{"hpEntitiesTab" , "Editar entidades, atributos e relacionamentos"},
		{"hpRulesTab" , "Editar regras determinísticas e estocásticas"},
		{"hpGroupsTab" , "Editar grupos"},
		{"hpImplementationTab" , "Definir a regra selecionada"},
		{"hpOrdinaryVariableTab" , "Editar variáveis ordinárias"},
		{"hpNecessaryConditionTab" , "Editar condições necessárias"},
		{"hpCauseTab" , "Editar causas"},
		{"hpEffectTab" , "Editar efeitos"},

		{"hpSearchGoal" , "Buscar um objetivo"},
		{"hpSearchEntity" , "Buscar uma entidade"},
		{"hpSearchRule" , "Buscar uma regra"},
		{"hpSearchGroup" , "Buscar um grupo"},

		{"hpCleanSearch" , "Limpar os resultados da busca anterior"},

		//##############       Perguntas         ###################//

		{"qtDeleteSubgoal" , "Deseja excluir este subobjetivo?"},
		{"qtDeleteGoal" , "Deseja excluir este objetivo?"},

		{"qtUpdateRelationship" , "Deseja atualizar este relacionamento?"},
		{"qtUpdateRule" , "Deseja atualizar esta regra?"},
		{"qtUpdateEntity" , "Deseja atualizar esta entidade?"},

		//##############       Mensagens de erro        ###################//

		{"ErGoalDescriptionEmpty" , "A descrição do objetivo está vazia!"},
		{"erEntityDescriptionEmpty" , "A descrição da entidade está vazia!"},
		{"erHypothesisDescriptionEmpty" , "A descrição da hipótese está vazia!"},
		{"erRelationshipDescriptionEmpty" , "O nome do relacionamento está vazio!"},
		{"erRuleDescriptionEmpty" , "A descrição da regra está vazia!"},

		{"erIncompatibleVersion" , "O arquivo carregado não é compatível com esta versão do plug-in!"},
		{"erLoadFatal" , "Erro fatal ao carregar o projeto."},
		{"erNotUmpFormat" , "Este formato de arquivo não é suportado."},
		{"erFileNotFound" , "Arquivo não encontrado."},
		{"erSaveFatal" , "Erro fatal ao salvar o projeto."},

		{"erSaveGoal" , "Erro ao tentar salvar o objetivo."},

		{"erCreatingRelationship" , "Erro ao criar o relacionamento."},
		{"erUlpdatingRelationship" , "Erro ao atualizar o relacionamento."},
		{"erCreatingRule" , "Erro ao criar a regra."},
		{"erUpdatingRule" , "Erro ao atualizar a regra."},
		{"erCreatingEntity" , "Erro ao criar a entidade."},
		{"erUpdatingEntity" , "Erro ao atualizar a entidade."},

		{"erSearchEmpty" , "A busca está vazia!"},

		//##############       Mensagens de sucesso        ###################//

		{"msSaveSuccessfull" , "Arquivo salvo com sucesso."},
		{"msLoadSuccessfull" , "Arquivo carregado com sucesso."},
		{"msRelationshipSuccessfullAdded" , "Relacionamento adicionado com sucesso."},
		{"msRelationshipSuccessfullUpdated" , "Relacionamento atualizado com sucesso."},
		{"msRuleSuccessfullAdded" , "Regra adicionada com sucesso."},
		{"msRuleSuccessfullUpdated" , "Regra atualizada com sucesso."},
		{"msEntitySuccessfullAdded" , "Entidade adicionada com sucesso."},
		{"msEntitySuccessfullUpdated" , "Entidade atualizada com sucesso."},

		//##############       Títulos   ###################//

		{"TtSubhypothesis" , "Sub-hipótese"},
		{"TtHypothesis" , "Hipótese"},
		{"ttSubgoals" , "Subobjetivos"},
		{"ttGoals" , "Objetivos"},
		{"ttEntities" , "Entidades"},
		{"ttRules" , "Regras"},
		{"ttGroups" , "Grupos"},
		{"ttAttributes" , "Atributos"},
		{"ttRule" , "Regra"},
		{"ttOrdinaryVariable" , "Variável ordinária"},

		{"ttEntity" , "Entidade"},
		{"ttGoal" , "Objetivo"},
		{"ttSubGoal" , "Subobjetivo"},
		{"ttAtribute" , "Atributo"},
		{"ttRelationship" , "Relacionamento"},
		{"ttGroup" , "Grupo"},
		{"ttImplementation", "Implementação"},

		{"ttType" , "Tipo: "},
		{"ttDescription" , "Descrição: "},
		{"ttAuthorName" , "Autor: "},
		{"ttDate" , "Data: "},
		{"ttComments" , "Comentários: "},

		{"ttColType" , "Tipo"},
		{"ttColDescription" , "Descrição"},
		// títulos de colunas e de formulários que estavam fixos em inglês (#2327)
		{"ttColName" , "Nome"},
		{"ttCauseVariable" , "Variável causa"},
		{"ttNecessaryCondition" , "Condição necessária"},
		{"ttNecessaryConditions" , "Condições necessárias"},
		{"ttOrdinaryVariables" , "Variáveis ordinárias"},
		{"ttCauses" , "Causas"},
		{"ttEffects" , "Efeitos"},

		{"ttGoalDetails" , "Detalhes do objetivo"},
		{"ttHypothesisDetails" , "Detalhes da hipótese"},
		{"ttEntityDetails" , "Detalhes da entidade"},
		{"ttRuleDetails" , "Detalhes da regra"},
		{"ttGroupDetails" , "Detalhes do grupo"},

		{"tpDeterministic" , "Determinística"},
		{"tpNoDeterministic" , "Não determinística"},

		{"ttPanelSucessfull" , "UnBBayes"},
		{"ttPanelError" , "UnBBayes"},
		{"ttPanelQuestion" , "UnBBayes"},

		{"ttTableRelationship" , "Tabela de relacionamentos"},

		{"ttListHypothesis" , "Lista de hipóteses"},
		{"ttListSubgoals" , "Lista de subobjetivos"},
		{"ttListAttibutes" , "Lista de atributos"},
		{"ttListBacktracking" , "Lista de rastreamentos"},

		{"ttGoalTraceability" , "Rastreabilidade do objetivo"},
		{"ttRuleTraceability" , "Rastreabilidade da regra"},
		{"ttEntityTraceability" , "Rastreabilidade da entidade"},

		//##############       Botões   ###################//

		{"BtnSelectSubHypothesis" , "Selecionar a sub-hipótese"},
		{"btnReturn" , "Voltar"},
		{"btnAdd" , "Adicionar"},
		{"btnUpdate" , "Atualizar"},
		{"btnCopy" , "Copiar"},
		{"btnRemove" , "Remover"},
		{"btnSave" , "Salvar"},
		{"btnSelect" , "Selecionar"},

		//##############       Menus (mnemônicos distintos em cada menu)   ###################//

		{"mnFile" , "Arquivo"},
		{"mnFileMnemonic" , "A"},
		{"mnNewFile" , "Novo projeto"},
		{"mnNewFileMnemonic" , "N"},
		{"mnOpen" , "Abrir"},
		{"mnOpenMnemonic" , "B"},
		{"mnSave" , "Salvar"},
		{"mnSaveMnemonic" , "S"},
		{"mnSaveAs" , "Salvar como"},
		{"mnSaveAsMnemonic" , "C"},
		{"mnHelp" , "Ajuda"},
		{"mnHelpMnemonic" , "J"},
		{"mnHelpContents" , "Ajuda"},
		{"mnHelpContentsMnemonic" , "U"},
		{"mnAbout" , "Sobre"},
		{"mnAboutMnemonic" , "S"},
	};
}