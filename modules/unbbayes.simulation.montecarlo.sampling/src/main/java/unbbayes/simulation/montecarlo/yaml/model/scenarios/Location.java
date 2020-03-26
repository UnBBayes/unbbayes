package unbbayes.simulation.montecarlo.yaml.model.scenarios;

import java.util.StringTokenizer;

public class Location {
	private String id;
	private double latitude;
	private double longitude;
	private double altitude;
	private boolean orbitalParams=false;

	public Location(String id) {
		this.id = id;
	}

	public void setLocation(double latitude, double longitude, double altitude) {
		this.latitude = latitude;
		this.longitude = longitude;
		this.altitude = altitude;
	}

	public String getId() {
		return id;
	}

	public double getLatitude() {
		return latitude;
	}

	public double getLongitude() {
		return longitude;
	}

	public double getAltitude() {
		return altitude;
	}

	public int setLocation (String location) {
		StringTokenizer str = new StringTokenizer(location, ",");
		try {
			latitude = Double.parseDouble(str.nextToken());
			longitude = Double.parseDouble(str.nextToken());
			return 0;
		} catch (Exception e) {
			return -1;
		}
		
	}
	
	public void setAltitude(String alt) {
		altitude = Double.parseDouble(alt);
	}

	public boolean isOrbitalParams() {
		return orbitalParams;
	}

	public void setOrbitalParams(boolean orbitalParams) {
		this.orbitalParams = orbitalParams;
	}
	
	
}
