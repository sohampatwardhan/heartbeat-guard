"""Offline checks of the synthetic power stream."""
import unittest
from programmingtheiot.cda.sim.EnergyHeartbeatSensor import EnergyHeartbeatSensor


class PowerHeartbeatTest(unittest.TestCase):
    def test_profile_wraps_without_restarting_sequence(self):
        sensor = EnergyHeartbeatSensor()
        samples = [sensor.generateTelemetry() for _ in range(9)]
        self.assertEqual([s.getValue() for s in samples],
                         [105, 118, 131, 149, 167, 153, 138, 120, 105])
        self.assertEqual([s.heartbeatSequence for s in samples], list(range(1, 10)))
        self.assertEqual(len({s.heartbeatSession for s in samples}), 1)
        self.assertEqual(sensor.getName(), "power-watts")

    def test_new_instance_gets_own_session(self):
        first = EnergyHeartbeatSensor().generateTelemetry()
        second = EnergyHeartbeatSensor().generateTelemetry()
        self.assertNotEqual(first.heartbeatSession, second.heartbeatSession)
        self.assertEqual(second.heartbeatSequence, 1)


class SimulatedLedTest(unittest.TestCase):
    """Checks the same non-hardware actuator mode used in the Lab 12 run."""

    def test_cloud_style_led_commands_return_on_and_off_responses(self):
        from unittest.mock import patch
        from programmingtheiot.cda.system.ActuatorAdapterManager import ActuatorAdapterManager
        from programmingtheiot.common import ConfigConst
        from programmingtheiot.common.ConfigUtil import ConfigUtil
        from programmingtheiot.data.ActuatorData import ActuatorData

        def flags(_, section, key):
            return key in (ConfigConst.ENABLE_SIMULATOR_KEY, "enableEnergyHeartbeat")

        with patch.object(ConfigUtil, "getBoolean", flags):
            manager = ActuatorAdapterManager()
        self.assertIsNotNone(manager.ledDisplayActuator)

        for command in (ConfigConst.COMMAND_ON, ConfigConst.COMMAND_OFF):
            with self.subTest(command=command):
                data = ActuatorData(typeID=ConfigConst.LED_DISPLAY_ACTUATOR_TYPE,
                                    name=ConfigConst.LED_ACTUATOR_NAME)
                data.setLocationID(manager.locationID)
                data.setCommand(command)
                data.setStateData("Cloud LED simulator test")
                response = manager.sendActuatorCommand(data)
                self.assertIsNotNone(response)
                self.assertTrue(response.isResponseFlagEnabled())
                self.assertEqual(response.getCommand(), command)
