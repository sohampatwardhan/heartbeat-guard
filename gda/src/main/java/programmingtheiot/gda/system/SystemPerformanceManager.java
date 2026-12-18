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

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import java.util.logging.Logger;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.SystemPerformanceData;

/**
 * Manages collection of system performance telemetry (CPU and memory)
 * on a scheduled interval for the Gateway Device App (GDA). Each reading
 * is sent to the data message listener as SystemPerformanceData.
 *
 */
public class SystemPerformanceManager
{
	// static

	private static final Logger _Logger =
		Logger.getLogger(SystemPerformanceManager.class.getName());


	// private var's

	private int pollRate = ConfigConst.DEFAULT_POLL_CYCLES;

	private ScheduledExecutorService schedExecSvc = null;
	private SystemCpuUtilTask sysCpuUtilTask = null;
	private SystemMemUtilTask sysMemUtilTask = null;

	private Runnable taskRunner = null;
	private boolean isStarted = false;

	private String locationID = ConfigConst.NOT_SET;
	private IDataMessageListener dataMsgListener = null;


	// constructors

	/**
	 * Default. Reads the poll rate and location ID from configuration and
	 * initializes the scheduler and the CPU / memory utilization tasks.
	 */
	public SystemPerformanceManager()
	{
		this.pollRate =
			ConfigUtil.getInstance().getInteger(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.POLL_CYCLES_KEY, ConfigConst.DEFAULT_POLL_CYCLES);

		if (this.pollRate <= 0) {
			this.pollRate = ConfigConst.DEFAULT_POLL_CYCLES;
		}

		// the issue's sample uses LOCATION_ID_PROP ("locationID"), but the
		// config key is deviceLocationID – using that one picks up the real value
		this.locationID =
			ConfigUtil.getInstance().getProperty(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.DEVICE_LOCATION_ID_KEY, ConfigConst.NOT_SET);

		this.schedExecSvc   = Executors.newScheduledThreadPool(1);
		this.sysCpuUtilTask = new SystemCpuUtilTask();
		this.sysMemUtilTask = new SystemMemUtilTask();

		this.taskRunner = () -> {
			this.handleTelemetry();
		};
	}


	// public methods

	/**
	 * Retrieves the current CPU and memory utilization values, logs them and
	 * passes them to the data message listener (if set) as SystemPerformanceData.
	 */
	public void handleTelemetry()
	{
		float cpuUtil = this.sysCpuUtilTask.getTelemetryValue();
		float memUtil = this.sysMemUtilTask.getTelemetryValue();

		_Logger.info("CPU utilization: " + cpuUtil + ", Mem utilization: " + memUtil);

		SystemPerformanceData spd = new SystemPerformanceData();
		spd.setLocationID(this.locationID);
		spd.setCpuUtilization(cpuUtil);
		spd.setMemoryUtilization(memUtil);
		// Report the filesystem volume used by the running gateway process.
		java.io.File storage = new java.io.File(".");
		long total = storage.getTotalSpace();
		if (total > 0) {
			spd.setDiskUtilization((float) (100.0 * (total - storage.getFreeSpace()) / total));
		}

		if (this.dataMsgListener != null) {
			this.dataMsgListener.handleSystemPerformanceMessage(
				ResourceNameEnum.GDA_SYSTEM_PERF_MSG_RESOURCE, spd);
		}
	}

	/**
	 * Sets the data message listener for this manager. A null listener is ignored.
	 *
	 * @param listener The listener that receives each SystemPerformanceData.
	 */
	public void setDataMessageListener(IDataMessageListener listener)
	{
		if (listener != null) {
			this.dataMsgListener = listener;
		}
	}

	/**
	 * Starts the manager and schedules telemetry collection at the poll interval.
	 *
	 * @return boolean True if started (or already running).
	 */
	public boolean startManager()
	{
		if (! this.isStarted) {
			_Logger.info("SystemPerformanceManager is starting...");

			ScheduledFuture<?> futureTask =
				this.schedExecSvc.scheduleAtFixedRate(this.taskRunner, 1L, this.pollRate, TimeUnit.SECONDS);

			this.isStarted = true;
		} else {
			_Logger.info("SystemPerformanceManager is already started.");
		}

		return this.isStarted;
	}

	/**
	 * Stops the manager and shuts down the telemetry scheduler.
	 *
	 * @return boolean True once stopped.
	 */
	public boolean stopManager()
	{
		this.schedExecSvc.shutdown();
		this.isStarted = false;

		_Logger.info("SystemPerformanceManager is stopped.");

		return true;
	}
	
}
