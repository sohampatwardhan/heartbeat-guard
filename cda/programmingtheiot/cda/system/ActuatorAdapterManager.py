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

from importlib import import_module

import programmingtheiot.common.ConfigConst as ConfigConst
from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.IDataMessageListener import IDataMessageListener

from programmingtheiot.data.ActuatorData import ActuatorData

from programmingtheiot.cda.sim.HvacActuatorSimTask import HvacActuatorSimTask
from programmingtheiot.cda.sim.BaseActuatorSimTask import BaseActuatorSimTask
from programmingtheiot.cda.sim.HumidifierActuatorSimTask import HumidifierActuatorSimTask

class ActuatorAdapterManager(object):
	"""
	Manages the CDA's actuator tasks. Validates incoming ActuatorData
	commands (not a response, and addressed to this device's location ID),
	dispatches each to the matching actuator by type ID, and passes the
	resulting response to the IDataMessageListener. Uses simulated
	actuators, or SenseHAT emulator actuators (humidifier, HVAC, and LED
	display) when enableEmulator is True.

	"""

	def __init__(self, dataMsgListener: IDataMessageListener = None):
		"""
		Constructor. Reads the simulator / emulator flags and the location ID
		from the ConstrainedDevice configuration section, then initializes
		the actuator tasks. Only useEmulator picks the task type; useSimulator
		is read to match the config but isn't used yet.

		@param dataMsgListener Optional listener for actuator responses.
		"""
		self.dataMsgListener = dataMsgListener

		self.configUtil = ConfigUtil()

		self.useSimulator = \
			self.configUtil.getBoolean( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_SIMULATOR_KEY)
		self.useEmulator  = \
			self.configUtil.getBoolean( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_EMULATOR_KEY)
		self.locationID   = \
			self.configUtil.getProperty( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.DEVICE_LOCATION_ID_KEY, defaultVal = ConfigConst.NOT_SET)

		self.humidifierActuator = None
		self.hvacActuator       = None
		self.ledDisplayActuator = None

		self._initEnvironmentalActuationTasks()

	def sendActuatorCommand(self, data: ActuatorData) -> ActuatorData:
		"""
		Dispatches an actuation command to the matching actuator task.
		Responses and commands for a different location ID are ignored.

		@param data The ActuatorData command.
		@return ActuatorData The actuator's response, or None if ignored.
		"""
		if data and not data.isResponseFlagEnabled():
			if data.getLocationID() == self.locationID:
				logging.info("Actuator command received for location ID %s. Processing...", str(data.getLocationID()))

				aType = data.getTypeID()
				responseData = None

				if aType == ConfigConst.HUMIDIFIER_ACTUATOR_TYPE and self.humidifierActuator:
					responseData = self.humidifierActuator.updateActuator(data)
				elif aType == ConfigConst.HVAC_ACTUATOR_TYPE and self.hvacActuator:
					responseData = self.hvacActuator.updateActuator(data)
				elif aType == ConfigConst.LED_DISPLAY_ACTUATOR_TYPE and self.ledDisplayActuator:
					responseData = self.ledDisplayActuator.updateActuator(data)
				else:
					logging.warning("No valid actuator type. Ignoring actuation for type: %s", data.getTypeID())

				if responseData and self.dataMsgListener:
					self.dataMsgListener.handleActuatorCommandResponse(responseData)

				return responseData
			else:
				logging.warning("Location ID doesn't match. Ignoring actuation: (me) %s != (you) %s", str(self.locationID), str(data.getLocationID()))
		else:
			logging.warning("Actuator request received. Message is empty or response. Ignoring.")

		return None

	def setDataMessageListener(self, listener: IDataMessageListener) -> bool:
		"""
		Sets the listener that receives actuator responses.

		@param listener The IDataMessageListener instance.
		@return bool True if the listener was set; False if invalid.
		"""
		if listener:
			self.dataMsgListener = listener
			return True

		return False

	def _initEnvironmentalActuationTasks(self):
		"""
		Creates the humidifier and HVAC simulator tasks when not using the
		emulator. When using the emulator, dynamically loads the humidifier,
		HVAC, and LED display SenseHAT emulator tasks, so pisense is only
		imported in that mode.
		"""
		if not self.useEmulator:
			logging.info("ActuatorAdapterManager using simulated actuators.")

			self.humidifierActuator = HumidifierActuatorSimTask()
			self.hvacActuator = HvacActuatorSimTask()
			if self.configUtil.getBoolean(ConfigConst.CONSTRAINED_DEVICE, "enableEnergyHeartbeat"):
				self.ledDisplayActuator = BaseActuatorSimTask(
					name=ConfigConst.LED_ACTUATOR_NAME,
					typeID=ConfigConst.LED_DISPLAY_ACTUATOR_TYPE,
					simpleName="LED")
		else:
			logging.info("ActuatorAdapterManager using SenseHAT emulator actuators.")

			hueModule = import_module('programmingtheiot.cda.emulated.HumidifierEmulatorTask', 'HumidifierEmulatorTask')
			hueClazz  = getattr(hueModule, 'HumidifierEmulatorTask')
			self.humidifierActuator = hueClazz()

			hveModule = import_module('programmingtheiot.cda.emulated.HvacEmulatorTask', 'HvacEmulatorTask')
			hveClazz  = getattr(hveModule, 'HvacEmulatorTask')
			self.hvacActuator       = hveClazz()

			leModule  = import_module('programmingtheiot.cda.emulated.LedDisplayEmulatorTask', 'LedDisplayEmulatorTask')
			leClazz   = getattr(leModule, 'LedDisplayEmulatorTask')
			self.ledDisplayActuator = leClazz()
