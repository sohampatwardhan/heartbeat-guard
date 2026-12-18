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
import random

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.data.SensorData import SensorData
from programmingtheiot.cda.sim.SensorDataGenerator import SensorDataSet

class BaseSensorSimTask():
	"""
	Base class for simulated sensors. Generates SensorData either from a
	pre-generated SensorDataSet (cycling through its entries) or, when no
	data set is provided, from a uniform random value between minVal and maxVal.

	"""

	DEFAULT_MIN_VAL = ConfigConst.DEFAULT_VAL
	DEFAULT_MAX_VAL = 100.0

	def __init__(self, name = ConfigConst.NOT_SET, typeID: int = ConfigConst.DEFAULT_SENSOR_TYPE, dataSet: SensorDataSet = None, minVal: float = DEFAULT_MIN_VAL, maxVal: float = DEFAULT_MAX_VAL):
		"""
		Constructor.

		@param name The sensor name applied to each generated SensorData.
		@param typeID The sensor type ID applied to each generated SensorData.
		@param dataSet Optional SensorDataSet; if None, the randomizer is used.
		@param minVal The randomizer's lower bound.
		@param maxVal The randomizer's upper bound.
		"""
		self.dataSet = dataSet
		self.name = name
		self.typeID = typeID
		self.dataSetIndex = 0
		self.useRandomizer = False
		self.minVal = minVal
		self.maxVal = maxVal

		self.latestSensorData = None

		if not self.dataSet:
			self.useRandomizer = True

	def generateTelemetry(self) -> SensorData:
		"""
		Creates a new SensorData instance with the next simulated value and
		stores it as the latest reading. Data set entries are consumed in
		order. The index wraps to 0 once it reaches the second-to-last
		entry (the book's check), so the last entry is never used.

		@return SensorData
		"""
		sensorData = SensorData(typeID = self.getTypeID(), name = self.getName())
		sensorVal = ConfigConst.DEFAULT_VAL

		if self.useRandomizer:
			sensorVal = random.uniform(self.minVal, self.maxVal)
		else:
			sensorVal = self.dataSet.getDataEntry(index = self.dataSetIndex)
			self.dataSetIndex = self.dataSetIndex + 1

			if self.dataSetIndex >= self.dataSet.getDataEntryCount() - 1:
				self.dataSetIndex = 0

		sensorData.setValue(sensorVal)

		self.latestSensorData = sensorData

		return self.latestSensorData

	def getTelemetryValue(self) -> float:
		"""
		Returns the latest simulated value, generating telemetry first if
		no reading exists yet.

		@return float
		"""
		if not self.latestSensorData:
			self.generateTelemetry()

		return self.latestSensorData.getValue()

	def getLatestTelemetry(self) -> SensorData:
		"""
		Returns the most recently generated SensorData instance (or None).

		@return SensorData
		"""
		return self.latestSensorData

	def getName(self) -> str:
		"""
		Returns the sensor name.

		@return str
		"""
		return self.name

	def getTypeID(self) -> int:
		"""
		Returns the sensor type ID.

		@return int
		"""
		return self.typeID
