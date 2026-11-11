# Gateway Device App

[![CI](https://github.com/sohampatwardhan/gda-java-components/actions/workflows/ci.yml/badge.svg)](https://github.com/sohampatwardhan/gda-java-components/actions/workflows/ci.yml)
[![Java 11+](https://img.shields.io/badge/Java-11%2B-blue)](pom.xml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Java gateway for a small IoT system. It sits between a constrained device and a cloud MQTT broker. This repository is my Gateway Device Application (GDA) for **TELE 6530 Connected Devices** at Northeastern University, taught by Andrew D. King and based on his book *[Programming the Internet of Things](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401)* (O'Reilly).

The GDA is the middle tier. A Python Constrained Device App (CDA) collects sensor and system-performance data. This app receives that data, can hand an actuation command back, and can publish the same readings to a cloud MQTT broker. The CDA lives in a separate repository and is not modified here. The cloud flag in the committed config is off, and no cloud credentials are stored here.

**This branch is Lab Module 11.** It adds a cloud MQTT client on top of the Lab 10 edge logic. The client is in the tree. It is not pointed at a real cloud account, and `enableCloudClient` stays `False`.

```mermaid
---
config:
  layout: elk
---
flowchart LR
  CDA["CDA\nPython device"]
  BR["MQTT broker"]
  GDA["GDA\nthis repo"]
  CDA -->|publish telemetry| BR
  BR -->|deliver| GDA
  GDA -->|publish command| BR
  BR -->|deliver| CDA
  CDA -->|CoAP PUT| GDA
  GDA -->|CoAP GET / OBSERVE| CDA
  GDA -.->|cloud MQTT, flag off| CL["Cloud broker"]
```

## Highlights

- Java 11, built with Maven. GitHub Actions runs the unit tests on Temurin 21, and a second job runs the MQTT integration tests against Mosquitto.
- MQTT with Eclipse Paho (Labs 07 and 10): connect, publish, subscribe, and a listener per CDA topic. TLS is implemented and used only when `enableCrypt` is true and the PEM file named by `certFile` exists. The committed config leaves encryption off, and no certificate is in the repo, so that path was not exercised.
- CoAP server with Eclipse Californium 3.14 (Lab 08). Every `ResourceNameEnum` entry is a resource. Three of them have their own handler for the CDA:
  - `PIOT/ConstrainedDevice/SensorMsg` accepts a sensor reading (PUT).
  - `PIOT/ConstrainedDevice/SystemPerfMsg` accepts a system-performance reading (PUT).
  - `PIOT/ConstrainedDevice/ActuatorCmd` returns the current command as JSON (GET) and can notify observers.
  - The other twelve use `GenericCoapResourceHandler`, which answers GET with `GET successful.` and the other methods with 4.05.
- JSON in and out through Gson (`DataUtil`).
- Cloud MQTT client (Lab 11). `CloudClientConnector` publishes time-and-value points and subscribes for an LED command, using the same Paho client pointed at `[Cloud.GatewayService]`. `enableCloudClient` is `False` in the committed config.
- One orchestration class, `DeviceDataManager`, owns the sampler and the three connections (MQTT, the CoAP server and the cloud client). Each one is created only when its `enable*` flag is true.

The humidity rule (Lab 10) watches `SensorData` whose type is the humidity sensor. If the value stays under the floor or over the ceiling for `humidityMaxTimePastThreshold` seconds, `DeviceDataManager` sends a humidifier ON or OFF command. The command goes out on MQTT and, when the CoAP server is running, through the actuator resource's observers.

The cloud client (Lab 11) publishes sensor and system-performance points and can subscribe for an LED command. It is off unless `enableCloudClient` is true. Optional DTLS for CoAP (`PIOT-GDA-10-004`) is marked optional and incomplete on the exercise card and is not implemented. The extra cloud cards (`PIOT-GDA-11-005` through `11-007`, the factory and the Ubidots- and AWS-specific connectors) are marked additional and are not implemented. The performance cards and a live CDA were not run.

## Getting started

Requirements: JDK 11 or newer, Maven, and a checkout of this repository. The process working directory must be the repository root so `config/PiotConfig.props` is found.

```bash
mvn -B test -Dtest="programmingtheiot.unit.**.*Test"
mvn -B package -DskipTests
java -jar target/gateway-device-app-0.0.1-jar-with-dependencies.jar
```

Pass `-c path/to/file` to use a different config file. With the committed config the process runs for about 60 seconds and exits. Set `enableRunForever = True` under `[GatewayDevice]` to keep it up. That flag is not set in the committed file.

A local MQTT broker on `localhost:1883` is required only if `enableMqttClient` is true, which it is in the committed config. The CoAP server stays off until `enableCoapServer` is set to `True`. No certificates or passwords belong in `PiotConfig.props`. Put those in the files named by `credFile` and `certFile` under `cred/` and `cert/`, which git ignores.

## What is implemented

| Lab | GDA work | This branch |
| --- | --- | --- |
| 01 | Project setup | In `default` |
| 02 | System performance sampling | In `default` |
| 05 | Data containers, JSON, `DeviceDataManager` | In `default` |
| 07 | `MqttClientConnector` | In `default` |
| 08 | CoAP server and resource handlers | Included |
| 09 | CoAP client | CDA only. The CDA's client talks to this server |
| 10 | MQTT TLS, CDA subscriptions, humidity rule | Included |
| 11 | Cloud MQTT client | This branch |

Labs 03, 04, and 06 do not change the GDA.

## Lab 08: CoAP server

`CoapServerGateway` is an adapter around Californium's `CoapServer`. It does not subclass it. The constructor builds the resource tree. `startServer()` and `stopServer()` delegate to the library. `stopServer()` also calls `destroy()` and rebuilds the tree, because `stop()` alone leaves Californium threads running.

A name such as `PIOT/ConstrainedDevice/SensorMsg` is three resources. `createAndAddResourceChain` walks that path and reuses a parent that already exists, so every handler under the CDA shares `PIOT/ConstrainedDevice`. After the three dedicated handlers, `initDefaultResources()` loops over `ResourceNameEnum.values()` and registers a `GenericCoapResourceHandler` for each remaining entry, so discovery lists the whole enum. Californium rejects `/` in a resource name, so each handler is created with the last segment of its path.

`initServer()` binds one UDP endpoint to the `host` and `port` under `[Coap.GatewayService]`, committed as `127.0.0.1:5683`. The card uses `127.0.0.1` rather than `localhost`, because on macOS `localhost` can resolve to IPv6 only and an IPv4 client is then refused.

```mermaid
---
config:
  layout: elk
---
classDiagram
  class DeviceDataManager
  class CoapServerGateway
  class UpdateTelemetryResourceHandler
  class UpdateSystemPerformanceResourceHandler
  class GetActuatorCommandResourceHandler
  class GenericCoapResourceHandler
  class IActuatorDataListener
  DeviceDataManager --> CoapServerGateway
  CoapServerGateway --> UpdateTelemetryResourceHandler
  CoapServerGateway --> UpdateSystemPerformanceResourceHandler
  CoapServerGateway --> GetActuatorCommandResourceHandler
  CoapServerGateway --> GenericCoapResourceHandler : 12 other paths
  GetActuatorCommandResourceHandler ..|> IActuatorDataListener
  DeviceDataManager --> IActuatorDataListener
```

`UpdateTelemetryResourceHandler` and `UpdateSystemPerformanceResourceHandler` implement PUT. The body is UTF-8 JSON, converted with `DataUtil`, then handed to `DeviceDataManager`. The reply is 2.04 when a listener is set, 4.00 when the JSON cannot be parsed, and 5.03 when no listener is set. GET replies `2.05` and the text `GET successful.` POST and DELETE are left to Californium, which answers 4.05. The handler does not call `accept()` first, so the response can ride on the ACK.

`GetActuatorCommandResourceHandler` implements GET only. It stores one `ActuatorData`. `DeviceDataManager` holds the handler as its `IActuatorDataListener`. `onActuatorDataUpdate` copies the new command and calls `changed()`, which notifies CoAP observers.

```mermaid
---
config:
  layout: elk
---
sequenceDiagram
  participant CDA
  participant H as SensorMsg handler
  participant D as DeviceDataManager
  CDA->>H: PUT SensorData JSON
  H->>D: handleSensorMessage
  H-->>CDA: 2.04 Changed
```

```mermaid
---
config:
  layout: elk
---
sequenceDiagram
  participant CDA
  participant H as ActuatorCmd handler
  participant D as DeviceDataManager
  CDA->>H: GET, observe
  H-->>CDA: 2.05 current command
  D->>H: onActuatorDataUpdate
  H-->>CDA: observe notification
```

The second diagram is the callback path. Nothing on this branch decides *when* to send a command. That rule is Lab 10. The handler and the registration are in place so the call has somewhere to go.

## Configuration flags

Committed values in `config/PiotConfig.props`. Connection flags stay at the template defaults so a clone does not open a broker or a CoAP port unless you change them locally. Do not commit a machine-specific host or a flipped `enable*` flag.

| Key | Section | Committed value | Effect |
| --- | --- | --- | --- |
| `enableMqttClient` | `GatewayDevice` | `True` | Creates `MqttClientConnector` |
| `enableCoapServer` | `GatewayDevice` | `False` | Creates and starts `CoapServerGateway` |
| `enableCoapClient` | `GatewayDevice` | `False` | Unused. The CoAP client is on the CDA |
| `enableCloudClient` | `GatewayDevice` | `False` | Creates `CloudClientConnector` and connects it from `startManager` |
| `enableSystemPerformance` | `GatewayDevice` | `True` | Samples CPU and memory |
| `host`, `port` | `Coap.GatewayService` | `127.0.0.1`, `5683` | The address the CoAP server binds |
| `host`, `port` | `Mqtt.GatewayService` | `localhost`, `1883` | Local broker. `enableCrypt` is `False`, so TLS is not used |
| `enableCrypt`, `certFile` | `Mqtt.GatewayService` | `False`, `./cert/PiotMqttLocalCertFile.pem` | TLS only when the flag is true and the PEM exists |
| `credFile` | `Mqtt.GatewayService` | `./cred/PiotMqttCred.props` | Username and password. File is not in git |
| `handleHumidityChangeOnDevice` | `GatewayDevice` | `True` | Run the humidity rule |
| `humidityMaxTimePastThreshold` | `GatewayDevice` | `300` | Seconds out of range before a command |
| `nominalHumiditySetting` | `GatewayDevice` | `40.0` | Target the OFF command aims at |
| `triggerHumidifierFloor` | `GatewayDevice` | `30.0` | Turn the humidifier on below this |
| `triggerHumidifierCeiling` | `GatewayDevice` | `50.0` | Turn the humidifier off above this |
| `host`, `enableCrypt`, `baseTopic` | `Cloud.GatewayService` | `localhost`, `True`, empty | Placeholder. No cloud account is configured. `baseTopic` empty becomes `/` |
| `credFile`, `certFile` | `Cloud.GatewayService` | `./cred/PiotCloudCred.props`, `./cert/PiotCloudCert.pem` | Not in git. Missing PEM disables TLS and uses port 1883 |
| `credFile`, `certFile` | each connection section | paths under `./cred` and `./cert` | Files are gitignored. Not present in this clone |

Californium writes `Californium3.properties` into the working directory when the server starts. That file is gitignored.

## Tests

Ran on this branch:

- `mvn test -Dtest="programmingtheiot.unit.**.*Test"` — passed (36 tests). Same set CI runs in the `unit-tests` job.
- `mvn test -Dtest=CoapServerGatewayTest` — passed (about 125 seconds). Its discovery logged a `WebLink` for every `ResourceNameEnum` path. While it slept, `aiocoap-client` (standing in for the Californium tools client) sent discovery, GET on `SensorMsg`, `SystemPerfMsg`, `ActuatorCmd` and `GatewayDevice/MgmtStatusMsg` (2.05), PUT of sensor and system-performance JSON (2.04), and POST (4.05).
- The CDA's `test_CoapClientConnector` (Lab 09) against `GatewayDeviceApp` with `enableCoapServer = True`: discovery, GET, PUT, POST, DELETE in CON and NON, and OBSERVE of `ActuatorCmd`. All 10 tests passed.
- `MqttClientConnectorTest#testActuatorCommandResponseSubscription` against a local Mosquitto — passed. The log showed `Received ActuatorData response: 12.3` on `PIOT/ConstrainedDevice/ActuatorResponse`.
- `MqttClientConnectorTest#testPublishAndSubscribe` against the same broker — passed (about 95 seconds).
- The unit suite again after the MQTT changes — passed (36 tests).
- A humidity check that stamped two out-of-range readings more than 300 seconds apart, then one nominal reading. The log showed one ON command (`command=1`) and then one OFF command (`command=0`). Earlier in-range readings did not send a command. MQTT was left disabled for that check so it did not need a broker.

Not run:

- The Californium tools `cf-client`. `aiocoap-client` sends the same requests.
- Anything that needs a cloud account. That is a later lab.
- TLS (`PIOT-INT-10-004`). `enableCrypt` is false and there is no PEM in the repo. The code path was not executed.
- MQTT and CoAP performance tests, and a live CDA. Those cards need a long run or the other application.
- `testConnectAndDisconnect` is present but its `@Test` annotation is commented out in the upstream test class, so JUnit does not run it. Connect and disconnect did run inside the two tests above.
- After the cloud client: the unit suite passed again (36 tests). `sendEdgeDataToCloud` with no connection returned false, and the topic it would have used was `/constraineddevice/sensormsg-tempsensor`. `MqttClientConnector(false)` still connected to the local broker and disconnected. That check does not open a cloud session.

Not run, and not claimed: `CloudClientConnectorTest`. It would try to connect with the committed cloud settings. Those settings are a placeholder, and a missing certificate falls back to the local broker, which would look like success and would not be a cloud test. No Ubidots or AWS account was used.

No unit test was excluded from CI. There was nothing to put back into the `-Dtest` filter. CoAP, TLS, and cloud integration tests are not in the workflow. They need a broker with a certificate, the CDA, or a cloud account.

## Course and upstream

This fork started from [programming-the-iot/gda-java-components](https://github.com/programming-the-iot/gda-java-components). The exercise cards are the issues in [programming-the-iot/book-exercise-tasks](https://github.com/programming-the-iot/book-exercise-tasks/issues), on the [course Kanban board](https://github.com/orgs/programming-the-iot/projects/1). Where a card and the book chapter disagree, the card is what this code follows. One example: the book calls `context.accept()` before responding to a CoAP PUT; the card says not to, and this server does not.

The lab write-up for the course (the short description and the diagram pasted into Canvas) is maintained separately. It is not in this repository.

## Links

- [Programming the IoT Kanban board](https://github.com/orgs/programming-the-iot/projects/1)
- [Errata and clarifications](https://labbenchstudios.com/programming-the-iot-book/programming-the-iot-1st-edition/)
- [Programming the Internet of Things (O'Reilly)](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401/)

## Repository layout

- [config](config): `PiotConfig.props`, read by `ConfigUtil`. Keys are the constants in `ConfigConst`.
- [src/main/java](src/main/java): the GDA. Packages follow the upstream layout: `common`, `data`, `gda.app`, `gda.connection`, `gda.system`.
- [src/test/java](src/test/java): upstream unit tests under `programmingtheiot.unit` and integration tests under `programmingtheiot.integration`.
- [pom.xml](pom.xml): Maven build. Compiles for Java 11. The runnable jar is built with the assembly plugin.

`.gitignore` keeps `/target`, `cred/`, `cert/`, and `Californium*.properties` out of git.

## Libraries

Lab modules pull these in. Not every lab needs every library.

- [Eclipse Californium](https://github.com/eclipse/californium) (`californium-core` 3.14.0) and [Scandium](https://github.com/eclipse/californium/tree/master/scandium-core). CoAP. Scandium is on the classpath for a later DTLS exercise and is not used yet.
- [Eclipse Paho](https://github.com/eclipse/paho.mqtt.java) MQTT v3 and v5 clients. This app uses the v3 client.
- [Gson](https://github.com/google/gson). JSON for the data objects.
- [Commons Configuration 2](https://commons.apache.org/proper/commons-configuration/) and [Commons CLI](https://commons.apache.org/proper/commons-cli/).
- JUnit 4, for the upstream tests.

The AWS IoT, Azure IoT, Jakarta Mail, Jedis, and InfluxDB dependencies are declared in `pom.xml` for optional later work. This branch does not call them. Cloud traffic goes through the Paho client.

## License

MIT. See [LICENSE](LICENSE). Upstream sources in this tree keep their original license header, which is the same MIT license, copyright Andrew D. King where that header says so.

The libraries above have their own licenses. Californium and Paho are Eclipse Distribution License / Eclipse Public License.
