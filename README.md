# heartbeat-guard

A heartbeat check for a home energy monitoring and control system, built on the CDA (Python), GDA (Java) and Ubidots stack from *Programming the Internet of Things*.

A simulated energy device (the CDA) sends power readings and a heartbeat over MQTT. The gateway (the GDA) checks the heartbeats for gaps, repeats and long silences, shows the device's health in Ubidots, and sends a control command back when something looks wrong.

Status: proposal stage. More to come.
