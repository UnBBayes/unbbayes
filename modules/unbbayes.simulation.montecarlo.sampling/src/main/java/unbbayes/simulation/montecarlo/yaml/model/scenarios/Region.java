package unbbayes.simulation.montecarlo.yaml.model.scenarios;

public class Region implements IExeElement{
	private String id;
	private Location topLeft;
	private Location bottomRight;
	private Location topRight;
	private Location bottomLeft;

	public Region(String id) {
		this.id = id;
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public Location getTopLeft() {
		return topLeft;
	}

	public void setTopLeft(Location topLeft) {
		this.topLeft = topLeft;
	}

	public Location getBottomRight() {
		return bottomRight;
	}

	public void setBottomRight(Location bottomRight) {
		this.bottomRight = bottomRight;
	}

	public Location getTopRight() {
		return topRight;
	}

	public void setTopRight(Location topRight) {
		this.topRight = topRight;
	}

	public Location getBottomLeft() {
		return bottomLeft;
	}

	public void setBottomLeft(Location bottomLeft) {
		this.bottomLeft = bottomLeft;
	}
	
	public void setDimension (String id, String dimension, String value) {
		Location loc = new Location(id);
		loc.setLocation(value);
		
		if (dimension.contains("topLeft")) {
			this.setTopLeft(loc);
		}
		
		else if (dimension.contains("bottomRight")) {
			this.setBottomRight(loc);
		}
		
		else if (dimension.contains("topLeft")) {
			this.setTopLeft(loc);
		}
		
		else if (dimension.contains("bottomRight")) {
			this.setBottomRight(loc);
		}
	}

}
