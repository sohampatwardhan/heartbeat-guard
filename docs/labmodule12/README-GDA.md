# Gateway Device Application (Connected Devices)

## Lab Module 12 - Semester Project - GDA Components

Be sure to implement all the PIOT-GDA-* issues (requirements) listed at [PIOT-INF-12-001 - Lab Module 12](https://github.com/orgs/programming-the-iot/projects/1#column-10488565).

### Description

>[!NOTE]
> Include two full paragraphs describing your implementation approach by answering the questions listed below.

What does your implementation do? 

How does your implementation work?

### Code Repository and Branch

>[!NOTE]
> Be sure to include the branch (e.g. https://github.com/programming-the-iot/python-components/tree/alpha001).

URL: https://github.com/sohampatwardhan/gda-java-components/tree/labmodule12

### UML Design Diagram(s)

>[!NOTE]
> Include one or more UML designs representing your solution. It's expected each
> diagram you provide will look similar to, but not the same as, its counterpart in the
> book [Programming the IoT](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401/).


### Unit Tests Executed

>[!NOTE]
> TA's will execute your unit tests. You only need to list each test case below
> (e.g. ConfigUtilTest, DataUtilTest, etc). Be sure to include all previous tests, too,
> since you need to ensure you haven't introduced regressions.

Run with `mvn test -Dtest="programmingtheiot.unit.**.*Test,programmingtheiot.gda.**.Lab12*Test"` (also run in CI) – 45 tests:

- `ConfigUtilDefaultTest`
- `ConfigUtilCustomTest`
- `ResourceNameTest`
- `BaseIotDataTest`
- `SensorDataTest`
- `ActuatorDataTest`
- `SystemPerformanceDataTest`
- `TimeAndValuePayloadDataTest`
- `DataUtilTest`
- `SystemCpuUtilTaskTest`
- `SystemMemUtilTaskTest`
- `DeviceDataManagerHumidityTest` (Lab Module 10)
- `LedEnablementMessageListenerTest` (Lab Module 11)
- `Lab12FreshnessOfflineTest` (Lab Module 12)
- `Lab12TransportOfflineTest` (Lab Module 12)

### Integration Tests Executed

>[!NOTE]
> TA's will execute most of your integration tests using their own environment, with
> some exceptions (such as your cloud connectivity tests). In such cases, they'll review
> your code to ensure it's correct. As for the tests you execute, you only need to list each
> test case below (e.g. SensorSimAdapterManagerTest, DeviceDataManagerTest, etc.)

Lab Module 12 tests:

- Uninterrupted cloud run, December 17, 2026, 64 min 2 s (6:18:17–7:22:19 p.m. ET). The GDA received the CDA's data over MQTT with TLS, sent telemetry to Ubidots over HTTPS and received cloud commands over MQTT with TLS. Ubidots stored 55 points each for gateway CPU, memory and disk. The gateway logged 436 accepted HTTPS posts and no failed posts or MQTT reconnections. Its humidity rule triggered 14 humidifier commands (7 ON, 7 OFF), and it forwarded 7 complete LED ON/OFF cycles from the Ubidots power event. Details: [README-PROJECT-FINAL.md](README-PROJECT-FINAL.md).
- Two-device routing check: each simulated CDA received its own commands, and the gateway consumed acknowledgments from both.
- `MqttClientConnectorTest.testDeviceSpecificActuatorResponse`, run against a local Mosquitto broker in verbose mode on December 18, 2026 (also run in CI). A response published on `PIOT/constraineddevice001/ActuatorResponse` reached the GDA's listener through its `PIOT/+/ActuatorResponse` subscription, and publishing with `+` as the device ID was refused.
- `MqttClientConnectorTest.testMismatchedResponseLocationIsIgnored`, run against a local Mosquitto broker in verbose mode on December 18, 2026 (also run in CI). A response published on `PIOT/mismatchdevice001/ActuatorResponse` whose payload named `mismatchdevice002` never reached the GDA's listener, and a matching response sent after it on the same topic did.

Regression tests, run against a local Mosquitto broker in verbose mode on December 18, 2026 (also run in CI), with every broker log check found:

- `MqttClientConnectorTest`, including `testIncomingMessageCanPublishWithoutDeadlock`, which now sends its reading on a device topic
- `MqttClientControlPacketTest`
- `DeviceDataManagerNoCommsTest`

EOF.
