/**
 * This class is part of the Programming the Internet of Things
 * project, and is available via the MIT License, which can be
 * found in the LICENSE file at the top level of this repository.
 * 
 * You may find it more helpful to your design to adjust the
 * functionality, constants and interfaces (if there are any)
 * provided within in order to meet the needs of your specific
 * Programming the Internet of Things project.
 */

package programmingtheiot.gda.connection;

import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;

import org.eclipse.paho.client.mqttv3.IMqttMessageListener;
import org.eclipse.paho.client.mqttv3.MqttMessage;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SensorData;
import programmingtheiot.data.SystemPerformanceData;

/**
 * Publishes edge telemetry to a cloud MQTT broker and listens for an
 * LED command coming back.
 * <p>
 * The MQTT work is delegated to {@link MqttClientConnector}, pointed at
 * {@code [Cloud.GatewayService]}. Topic names are
 * {@code baseTopic + device + / + name}, lower-cased, which matches the
 * Ubidots shape {@code /v1.6/devices/} when that prefix is set in the
 * config file. Credentials and the broker certificate stay in the files
 * named by {@code credFile} and {@code certFile}. Those paths are
 * placeholders in the committed config; the files themselves are not
 * in this repository.
 * <p>
 * The connector does not subscribe until {@link #onConnect()} runs,
 * because the cloud client is asynchronous and {@link #connectClient()}
 * returns before the broker has accepted the session.
 */
