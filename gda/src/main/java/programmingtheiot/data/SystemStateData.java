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

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import programmingtheiot.common.ConfigConst;

/**
 * Convenience wrapper to store system state data, including location
 * information, action command, state data and a list of the following
 * data items:
 * <p>SystemPerformanceData
 * <p>SensorData
 * 
 */
public class SystemStateData extends BaseIotData implements Serializable
{
	// static
	
	
	// private var's
	
    
    
	// constructors
	
	/**
	 * Default. Uses the base class defaults (name, location ID and time stamp).
	 * 
	 */
	public SystemStateData()
	{
		super();
	}
	
	
	// public methods
	
	/**
	 * Adds a SensorData instance to the state. Optional – not implemented yet.
	 * 
	 * @param data The SensorData to add.
	 * @return boolean Always false for now.
	 */
	public boolean addSensorData(SensorData data)
	{
		return false;
	}
	
	/**
	 * Adds a SystemPerformanceData instance to the state. Optional – not implemented yet.
	 * 
	 * @param data The SystemPerformanceData to add.
	 * @return boolean Always false for now.
	 */
	public boolean addSystemPerformanceData(SystemPerformanceData data)
	{
		return false;
	}
	
	/**
	 * Returns the system state command. Optional – not implemented yet.
	 * 
	 * @return int Always 0 for now.
	 */
	public int getCommand()
	{
		return 0;
	}
	
	/**
	 * Returns the SensorData list. Optional – not implemented yet.
	 * 
	 * @return List Always null for now.
	 */
	public List<SensorData> getSensorDataList()
	{
		return null;
	}
	
	/**
	 * Returns the SystemPerformanceData list. Optional – not implemented yet.
	 * 
	 * @return List Always null for now.
	 */
	public List<SystemPerformanceData> getSystemPerformanceDataList()
	{
		return null;
	}
	
	/**
	 * Sets the system state command. Optional – not implemented yet.
	 * 
	 * @param actionCmd The command to set.
	 */
	public void setCommand(int actionCmd)
	{
	}
	
	/**
	 * Returns a string representation of this instance. This will invoke the base class
	 * {@link #toString()} method, then append the output from this call.
	 * 
	 * @return String The string representing this instance, returned in CSV 'key=value' format.
	 */
	public String toString()
	{
		StringBuilder sb = new StringBuilder(super.toString());
		
		sb.append(',');
		sb.append(ConfigConst.COMMAND_PROP).append('=').append(this.getCommand()).append(',');
		sb.append(ConfigConst.SENSOR_DATA_LIST_PROP).append('=').append(this.getSensorDataList()).append(',');
		sb.append(ConfigConst.SYSTEM_PERF_DATA_LIST_PROP).append('=').append(this.getSystemPerformanceDataList());
		
		return sb.toString();
	}
	
	
	// protected methods
	
	/**
	 * Copies the subclass fields from another SystemStateData. Optional –
	 * not implemented yet.
	 * 
	 * @param data The SystemStateData to copy from.
	 */
	protected void handleUpdateData(BaseIotData data)
	{
	}
	
}
