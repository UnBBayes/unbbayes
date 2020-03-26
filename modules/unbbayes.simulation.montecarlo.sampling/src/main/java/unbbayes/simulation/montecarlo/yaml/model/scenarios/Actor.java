package unbbayes.simulation.montecarlo.yaml.model.scenarios;

public class Actor implements IExeElement{
	private String uuid;
	private String name;
	private String type;
	private String domain;
	private Location location;
	private boolean available;
	private String team;

	public Actor(String uuid, String name) {
		this.uuid = uuid;
		this.name = name;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public String getDomain() {
		return domain;
	}

	public void setDomain(String domain) {
		this.domain = domain;
	}

	public String getUuid() {
		return uuid;
	}

	public String getName() {
		return name;
	}

	public Location getLocation() {
		return location;
	}

	public void setLocation(Location location) {
		this.location = location;
	}

	public boolean isAvailable() {
		return available;
	}

	public void setAvailable(boolean available) {
		this.available = available;
	}
	
	public void setAvailable (String available) {
		if (available.contains("available"))
			this.available=true;
		else
			this.available=false;
	}

	public String getTeam() {
		return team;
	}

	public void setTeam(String team) {
		this.team = team;
	}
	
	

}
