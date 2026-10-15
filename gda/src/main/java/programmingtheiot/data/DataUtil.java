/**
 * This class is part of the Programming the Internet of Things
 * project, and is available via the MIT License, which can be
 * found in the LICENSE file at the top level of this repository.
 * 
 * You may find it more helpful to your design to adjust the
 * functionality, constants and interfaces (if there are any)
 * provided within in order to meet the needs of your specific
 * Programming the Internet of Things project.
 */

package programmingtheiot.data;
import java.util.logging.Logger;

import com.google.gson.Gson;

/**
 * Singleton that converts the GDA data containers to and from JSON using Gson.
 * <p>
 * Gson writes each field under its Java name – these match the CDA's Python
 * attribute names, so JSON from the CDA loads into the GDA containers and
 * vice versa. Keys with no matching field are ignored.
 */
public class DataUtil
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(DataUtil.class.getName());
	
	private static final DataUtil _Instance = new DataUtil();

	/**
	 * Returns the Singleton instance of this class.
	 * 
	 * @return DataUtil
	 */
	public static final DataUtil getInstance()
	{
		return _Instance;
	}
	
	
	// private var's
	
	// Gson is thread-safe, so one instance is shared by all conversions
	private Gson gson = null;
	
	
	// constructors
	
	/**
	 * Default (private).
	 * 
	 */
	private DataUtil()
	{
		super();
		
		this.gson = new Gson();
	}
	
	
	// public methods
	
	/**
	 * Converts an ActuatorData instance to JSON.
	 * 
	 * @param actuatorData The ActuatorData to convert.
	 * @return String The JSON, or null if actuatorData is null.
	 */
	public String actuatorDataToJson(ActuatorData actuatorData)
	{
		return toJson(actuatorData);
	}
	
	/**
	 * Converts an ActuatorData instance to time and value JSON (time stamp
	 * millis and value only).
	 * 
	 * @param actuatorData The ActuatorData to convert.
	 * @return String The JSON, or null if actuatorData is null.
	 */
	public String actuatorDataToTimeAndValueJson(ActuatorData actuatorData)
	{
		if (actuatorData == null) {
			return null;
		}
		
		return toJson(new TimeAndValuePayloadData(actuatorData));
	}
	
	/**
	 * Converts a SensorData instance to JSON.
	 * 
	 * @param sensorData The SensorData to convert.
	 * @return String The JSON, or null if sensorData is null.
	 */
	public String sensorDataToJson(SensorData sensorData)
	{
		return toJson(sensorData);
	}
	
	/**
	 * Converts a SensorData instance to time and value JSON (time stamp
	 * millis and value only).
	 * 
	 * @param sensorData The SensorData to convert.
	 * @return String The JSON, or null if sensorData is null.
	 */
	public String sensorDataToTimeAndValueJson(SensorData sensorData)
	{
		if (sensorData == null) {
			return null;
		}
		
		return toJson(new TimeAndValuePayloadData(sensorData));
	}
	
	/**
	 * Converts a SystemPerformanceData instance to JSON.
	 * 
	 * @param sysPerfData The SystemPerformanceData to convert.
	 * @return String The JSON, or null if sysPerfData is null.
	 */
	public String systemPerformanceDataToJson(SystemPerformanceData sysPerfData)
	{
		return toJson(sysPerfData);
	}
	
	/**
	 * Converts a SystemStateData instance to JSON.
	 * 
	 * @param sysStateData The SystemStateData to convert.
	 * @return String The JSON, or null if sysStateData is null.
	 */
	public String systemStateDataToJson(SystemStateData sysStateData)
	{
		return toJson(sysStateData);
	}
	
	/**
	 * Converts JSON to a new ActuatorData instance.
	 * 
	 * @param jsonData The JSON to convert.
	 * @return ActuatorData The new instance, or null if jsonData is null or empty.
	 */
	public ActuatorData jsonToActuatorData(String jsonData)
	{
		return fromJson(jsonData, ActuatorData.class);
	}
	
	/**
	 * Converts JSON to a new SensorData instance.
	 * 
	 * @param jsonData The JSON to convert.
	 * @return SensorData The new instance, or null if jsonData is null or empty.
	 */
	public SensorData jsonToSensorData(String jsonData)
	{
		return fromJson(jsonData, SensorData.class);
	}
	
	/**
	 * Converts JSON to a new SystemPerformanceData instance.
	 * 
	 * @param jsonData The JSON to convert.
	 * @return SystemPerformanceData The new instance, or null if jsonData is null or empty.
	 */
	public SystemPerformanceData jsonToSystemPerformanceData(String jsonData)
	{
		return fromJson(jsonData, SystemPerformanceData.class);
	}
	
	/**
	 * Converts JSON to a new SystemStateData instance.
	 * 
	 * @param jsonData The JSON to convert.
	 * @return SystemStateData The new instance, or null if jsonData is null or empty.
	 */
	public SystemStateData jsonToSystemStateData(String jsonData)
	{
		return fromJson(jsonData, SystemStateData.class);
	}
	
	
	// private methods
	
	/**
	 * Converts any object to JSON using the shared Gson instance.
	 * 
	 * @param obj The object to convert.
	 * @return String The JSON, or null if obj is null.
	 */
	private String toJson(Object obj)
	{
		if (obj == null) {
			_Logger.fine("Data is null. Returning null.");
			
			return null;
		}
		
		return this.gson.toJson(obj);
	}
	
	/**
	 * Converts JSON to a new instance of the given type using the shared Gson instance.
	 * 
	 * @param <T> The data container type.
	 * @param jsonData The JSON to convert.
	 * @param type The class to create.
	 * @return T The new instance, or null if jsonData is null or empty.
	 */
	private <T> T fromJson(String jsonData, Class<T> type)
	{
		if (jsonData == null || jsonData.trim().isEmpty()) {
			_Logger.warning("JSON data is empty or null. Returning null.");
			
			return null;
		}
		
		return this.gson.fromJson(jsonData, type);
	}
	
}
