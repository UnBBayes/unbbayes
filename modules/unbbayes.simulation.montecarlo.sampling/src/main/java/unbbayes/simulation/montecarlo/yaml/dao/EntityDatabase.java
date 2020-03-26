package unbbayes.simulation.montecarlo.yaml.dao;

import java.util.ArrayList;
import java.util.List;

import unbbayes.simulation.montecarlo.yaml.model.scenarios.Actor;
import unbbayes.simulation.montecarlo.yaml.model.scenarios.IExeElement;

public class EntityDatabase {
	private List<IExeElement> blueTeam;
	private List<IExeElement> redTeam;
	private List<IExeElement> neutralTeam;
	
	public EntityDatabase(List<IExeElement> elems) {
		blueTeam = new ArrayList<IExeElement>();
		redTeam =  new ArrayList<IExeElement>();
		neutralTeam= new ArrayList<IExeElement>();
		
		for (int i=0; i<elems.size();i++) {
			IExeElement elem = elems.get(i);
			if (elem instanceof Actor) {
				String team = ((Actor)elem).getTeam();
				if (team!=null) {
					if (team.equals("BlueTeam")) 
						blueTeam.add(elem);
					else if (team.equals("RedTeam")) 
						redTeam.add(elem);
					else 
						neutralTeam.add(elem);
				}
				
				else
					System.out.println(("without team "+((Actor) elem).getName()));
				
			}
			
		}
		
	}

	public List<IExeElement> getBlueTeam() {
		return blueTeam;
	}

	public void setBlueTeam(List<IExeElement> blueTeam) {
		this.blueTeam = blueTeam;
	}

	public List<IExeElement> getRedTeam() {
		return redTeam;
	}

	public void setRedTeam(List<IExeElement> redTeam) {
		this.redTeam = redTeam;
	}

	public List<IExeElement> getNeutralTeam() {
		return neutralTeam;
	}

	public void setNeutralTeam(List<IExeElement> neutralTeam) {
		this.neutralTeam = neutralTeam;
	}
	
	public List<IExeElement> getSpecificyDomainTeamList(String specParam , String domain, String team){
		List<IExeElement> domainTeamL = getDomainTeamList(domain, team);
		List<IExeElement> specDomainTeamL = new ArrayList<IExeElement>();
		
		
		for (int i=0; i<domainTeamL.size();i++) {
			IExeElement elem = domainTeamL.get(i);
			if (specParam.equals("satellite")) {
				boolean check = ((Actor)elem).getLocation().isOrbitalParams();
				if (check==true)
					specDomainTeamL.add(elem);
			}
			
		}
		
		return specDomainTeamL;
	}
	
	public List<IExeElement> getDomainTeamList(String domain, String team){
		List<IExeElement> domainTeamL = new ArrayList<IExeElement>();
		if (team.equals("BlueTeam")) {
			for (int i=0; i<this.blueTeam.size();i++) {
				IExeElement elem = blueTeam.get(i);
				String domainElem = ((Actor)elem).getDomain();
				if (domainElem.equals(domain)) {
					domainTeamL.add(elem);
				}
			}
		}
		
		else if (team.equals("RedTeam")) {
			for (int i=0; i<this.redTeam.size();i++) {
				IExeElement elem = redTeam.get(i);
				String domainElem = ((Actor)elem).getDomain();
				if (domainElem.equals(domain)) {
					domainTeamL.add(elem);
				}
			}
		}
		
		
		else if (team.equals("OtherTeam")) {
			for (int i=0; i<this.neutralTeam.size();i++) {
				IExeElement elem = neutralTeam.get(i);
				String domainElem = ((Actor)elem).getDomain();
				if (domainElem.equals(domain)) {
					domainTeamL.add(elem);
				}
			}
		}
		
		return domainTeamL;
		
		
	}

}
