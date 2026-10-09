#####
# 
# This class is part of the Programming the Internet of Things
# project, and is available via the MIT License, which can be
# found in the LICENSE file at the top level of this repository.
# 
# You may find it more helpful to your design to adjust the
# functionality, constants and interfaces (if there are any)
# provided within in order to meet the needs of your specific
# Programming the Internet of Things project.
# 

import logging

from apscheduler.schedulers.background import BackgroundScheduler

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.IDataMessageListener import IDataMessageListener

from programmingtheiot.cda.system.SystemCpuUtilTask import SystemCpuUtilTask
from programmingtheiot.cda.system.SystemMemUtilTask import SystemMemUtilTask

from programmingtheiot.data.SystemPerformanceData import SystemPerformanceData

class SystemPerformanceManager(object):
	"""
	Manages collection of system performance telemetry (CPU and memory)
	on a scheduled interval for the Constrained Device App (CDA).

	"""

	def __init__(self):
		"""
		Constructor. Reads the poll rate and device location ID from the
		configuration file, initializes the data message listener, and
		creates the scheduler job and the CPU / memory utilization tasks.
		"""
		configUtil = ConfigUtil()

		self.pollRate = \
			configUtil.getInteger( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.POLL_CYCLES_KEY, defaultVal = ConfigConst.DEFAULT_POLL_CYCLES)

		self.locationID = \
			configUtil.getProperty( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.DEVICE_LOCATION_ID_KEY, defaultVal = ConfigConst.NOT_SET)

		if self.pollRate <= 0:
			self.pollRate = ConfigConst.DEFAULT_POLL_CYCLES

		self.dataMsgListener = None

		# up to two overlapping runs (the book's setting; a slow CPU sample
		# shouldn't block the next poll), coalesce missed runs, and allow a
		# 15 s misfire grace period
		self.scheduler = BackgroundScheduler()
		self.scheduler.add_job( \
			self.handleTelemetry, 'interval', seconds = self.pollRate, \
			max_instances = 2, coalesce = True, misfire_grace_time = 15)

		self.cpuUtilTask = SystemCpuUtilTask()
		self.memUtilTask = SystemMemUtilTask()

	def handleTelemetry(self):
		"""
		Polls the CPU and memory utilization tasks, logs their values, and
		passes them to the data message listener as SystemPerformanceData.
		Invoked by the scheduler on the configured poll interval.
		"""
		cpuUtilPct = self.cpuUtilTask.getTelemetryValue()
		memUtilPct = self.memUtilTask.getTelemetryValue()

		logging.debug('CPU utilization is %s percent, and memory utilization is %s percent.', str(cpuUtilPct), str(memUtilPct))

		sysPerfData = SystemPerformanceData()
		# BaseIotData already sets this from the config; set it again so
		# the manager's location ID is used if the two ever differ
		sysPerfData.setLocationID(self.locationID)
		sysPerfData.setCpuUtilization(cpuUtilPct)
		sysPerfData.setMemoryUtilization(memUtilPct)

		if self.dataMsgListener:
			self.dataMsgListener.handleSystemPerformanceMessage(data = sysPerfData)

	def setDataMessageListener(self, listener: IDataMessageListener) -> bool:
		"""
		Sets the data message listener for this manager.

		@param listener The listener that receives each SystemPerformanceData.
		@return bool True if the listener was set; False if it was None.
		"""
		if listener:
			self.dataMsgListener = listener
			return True

		return False

	def startManager(self):
		"""
		Starts the manager and its scheduler so telemetry is collected on the poll interval.
		"""
		logging.info("Starting SystemPerformanceManager...")

		if not self.scheduler.running:
			self.scheduler.start()
			logging.info("Started SystemPerformanceManager.")
		else:
			logging.warning("SystemPerformanceManager scheduler already started. Ignoring.")

	def stopManager(self):
		"""
		Stops the manager and shuts down its scheduler.
		"""
		logging.info("Stopping SystemPerformanceManager...")

		try:
			self.scheduler.shutdown()
			logging.info("Stopped SystemPerformanceManager.")
		except:
			logging.warning("SystemPerformanceManager scheduler already stopped. Ignoring.")
