
package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;

/**
 * This class is used for the management of the arguments of a ssbnnode 
 * build for a InputNode. This is necessary because the arguments of this
 * ssbn node need to be interchangeable (should refer to the ordinary
 * variables of the MFrag of the ssbn node when the evaluation is of the 
 * input how father of a resident node and to the ordinary variables of the 
 * MFrag where the node is residente if the evaluation is about the 
 * ssbnnode itself). 
 */
public class SSBNNodeJacket{
	
	private final Integer ARGUMENTS_OF_INPUT_MFRAG = 0; 
	private final Integer ARGUMENTS_OF_RESIDENT_MFRAG = 1; 
	
	private SSBNNode ssbnNode; 
	private List<OVInstance> ovInstancesOfInputMFrag; 
	private List<OVInstance> ovInstancesOfResidentMFrag; 
	private Integer typeAtualArguments; 
	
	public SSBNNodeJacket(SSBNNode ssbnNode){
		this.ssbnNode = ssbnNode;
		this.typeAtualArguments = -1; 
		ovInstancesOfInputMFrag = new ArrayList<OVInstance>();
		ovInstancesOfResidentMFrag = new ArrayList<OVInstance>(); 
	}

	public SSBNNode getSsbnNode() {
		return ssbnNode;
	}

	public void setSsbnNode(SSBNNode ssbnNode) {
		this.ssbnNode = ssbnNode;
	}

	public List<OVInstance> getInputMFragOvInstances() {
		return ovInstancesOfInputMFrag;
	}

	public void addOVInstanceOfInputMFrag(OVInstance ovInstance){
		this.ovInstancesOfInputMFrag.add(ovInstance);
	}
	
	public Collection<OVInstance> getResidentMFragOvInstances() {
		return ovInstancesOfResidentMFrag;
	}

	public void addOVInstanceOfResidentMFrag(OVInstance ovInstance){
		this.ovInstancesOfResidentMFrag.add(ovInstance);
	}		
	
	public void setInputMFragArguments(){
		if(!ARGUMENTS_OF_INPUT_MFRAG.equals(typeAtualArguments)){
			ssbnNode.removeAllArguments(); 
			ssbnNode.setArguments(ovInstancesOfInputMFrag);
			typeAtualArguments = ARGUMENTS_OF_INPUT_MFRAG;
		}
	}
	
	public void setResidentMFragArguments(){
		if(!ARGUMENTS_OF_RESIDENT_MFRAG.equals(typeAtualArguments)){
			ssbnNode.removeAllArguments(); 
			ssbnNode.setArguments(ovInstancesOfResidentMFrag);
			typeAtualArguments = ARGUMENTS_OF_RESIDENT_MFRAG;
		}
	}

	public Integer getTypeAtualArguments() {
		return typeAtualArguments;
	}

	public void setTypeAtualArguments(Integer typeAtualArguments) {
		this.typeAtualArguments = typeAtualArguments;
	}
	
	public String toString(){
		return ssbnNode.toString() +  
		       " Input["+ ovInstancesOfInputMFrag + "]" + 
		       " Resident[" + ovInstancesOfResidentMFrag + "]";
	}
	
	public void addArgument(IResidentNode residentNode, InputNode inputNode, 
			OVInstance ovInstanceResidentMFrag){
		
		OrdinaryVariable ovResidentMFrag = ovInstanceResidentMFrag.getOv(); 
		int index = residentNode.getOrdinaryVariableIndex(ovResidentMFrag); 
		
		if(index > -1){
			addOVInstanceOfResidentMFrag(ovInstanceResidentMFrag); 
			OrdinaryVariable ovInputMFrag = inputNode.getOrdinaryVariableByIndex(index); 
			addOVInstanceOfInputMFrag(OVInstance.getInstance(ovInputMFrag, ovInstanceResidentMFrag.getEntity())); 
		}
		
	}
	
	/** 
	 * @param inputNode Node that originate the SSBNNode
	 * @param ovInstanceInputMFrag OVInstance of the input MFrag (MFrag where exists the input node)
	 * 
	 * @throws SSBNNodeGeneralException
	 */
	public void addArgument(InputNode inputNode, OVInstance ovInstanceInputMFrag) 
	            throws SSBNNodeGeneralException {
		
		IResidentNode residentNode = inputNode.getResidentNodePointer().getResidentNode(); 
		OrdinaryVariable ovInputMFrag = ovInstanceInputMFrag.getOv(); 
		int index = inputNode.getResidentNodePointer().getOrdinaryVariableIndex(ovInputMFrag);
		if(index > -1){
			addOVInstanceOfInputMFrag(ovInstanceInputMFrag); 
			OrdinaryVariable ovResidentMFrag = residentNode.getOrdinaryVariableList().get(index);
			addOVInstanceOfResidentMFrag(OVInstance.getInstance(ovResidentMFrag, ovInstanceInputMFrag.getEntity()));
		}
	}
	
}