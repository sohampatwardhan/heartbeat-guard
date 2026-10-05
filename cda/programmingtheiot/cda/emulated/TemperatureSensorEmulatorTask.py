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

from programmingtheiot.data.SensorData import SensorData

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.cda.sim.BaseSensorSimTask import BaseSensorSimTask

from pisense import SenseHAT

class TemperatureSensorEmulatorTask(BaseSensorSimTask):
	"""
	Emulated temperature sensor. Reads the current temperature value from the
	SenseHAT (via pisense) on each telemetry call, either from the Sense-Emu
	emulator or from real SenseHAT hardware, depending on the configured
	enableEmulator flag.

	"""

	def __init__(self):
		"""
		Constructor. Configures the temperature sensor name and type ID, then
		creates the SenseHAT instance in emulation mode when enableEmulator
		is True in the ConstrainedDevice configuration section (otherwise
		pisense talks directly to the SenseHAT hardware).
		"""
		super( \
			TemperatureSensorEmulatorTask, self).__init__( \
				name = ConfigConst.TEMP_SENSOR_NAME, \
				typeID = ConfigConst.TEMP_SENSOR_TYPE)

		enableEmulation = \
			ConfigUtil().getBoolean( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_EMULATOR_KEY)

		self.sh = SenseHAT(emulate = enableEmulation)

	def generateTelemetry(self) -> SensorData:
		"""
		Creates a new SensorData instance with the current temperature reading
		from the SenseHAT and stores it as the latest reading.

		@return SensorData
		"""
		sensorData = SensorData(name = self.getName(), typeID = self.getTypeID())
		sensorVal  = self.sh.environ.temperature

		sensorData.setValue(sensorVal)
		self.latestSensorData = sensorData

		return sensorData
