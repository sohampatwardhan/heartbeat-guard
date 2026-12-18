# Cloud Service Functions (Connected Devices)

## Lab Module 12 - Semester Project - CSF Components

Be sure to implement all the PIOT-CSF-* issues (requirements) listed at [PIOT-INF-12-001 - Lab Module 12](https://github.com/orgs/programming-the-iot/projects/1#column-10488565).

### Description

>[!NOTE]
> Include two full paragraphs describing your implementation approach by answering the questions listed below.

**What does your implementation do?**

The cloud side is Ubidots STEM, set up without custom code. It stores and charts every reading the gateway sends: the CDA's power, temperature, humidity, CPU and memory, the gateway's CPU, memory and disk, and the gateway's `energy-health` value for the device. In the uninterrupted December 17 run, it stored 54 points for each CDA series over 61 min 50 s and 55 points for each gateway series over 63 min. It also runs a cloud rule that neither the CDA nor the GDA has: when the CDA's simulated power goes above 160 W, Ubidots sets the LED command variable to 1, and back to 0 when power returns to normal. The gateway receives that value and passes the LED command to the device. Ubidots requires a token for every request, and both connections to it use TLS.

**How does your implementation work?**

The gateway posts readings to the Ubidots devices API over HTTPS, with the token in the `X-Auth-Token` header. Each reading becomes a variable under a device label: `constraineddevice` (for example `sensormsg-power-watts`) or `gatewaydevice` (for example `systemperfmsg-disk-util`). The gateway subscribes to `/v1.6/devices/constraineddevice/lab12-led-command` over MQTT with TLS on `industrial.api.ubidots.com:8883`, using the same token as its MQTT user name. The event `TELE 6530 Lab 12: Simulated LED on above 160 W` uses the last value of the power variable as its trigger (greater than 160, no delay). Its action sets `lab12-led-command` to 1, and its back-to-normal action sets it to 0. The event writes only to this Lab 12 variable, so the Lab 11 temperature event cannot also command the device. A dashboard plots the power, temperature, humidity and performance series over time, and the Event Log records each time the rule fired. I kept the rule's definition (`cloud-event.json`) from the run. In the December 17 run, the event produced 7 complete ON/OFF cycles, each relayed by the gateway and acknowledged by the CDA.

### High-Level Design Diagram

Include a simple box diagram that represents your cloud services functionality. It only has to include the cloud-specific components.

```mermaid
flowchart LR
    GDA["Java GDA"]
    subgraph UB["Ubidots STEM (token auth, TLS)"]
        API["Devices API<br/>HTTPS"]
        DEV["Devices<br/>constraineddevice: power, temperature, humidity,<br/>CPU, memory, energy-health<br/>gatewaydevice: CPU, memory, disk"]
        DASH["Dashboard<br/>time-series charts"]
        EVT["Event<br/>power last value > 160 W"]
        LED["Variable<br/>lab12-led-command"]
        BRK["MQTT broker<br/>port 8883, TLS"]
        LOG["Event Log"]
    end

    GDA -->|"HTTPS POST, X-Auth-Token"| API
    API --> DEV
    DEV --> DASH
    DEV --> EVT
    EVT -->|"set 1, back to normal 0"| LED
    EVT --> LOG
    LED --> BRK
    BRK -->|"MQTT over TLS: LED value"| GDA
```

**Ubidots dashboard for the December 17 run (18:18 to 19:23)**

![Ubidots dashboard: temperature and humidity line chart, and simulated power plotted against the cloud LED command](evidence/ubidots-dashboard.png)

**Ubidots Event Log: the power event setting the LED command to 1 and back to 0**

![Ubidots Event Log filtered to TELE 6530 Lab 12 on 2026-12-17, showing alternating Value 1.0 and Value 0 entries](evidence/ubidots-event-logs.png)

### Code Documentation (only applies if you wrote CSF-specific code, otherwise, ignore)

#### Code Repository and Branch

>[!NOTE]
> Be sure to include the branch (e.g. https://github.com/programming-the-iot/python-components/tree/alpha001).

URL: Not applicable: no CSF-specific code (Ubidots configuration only)

#### UML Design Diagram(s)

>[!NOTE]
> Include one or more UML designs representing your solution. It's expected each
> diagram you provide will look similar to, but not the same as, its counterpart in the
> book [Programming the IoT](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401/).


#### Unit Tests Executed

>[!NOTE]
> TA's will execute your unit tests. You only need to list each test case below
> (e.g. ConfigUtilTest, DataUtilTest, etc). Be sure to include all previous tests, too,
> since you need to ensure you haven't introduced regressions.

- Not applicable: no CSF-specific code. The cloud side is configured in Ubidots; the gateway code that sends to it and receives from it is covered in the GDA README.

#### Integration Tests Executed

>[!NOTE]
> TA's will execute most of your integration tests using their own environment, with
> some exceptions (such as your cloud connectivity tests). In such cases, they'll review
> your code to ensure it's correct. As for the tests you execute, you only need to list each
> test case below (e.g. SensorSimAdapterManagerTest, DeviceDataManagerTest, etc.)

- Uninterrupted cloud run, December 17, 2026, 64 min 2 s (6:18:17–7:22:19 p.m. ET). Ubidots stored 54 points each for the CDA's power, temperature, humidity, CPU and memory, and 55 points each for the gateway's CPU, memory and disk. The power-threshold event writes the LED command variable; the run produced 7 complete LED ON/OFF cycles, each forwarded by the gateway and acknowledged by the CDA. Details: [README-PROJECT-FINAL.md](README-PROJECT-FINAL.md).

EOF.
