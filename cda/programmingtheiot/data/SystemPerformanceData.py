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

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.data.BaseIotData import BaseIotData

class SystemPerformanceData(BaseIotData):
	"""
	Data container for device system performance telemetry: CPU,
	memory, and (optionally) disk utilization percentages.

	"""

	def __init__(self, d = None):
		"""
		Constructor. Uses ConfigConst.SYSTEM_PERF_MSG as the name and
		ConfigConst.SYSTEM_PERF_TYPE as the type ID.

		@param d Optional dict used to initialize the base properties.
		"""
		super(SystemPerformanceData, self).__init__(name = ConfigConst.SYSTEM_PERF_MSG, typeID = ConfigConst.SYSTEM_PERF_TYPE, d = d)

		self.cpuUtil = ConfigConst.DEFAULT_VAL
		self.diskUtil = ConfigConst.DEFAULT_VAL
		self.memUtil = ConfigConst.DEFAULT_VAL

	def getCpuUtilization(self) -> float:
		"""
		Returns the CPU utilization percentage.

		@return float
		"""
		return self.cpuUtil

	def getDiskUtilization(self) -> float:
		"""
		Returns the disk utilization percentage.

		@return float
		"""
		return self.diskUtil

	def getMemoryUtilization(self) -> float:
		"""
		Returns the memory utilization percentage.

		@return float
		"""
		return self.memUtil

	def setCpuUtilization(self, cpuUtil):
		"""
		Sets the CPU utilization percentage and updates the time stamp.

		@param cpuUtil The CPU utilization value.
		"""
		self.cpuUtil = cpuUtil
		self.updateTimeStamp()

	def setDiskUtilization(self, diskUtil):
		"""
		Sets the disk utilization percentage and updates the time stamp.

		@param diskUtil The disk utilization value.
		"""
		self.diskUtil = diskUtil
		self.updateTimeStamp()

	def setMemoryUtilization(self, memUtil):
		"""
		Sets the memory utilization percentage and updates the time stamp.

		@param memUtil The memory utilization value.
		"""
		self.memUtil = memUtil
		self.updateTimeStamp()

	def __str__(self):
		"""
		Returns a string representation of this instance, including
		its CPU, disk, and memory utilization.

		@return str
		"""
		return '{},{}={},{}={},{}={}'.format(
			super(SystemPerformanceData, self).__str__(),
			ConfigConst.CPU_UTIL_PROP, self.cpuUtil,
			ConfigConst.DISK_UTIL_PROP, self.diskUtil,
			ConfigConst.MEM_UTIL_PROP, self.memUtil)

	def _handleUpdateData(self, data):
		"""
		Copies the utilization values from another SystemPerformanceData
		instance. Invoked by BaseIotData.updateData(); other types are ignored.

		@param data The SystemPerformanceData instance to copy from.
		"""
		if data and isinstance(data, SystemPerformanceData):
			self.cpuUtil = data.getCpuUtilization()
			self.diskUtil = data.getDiskUtilization()
			self.memUtil = data.getMemoryUtilization()
