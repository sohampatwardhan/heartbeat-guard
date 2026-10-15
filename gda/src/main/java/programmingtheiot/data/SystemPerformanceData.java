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

import programmingtheiot.common.ConfigConst;

/**
 * Data container for system performance telemetry: CPU, disk and memory
 * utilization.
 * <p>
 * Field names match the CDA's Python SystemPerformanceData – the JSON from
 * either app maps onto the other's container.
 */
public class SystemPerformanceData extends BaseIotData implements Serializable
{
	// static
	
	private static final long serialVersionUID = 6120548817634908325L;
	
	// private var's
	
	private float cpuUtil  = ConfigConst.DEFAULT_VAL;
	private float diskUtil = ConfigConst.DEFAULT_VAL;
	private float memUtil  = ConfigConst.DEFAULT_VAL;
	
	// constructors
	
	/**
	 * Default. Sets the name to {@link ConfigConst#SYS_PERF_DATA}.
	 * 
	 */
	public SystemPerformanceData()
	{
		super();
		
		super.setName(ConfigConst.SYS_PERF_DATA);
	}
	
	
	// public methods
	
	/**
	 * Returns the CPU utilization.
	 * 
	 * @return float The CPU utilization. Default is {@link ConfigConst#DEFAULT_VAL}.
	 */
	public float getCpuUtilization()
	{
		return this.cpuUtil;
	}
	
	/**
	 * Returns the disk utilization.
	 * 
	 * @return float The disk utilization. Default is {@link ConfigConst#DEFAULT_VAL}.
	 */
	public float getDiskUtilization()
	{
		return this.diskUtil;
	}
	
	/**
	 * Returns the memory utilization.
	 * 
	 * @return float The memory utilization. Default is {@link ConfigConst#DEFAULT_VAL}.
	 */
	public float getMemoryUtilization()
	{
		return this.memUtil;
	}
	
	/**
	 * Sets the CPU utilization and updates the time stamp.
	 * 
	 * @param val The CPU utilization to set.
	 */
	public void setCpuUtilization(float val)
	{
		updateTimeStamp();
		this.cpuUtil = val;
	}
	
	/**
	 * Sets the disk utilization and updates the time stamp.
	 * 
	 * @param val The disk utilization to set.
	 */
	public void setDiskUtilization(float val)
	{
		updateTimeStamp();
		this.diskUtil = val;
	}
	
	/**
	 * Sets the memory utilization and updates the time stamp.
	 * 
	 * @param val The memory utilization to set.
	 */
	public void setMemoryUtilization(float val)
	{
		updateTimeStamp();
		this.memUtil = val;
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
		sb.append(ConfigConst.CPU_UTIL_PROP).append('=').append(this.getCpuUtilization()).append(',');
		sb.append(ConfigConst.DISK_UTIL_PROP).append('=').append(this.getDiskUtilization()).append(',');
		sb.append(ConfigConst.MEM_UTIL_PROP).append('=').append(this.getMemoryUtilization());
		
		return sb.toString();
	}
	
	
	// protected methods
	
	/**
	 * Copies the CPU, disk and memory utilization from another
	 * SystemPerformanceData. Anything else is ignored.
	 * 
	 * @param data The SystemPerformanceData to copy from.
	 */
	protected void handleUpdateData(BaseIotData data)
	{
		if (data instanceof SystemPerformanceData) {
			SystemPerformanceData spData = (SystemPerformanceData) data;
			
			this.setCpuUtilization(spData.getCpuUtilization());
			this.setDiskUtilization(spData.getDiskUtilization());
			this.setMemoryUtilization(spData.getMemoryUtilization());
		}
	}
	
}
