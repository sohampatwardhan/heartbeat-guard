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
import java.lang.management.OperatingSystemMXBean;

import programmingtheiot.common.ConfigConst;


/** System utilization task that retrieves the system CPU load. */
public class SystemCpuUtilTask extends BaseSystemUtilTask
{
	// constructors

	/** Default constructor. */
	public SystemCpuUtilTask()
	{
		super(ConfigConst.CPU_UTIL_NAME, ConfigConst.CPU_UTIL_TYPE);
	}


	// public methods

	/**
	 * Returns the system load average for the last minute, as reported
	 * by OperatingSystemMXBean.
	 * 
	 * Returns a negative value if unavailable on this platform.
	 *
	 * @return float
	 */
	@Override
	public float getTelemetryValue()
	{
		OperatingSystemMXBean mxBean = ManagementFactory.getOperatingSystemMXBean();
		double cpuUtil = mxBean.getSystemLoadAverage();

		return (float) cpuUtil;
	}
	
}
