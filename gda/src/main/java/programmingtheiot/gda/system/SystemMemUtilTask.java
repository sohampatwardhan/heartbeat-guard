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

package programmingtheiot.gda.system;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;

import programmingtheiot.common.ConfigConst;

/** System utilization task that retrieves JVM heap memory utilization. */
public class SystemMemUtilTask extends BaseSystemUtilTask
{
	// constructors

	/** Default constructor. */
	public SystemMemUtilTask()
	{
		super(ConfigConst.MEM_UTIL_NAME, ConfigConst.MEM_UTIL_TYPE);
	}


	// public methods

	/**
	 * Retrieves the current JVM heap memory usage and calculates the utilization percentage.
	 * 
	 * @return float
	 */
	@Override
	public float getTelemetryValue()
	{
		MemoryUsage memUsage = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
		double memUsed = (double) memUsage.getUsed();
		double memMax  = (double) memUsage.getMax();

		double memUtil = (memUsed / memMax) * 100.0d;

		return (float) memUtil;
	}
	
}
