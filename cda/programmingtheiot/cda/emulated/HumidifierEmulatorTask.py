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

from time import sleep

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.cda.sim.BaseActuatorSimTask import BaseActuatorSimTask

from pisense import SenseHAT

class HumidifierEmulatorTask(BaseActuatorSimTask):
	"""
	Emulated humidifier actuator. Since the Sense-Emu emulator has no humidifier,
	actuation is shown by scrolling an ON / OFF message across the SenseHAT
	LED matrix (via pisense).

	"""

	def __init__(self):
		"""
		Constructor. Configures the humidifier name, type ID, and simple name,
		then creates the SenseHAT instance in emulation mode when
		enableEmulator is True in the ConstrainedDevice configuration section
		(otherwise pisense talks directly to the SenseHAT hardware).
		"""
		super( \
			HumidifierEmulatorTask, self).__init__( \
				name = ConfigConst.HUMIDIFIER_ACTUATOR_NAME, \
				typeID = ConfigConst.HUMIDIFIER_ACTUATOR_TYPE, \
				simpleName = "HUMIDIFIER")

		enableEmulation = \
			ConfigUtil().getBoolean( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_EMULATOR_KEY)

		self.sh = SenseHAT(emulate = enableEmulation)

	def _activateActuator(self, val: float = ConfigConst.DEFAULT_VAL, stateData: str = None) -> int:
		"""
		Scrolls 'HUMIDIFIER ON: <val>%' across the LED matrix. Blocks until
		the text finishes scrolling.

		@param val The actuation activation value to display.
		@param stateData Unused.
		@return int 0 on success; -1 if no LED screen is available.
		"""
		if self.sh.screen:
			msg = self.getSimpleName() + ' ON: ' + str(val) + '%'
			self.sh.screen.scroll_text(msg)
			return 0
		else:
			logging.warning("No SenseHAT LED screen instance to write.")
			return -1

	def _deactivateActuator(self, val: float = ConfigConst.DEFAULT_VAL, stateData: str = None) -> int:
		"""
		Scrolls 'HUMIDIFIER OFF' across the LED matrix, then clears it.

		@param val Unused.
		@param stateData Unused.
		@return int 0 on success; -1 if no LED screen is available.
		"""
		if self.sh.screen:
			msg = self.getSimpleName() + ' OFF'
			self.sh.screen.scroll_text(msg)

			# optional pause before clearing the display; note this blocks the caller
			sleep(5)

			self.sh.screen.clear()
			return 0
		else:
			logging.warning("No SenseHAT LED screen instance to clear / close.")
			return -1
