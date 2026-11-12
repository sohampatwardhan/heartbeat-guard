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

from programmingtheiot.data.SensorData import SensorData

class TemperatureI2cSensorAdapterTask():
	"""
	Shell representation of class for student implementation.
	
	"""

	def __init__(self):
		"""
		Constructor for TemperatureI2cSensorAdapterTask. Not implemented: it
		is for reading a real I2C temperature sensor, and this CDA uses the
		emulator instead.
		"""
		pass
	
	def generateTelemetry(self) -> SensorData:
		"""
		Reads the sensor and returns a SensorData. Not implemented.
		
		@return SensorData The new reading (always None here, as it is a shell).
		"""
		pass
	
	def getTelemetryValue(self) -> float:
		"""
		Returns the latest sensor value. Not implemented.
		
		@return float The latest value (always None here, as it is a shell).
		"""
		pass
	