public class CloudClientConnector implements ICloudClient, IConnectionListener
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(CloudClientConnector.class.getName());
	
	// private var's
	
	private String topicPrefix = "";
	private MqttClientConnector mqttClient = null;
	private IDataMessageListener dataMsgListener = null;
	private int qosLevel = 1;
	private String ledTopic = null;
	
	
	// constructors
	
	/**
	 * Reads the topic prefix and QoS from {@code [Cloud.GatewayService]}.
	 * Does not connect.
	 */
	public CloudClientConnector()
	{
		super();
		
		ConfigUtil configUtil = ConfigUtil.getInstance();
		
		this.topicPrefix =
			configUtil.getProperty(ConfigConst.CLOUD_GATEWAY_SERVICE, ConfigConst.BASE_TOPIC_KEY);
		
		if (this.topicPrefix == null) {
			this.topicPrefix = "/";
		} else if (! this.topicPrefix.endsWith("/")) {
			this.topicPrefix += "/";
		}
		
		this.qosLevel =
			configUtil.getInteger(
				ConfigConst.CLOUD_GATEWAY_SERVICE, ConfigConst.DEFAULT_QOS_KEY, 1);
		
		if (this.qosLevel < 0 || this.qosLevel > 1) {
			// most cloud MQTT brokers allow only QoS 0 and 1
			this.qosLevel = 1;
		}
	}
	
	
	// public methods
	
	/**
	 * Creates the cloud {@link MqttClientConnector} on the first call
	 * and asks it to connect. With the async client this returns before
	 * the session is up. {@link #onConnect()} does the subscribe.
	 * 
	 * @return True when the connect call was accepted.
	 */
	@Override
	public boolean connectClient()
	{
		if (this.mqttClient == null) {
			this.mqttClient = new MqttClientConnector(ConfigConst.CLOUD_GATEWAY_SERVICE, true);
			this.mqttClient.setConnectionListener(this);
			
			if (this.dataMsgListener != null) {
				this.mqttClient.setDataMessageListener(this.dataMsgListener);
			}
		}
		
		return this.mqttClient.connectClient();
	}
	
	/**
	 * Unsubscribes from the LED topic, when one was created, and
	 * disconnects. Returns false when there is no live connection.
	 * 
	 * @return True when disconnect was accepted.
	 */
	@Override
	public boolean disconnectClient()
	{
		if (this.mqttClient != null && this.mqttClient.isConnected()) {
			if (this.ledTopic != null) {
				this.mqttClient.unsubscribeFromTopic(this.ledTopic);
			}
			
			return this.mqttClient.disconnectClient();
		}
		
		return false;
	}
	
	/**
	 * Called when the cloud MQTT session is up. Publishes one ignored
	 * LED reading so the topic exists, then subscribes for later commands.
	 */
	@Override
	public void onConnect()
	{
		_Logger.info("Handling CSP subscriptions and device topic provisioning...");
		
		LedEnablementMessageListener ledListener =
			new LedEnablementMessageListener(this.dataMsgListener);
		
		ActuatorData ad = new ActuatorData();
		ad.setAsResponse();
		ad.setName(ConfigConst.LED_ACTUATOR_NAME);
		ad.setValue((float) -1.0);
		
		this.ledTopic = createTopicName(ledListener.getResource().getDeviceName(), ad.getName());
		
		String adJson = DataUtil.getInstance().actuatorDataToTimeAndValueJson(ad);
		
		this.publishMessageToCloud(this.ledTopic, adJson);
		this.mqttClient.subscribeToTopic(this.ledTopic, this.qosLevel, ledListener);
	}
	
	/**
	 * Called when the cloud MQTT session drops. There is nothing to
	 * tear down here; the next {@link #connectClient()} starts clean.
	 */
	@Override
	public void onDisconnect()
	{
		_Logger.info("MQTT client disconnected. Nothing else to do.");
	}
	
	/**
	 * Publishes one sensor reading. The topic is the resource path plus
	 * the sensor name, which is how a cloud variable is named.
	 * 
	 * @param resource The edge resource the reading came from.
	 * @param data The reading. Null is rejected.
	 * @return True when the publish call was accepted.
	 */
	@Override
	public boolean sendEdgeDataToCloud(ResourceNameEnum resource, SensorData data)
	{
		if (resource != null && data != null) {
			String payload = DataUtil.getInstance().sensorDataToTimeAndValueJson(data);
			
			return publishMessageToCloud(resource, data.getName(), payload);
		}
		
		return false;
	}
	
	/**
	 * Publishes CPU and memory utilization as two sensor readings.
	 * Both must be accepted for this to return true.
	 * 
	 * @param resource The edge resource the reading came from.
	 * @param data The performance reading. Null is rejected.
	 * @return True when both publishes were accepted.
	 */
	@Override
	public boolean sendEdgeDataToCloud(ResourceNameEnum resource, SystemPerformanceData data)
	{
		if (resource != null && data != null) {
			SensorData cpuData = new SensorData();
			cpuData.updateData(data);
			cpuData.setName(ConfigConst.CPU_UTIL_NAME);
			cpuData.setValue(data.getCpuUtilization());
			
			boolean cpuDataSuccess = sendEdgeDataToCloud(resource, cpuData);
			
			if (! cpuDataSuccess) {
				_Logger.warning("Failed to send CPU utilization data to cloud service.");
			}
			
			SensorData memData = new SensorData();
			memData.updateData(data);
			memData.setName(ConfigConst.MEM_UTIL_NAME);
			memData.setValue(data.getMemoryUtilization());
			
			boolean memDataSuccess = sendEdgeDataToCloud(resource, memData);
			
			if (! memDataSuccess) {
				_Logger.warning("Failed to send memory utilization data to cloud service.");
			}
			
			return (cpuDataSuccess && memDataSuccess);
		}
		
		return false;
	}
	
	/**
	 * Stores the listener that receives an LED command. Also passes it
	 * to the MQTT client when that client already exists.
	 * 
	 * @param listener The listener, normally DeviceDataManager.
	 * @return True when the listener was stored.
	 */
	@Override
	public boolean setDataMessageListener(IDataMessageListener listener)
	{
		if (listener != null) {
			this.dataMsgListener = listener;
			
			if (this.mqttClient != null) {
				this.mqttClient.setDataMessageListener(listener);
			}
			
			return true;
		}
		
		return false;
	}
	
	/**
	 * Subscribes to {@code resource} on the cloud broker using the
	 * cloud topic name. Prefer the LED listener registered in
	 * {@link #onConnect()} for actuation events.
	 * 
	 * @param resource The resource to subscribe to.
	 * @return True when a connection exists and the subscribe was accepted.
	 */
	@Override
	public boolean subscribeToCloudEvents(ResourceNameEnum resource)
	{
		if (this.mqttClient != null && this.mqttClient.isConnected() && resource != null) {
			return this.mqttClient.subscribeToTopic(createTopicName(resource), this.qosLevel);
		}
		
		_Logger.warning("No MQTT connection to the cloud broker. Ignoring subscribe.");
		return false;
	}
	
	/**
	 * Unsubscribes from {@code resource} on the cloud broker.
	 * 
	 * @param resource The resource to leave.
	 * @return True when a connection exists and the unsubscribe was accepted.
	 */
	@Override
	public boolean unsubscribeFromCloudEvents(ResourceNameEnum resource)
	{
		if (this.mqttClient != null && this.mqttClient.isConnected() && resource != null) {
			return this.mqttClient.unsubscribeFromTopic(createTopicName(resource));
		}
		
		_Logger.warning("No MQTT connection to the cloud broker. Ignoring unsubscribe.");
		return false;
	}
	
	
	// private methods
	
	/**
	 * The id the CDA checks before it will apply an actuation. Read from
	 * {@code [ConstrainedDevice] deviceLocationID}. If that section is
	 * absent, use {@link ConfigConst#DEFAULT_CONSTRAINED_DEVICE_LOCATION_ID}.
	 * 
	 * @return The CDA location id, never the resource-path name.
	 */
	private static String readConstrainedDeviceLocationId()
	{
		String locationID =
			ConfigUtil.getInstance().getProperty(
				ConfigConst.CONSTRAINED_DEVICE,
				ConfigConst.DEVICE_LOCATION_ID_KEY,
				ConfigConst.DEFAULT_CONSTRAINED_DEVICE_LOCATION_ID);
		
		if (locationID == null || locationID.isBlank()) {
			return ConfigConst.DEFAULT_CONSTRAINED_DEVICE_LOCATION_ID;
		}
		
		return locationID;
	}
	
	private String createTopicName(ResourceNameEnum resource)
	{
		return createTopicName(resource.getDeviceName(), resource.getResourceType());
	}
	
	private String createTopicName(ResourceNameEnum resource, String itemName)
	{
		return (createTopicName(resource) + "-" + itemName).toLowerCase();
	}
	
	private String createTopicName(String deviceName, String resourceTypeName)
	{
		StringBuilder buf = new StringBuilder();
		
		if (deviceName != null && deviceName.trim().length() > 0) {
			buf.append(this.topicPrefix).append(deviceName);
		}
		
		if (resourceTypeName != null && resourceTypeName.trim().length() > 0) {
			buf.append('/').append(resourceTypeName);
		}
		
		return buf.toString().toLowerCase();
	}
	
	private boolean publishMessageToCloud(ResourceNameEnum resource, String itemName, String payload)
	{
		String topicName = createTopicName(resource, itemName);
		
		return publishMessageToCloud(topicName, payload);
	}
	
	private boolean publishMessageToCloud(String topicName, String payload)
	{
		if (this.mqttClient == null || payload == null) {
			_Logger.warning("Cannot publish to cloud. Client or payload is null. Topic: " + topicName);
			return false;
		}
		
		try {
			_Logger.finest("Publishing payload value(s) to CSP: " + topicName);
			
			this.mqttClient.publishMessage(
				topicName, payload.getBytes(StandardCharsets.UTF_8), this.qosLevel);
			
			return true;
		} catch (Exception e) {
			_Logger.warning("Failed to publish message to CSP: " + topicName);
		}
		
		return false;
	}
	
	/**
	 * Turns a cloud LED message into an {@link ActuatorData} command
	 * for the CDA. A value that is not {@link ConfigConst#ON_COMMAND} or
	 * {@link ConfigConst#OFF_COMMAND} is ignored, which is how the
	 * topic-provisioning publish (value -1) stays local.
	 */
	private class LedEnablementMessageListener implements IMqttMessageListener
	{
		private IDataMessageListener dataMsgListener = null;
		private ResourceNameEnum resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE;
		private int    typeID   = ConfigConst.LED_ACTUATOR_TYPE;
		private String itemName = ConfigConst.LED_ACTUATOR_NAME;
		
		/**
		 * @param dataMsgListener The listener that receives a valid command.
		 */
		LedEnablementMessageListener(IDataMessageListener dataMsgListener)
		{
			this.dataMsgListener = dataMsgListener;
		}
		
		/**
		 * @return The CDA actuator-command resource this listener is for.
		 */
		public ResourceNameEnum getResource()
		{
			return this.resource;
		}
		
		/**
		 * Parses the payload as {@link ActuatorData}. The cloud message
		 * carries ON or OFF in {@code value}. The CDA decides from
		 * {@code command}, which a parsed payload leaves at its default,
		 * so this sets {@code command} to the same ON or OFF before
		 * forwarding. Any other value, including the provisioning value,
		 * is dropped.
		 * 
		 * @param topic The cloud topic.
		 * @param message The MQTT message.
		 */
		@Override
		public void messageArrived(String topic, MqttMessage message) throws Exception
		{
			try {
				String jsonData = new String(message.getPayload(), StandardCharsets.UTF_8);
				
				ActuatorData actuatorData = DataUtil.getInstance().jsonToActuatorData(jsonData);
				
				// "ConstrainedDevice" is the resource-path device name. The CDA
				// compares locationID with its own deviceLocationID
				// (constraineddevice001 unless [ConstrainedDevice] says otherwise).
				actuatorData.setLocationID(readConstrainedDeviceLocationId());
				actuatorData.setTypeID(this.typeID);
				actuatorData.setName(this.itemName);
				
				int val = (int) actuatorData.getValue();
				
				switch (val) {
				case ConfigConst.ON_COMMAND:
					_Logger.info("Received LED enablement message [ON].");
					actuatorData.setCommand(ConfigConst.ON_COMMAND);
					actuatorData.setStateData("LED switching ON");
					break;
					
				case ConfigConst.OFF_COMMAND:
					_Logger.info("Received LED enablement message [OFF].");
					actuatorData.setCommand(ConfigConst.OFF_COMMAND);
					actuatorData.setStateData("LED switching OFF");
					break;
					
				default:
					return;
				}
				
				if (this.dataMsgListener != null) {
					jsonData = DataUtil.getInstance().actuatorDataToJson(actuatorData);
					
					this.dataMsgListener.handleIncomingMessage(
						ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, jsonData);
				}
			} catch (Exception e) {
				_Logger.warning("Failed to convert message payload to ActuatorData.");
			}
		}
	}
	
}
