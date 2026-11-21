# Gateway Device App

[![CI](https://github.com/sohampatwardhan/gda-java-components/actions/workflows/ci.yml/badge.svg)](https://github.com/sohampatwardhan/gda-java-components/actions/workflows/ci.yml)
[![Java 11+](https://img.shields.io/badge/Java-11%2B-blue)](pom.xml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Java gateway for a small IoT system. It sits between a constrained device and a cloud MQTT broker. This repository is my Gateway Device Application (GDA) for **TELE 6530 Connected Devices** at Northeastern University, taught by Andrew D. King and based on his book *[Programming the Internet of Things](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401)* (O'Reilly).

The GDA is the middle tier. A Python Constrained Device App (CDA) collects sensor and system-performance data. This app receives that data, can hand an actuation command back, and can publish the same readings to a cloud MQTT broker. The CDA lives in a separate repository and is not modified here. The cloud flag in the committed config is off, and no cloud credentials are stored here.

**This branch is Lab Module 11.** It adds a cloud MQTT client on top of the Lab 10 edge logic. `[Cloud.GatewayService]` points at Ubidots (`industrial.api.ubidots.com`, TLS on 8883). `enableCloudClient` stays `False` in the committed config, and the Ubidots token and CA certificate are local files that git ignores.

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
  GDA -.->|MQTT over TLS, throttled| CL["Ubidots"]
  CL -.->|LED command| GDA
```

## Highlights

- Java 11, built with Maven. GitHub Actions runs the unit tests on Temurin 21, and a second job runs the MQTT integration tests against Mosquitto.
- MQTT with Eclipse Paho (Labs 07 and 10): connect, publish, subscribe, and a listener per CDA topic. TLS is used when `enableCrypt` is true. For the local broker a missing or unreadable PEM falls back to plain MQTT, as on the exercise card. The committed config leaves local encryption off; TLS was run against a local broker with a throwaway CA. The local section uses the async client (`useAsyncClient = True`).
- CoAP server with Eclipse Californium 3.14 (Lab 08). Every `ResourceNameEnum` entry is a resource. Three of them have their own handler for the CDA:
  - `PIOT/ConstrainedDevice/SensorMsg` accepts a sensor reading (PUT).
  - `PIOT/ConstrainedDevice/SystemPerfMsg` accepts a system-performance reading (PUT).
  - `PIOT/ConstrainedDevice/ActuatorCmd` returns the current command as JSON (GET) and can notify observers.
  - The other twelve use `GenericCoapResourceHandler`, which answers GET with `GET successful.` and the other methods with 4.05.
- JSON in and out through Gson (`DataUtil`).
- Cloud MQTT client (Lab 11). `CloudClientConnector` publishes time-and-value points to Ubidots and subscribes for an LED command, using an `MqttClientConnector` built with `new MqttClientConnector(true)` (the `[Cloud.GatewayService]` section). Publishes are throttled to one per second, and the cloud connection never falls back to plain MQTT. `enableCloudClient` is `False` in the committed config.
- One orchestration class, `DeviceDataManager`, owns the sampler and the three connections (MQTT, the CoAP server and the cloud client). Each one is created only when its `enable*` flag is true.

The humidity rule (Lab 10) watches `SensorData` whose type is the humidity sensor. If the value stays under the floor or over the ceiling for `humidityMaxTimePastThreshold` seconds, `DeviceDataManager` sends a humidifier ON or OFF command. The command goes out on MQTT and, when the CoAP server is running, through the actuator resource's observers.

The cloud client (Lab 11) is described below. It is off unless `enableCloudClient` is true. Optional DTLS for CoAP (`PIOT-GDA-10-004`) is marked optional and incomplete on the exercise card and is not implemented. The optional cloud cards (`PIOT-GDA-11-005` through `11-007`, the base class, factory and the Ubidots- and AWS-specific connectors) are not implemented: one `CloudClientConnector` works with Ubidots through configuration.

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

## Lab 11: cloud client (Ubidots)

- Topics: `baseTopic` + device + `/` + variable, lower-cased. With `baseTopic = /v1.6/devices/` a temperature reading goes to `/v1.6/devices/constraineddevice/sensormsg-tempsensor`, and the payload is `{"value": ..., "timestamp": ...}` from `DataUtil.sensorDataToTimeAndValueJson()`. System performance data becomes two variables, `systemperfmsg-cpuutil` and `systemperfmsg-memutil`.
- Credentials: the Ubidots token is the MQTT user name, read from `credFile` (`userToken`). The CA certificate is `certFile`. Both files are local and gitignored.
- TLS required: with `enableCrypt = True` a missing or unreadable certificate makes the cloud client refuse to connect, so the token is never sent unencrypted.
- Throttling (`PIOT-GDA-11-004`): messages go into a bounded queue (`maxQueuedMessages`, 100) and one is published every `publishIntervalMillis` (1000) while the session is up – Ubidots STEM allows one request per second. A full queue drops the oldest message. When Ubidots stops accepting publishes (the daily limit, or a dropped link), the drain backs off from 2 up to 60 seconds and logs once.
- Connecting: `connectClient()` waits (bounded) for the broker. `onConnect()` then publishes `-1` to `ledactuator` so the variable exists, and subscribes to it with `LedEnablementMessageListener`.
- LED command: a cloud event that sets `ledactuator` to 1 or 0 arrives as JSON. The listener turns it into an `ActuatorData` command (`LedActuator`, type 2001, the CDA's `deviceLocationID`) and `DeviceDataManager.handleIncomingMessage()` publishes it to the CDA on `PIOT/ConstrainedDevice/ActuatorCmd`. Any other value, such as the `-1` start-up value, is ignored.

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
| `defaultQoS`, `useAsyncClient` | `Mqtt.GatewayService` | `1`, `True` | Subscription and actuator command QoS; async Paho client |
| `enableCrypt`, `certFile` | `Mqtt.GatewayService` | `False`, `./cert/PiotMqttLocalCertFile.pem` | TLS only when the flag is true and the PEM exists |
| `defaultQoS`, `useAsyncClient` | `Mqtt.GatewayService` | `1`, `True` | Subscription and actuator command QoS; async Paho client |
| `enableAuth`, `credFile` | `Mqtt.GatewayService` | `False`, `./cred/PiotMqttCred.props` | User name and password, loaded only when `enableAuth` is true. File is not in git |
| `handleHumidityChangeOnDevice` | `GatewayDevice` | `True` | Run the humidity rule |
| `humidityMaxTimePastThreshold` | `GatewayDevice` | `300` | Seconds out of range before a command |
| `nominalHumiditySetting` | `GatewayDevice` | `40.0` | Target the OFF command aims at |
| `triggerHumidifierFloor` | `GatewayDevice` | `30.0` | Turn the humidifier on below this |
| `triggerHumidifierCeiling` | `GatewayDevice` | `50.0` | Turn the humidifier off above this |
| `host`, `securePort`, `baseTopic` | `Cloud.GatewayService` | `industrial.api.ubidots.com`, `8883`, `/v1.6/devices/` | Ubidots MQTT over TLS |
| `enableCrypt`, `enableAuth`, `defaultQoS` | `Cloud.GatewayService` | `True`, `True`, `1` | TLS and the token are required |
| `publishIntervalMillis`, `maxQueuedMessages` | `Cloud.GatewayService` | `1000`, `100` | Cloud publish throttle |
| `credFile`, `certFile` | `Cloud.GatewayService` | `./cred/PiotCloudCred.props`, `./cert/PiotCloudCert.pem` | Not in git. Without the PEM the cloud client does not connect |
| `credFile`, `certFile` | each connection section | paths under `./cred` and `./cert` | Files are gitignored. Not present in this clone |

Californium writes `Californium3.properties` into the working directory when the server starts. That file is gitignored.

## Tests

Ran on this branch (2026-11-20 and 21):

- `mvn test -Dtest="programmingtheiot.unit.**.*Test"` — passed (41 tests). Same set CI runs in the `unit-tests` job. Includes `DeviceDataManagerHumidityTest` (Lab 10) and `LedEnablementMessageListenerTest` (Lab 11).
- `MqttClientConnectorTest`, `MqttClientControlPacketTest` and `DeviceDataManagerNoCommsTest` against a local Mosquitto — passed (7 tests). CI runs the same three in the `mqtt-tests` job.
- Lab 10 edge run with the CDA over MQTT, TLS run on port 8883, and the MQTT and CoAP performance tests. Results are in the Lab 10 write-up in `book-exercise-docs`.
- Ubidots: `GatewayDeviceApp` with the CDA (Sense HAT emulator) connected over TLS to `industrial.api.ubidots.com:8883` and published the five CDA variables and the two GDA variables at one message per second. The Ubidots API showed the values arriving.
- Throttle check against a local stand-in broker: 13 queued messages (the LED provisioning message first, then 12 readings) arrived in order over 12.7 seconds.
- Cloud TLS check: with the certificate missing, the cloud client logged `TLS is required for the cloud` and did not connect, although a plain broker was listening on the port.

`CloudClientConnectorTest` follows Tests 1 and 2 of `PIOT-GDA-11-004`. It needs the Ubidots token and certificate, and Test 2 needs the Ubidots event (temperature above 20 sets `ledactuator` to 1). It is not in CI.

No unit test was excluded from CI.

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
