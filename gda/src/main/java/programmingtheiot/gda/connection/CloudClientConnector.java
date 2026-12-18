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
import java.util.Properties;
import java.util.concurrent.BlockingDeque;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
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
 * Publishes edge telemetry and listens for an LED command over MQTT.
 * In the semester project, telemetry uses HTTPS while cloud commands remain MQTT.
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
 * which MqttClientConnector calls once the broker has accepted the session.
 * <p>
 * Publishes are throttled (PIOT-GDA-11-004). Each message goes into a
 * bounded queue, and one message is sent every {@code publishIntervalMillis}
 * (default 1000) while the session is connected. Ubidots' STEM plan allows
 * one request per second. A message queued before the connection is up
 * waits instead of failing. When the queue is full the oldest message is
 * dropped, so a long outage keeps the newest readings.
 */
public class CloudClientConnector implements ICloudClient, IConnectionListener
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(CloudClientConnector.class.getName());
	
	/** Config key: milliseconds between two publishes to the cloud. */
	public static final String PUBLISH_INTERVAL_MILLIS_KEY = "publishIntervalMillis";
	
	/** Config key: how many messages may wait to be published. */
	public static final String MAX_QUEUED_MESSAGES_KEY = "maxQueuedMessages";
	
	public static final long DEFAULT_PUBLISH_INTERVAL_MILLIS = 1000L;
	public static final int  DEFAULT_MAX_QUEUED_MESSAGES = 100;
	
	private static final long MAX_BACK_OFF_MILLIS = 60000L;
	
	// private var's
	
	private String topicPrefix = "";
	private MqttClientConnector mqttClient = null;
	private UbidotsHttpsTelemetry httpsTelemetry = null;
	private IDataMessageListener dataMsgListener = null;
	private int qosLevel = 1;
	
	// written on Paho's callback thread, read on the caller's thread
	private volatile String ledTopic = null;
	
	private long publishIntervalMillis = DEFAULT_PUBLISH_INTERVAL_MILLIS;
	
	// back-off after failed publishes; only the scheduler thread touches these
	private int  consecutiveFailures = 0;
	private long nextAttemptMillis = 0L;
	private BlockingDeque<CloudMessage> publishQueue = null;
	private ScheduledExecutorService publishScheduler = null;
	
	
	// constructors
	
	/**
	 * Reads the topic prefix and QoS from {@code [Cloud.GatewayService]}.
	 * Does not connect.
	 */
	public CloudClientConnector()
	{
		super();
		
		ConfigUtil configUtil = ConfigUtil.getInstance();
		if (configUtil.getBoolean(ConfigConst.CLOUD_GATEWAY_SERVICE, "enableHttpsTelemetry")) {
			Properties credentials = configUtil.getCredentials(ConfigConst.CLOUD_GATEWAY_SERVICE);
			if (credentials == null) {
				throw new IllegalStateException("HTTPS telemetry is enabled but Ubidots credentials are unavailable");
			}
			this.httpsTelemetry = new UbidotsHttpsTelemetry(
				credentials.getProperty(ConfigConst.USER_NAME_TOKEN_KEY));
		}
		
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
		
		this.publishIntervalMillis =
			configUtil.getInteger(
				ConfigConst.CLOUD_GATEWAY_SERVICE, PUBLISH_INTERVAL_MILLIS_KEY,
				(int) DEFAULT_PUBLISH_INTERVAL_MILLIS);
		
		if (this.publishIntervalMillis < 100) {
			this.publishIntervalMillis = DEFAULT_PUBLISH_INTERVAL_MILLIS;
		}
		
		int maxQueued =
			configUtil.getInteger(
				ConfigConst.CLOUD_GATEWAY_SERVICE, MAX_QUEUED_MESSAGES_KEY, DEFAULT_MAX_QUEUED_MESSAGES);
		
		if (maxQueued < 1) {
			maxQueued = DEFAULT_MAX_QUEUED_MESSAGES;
		}
		
		this.publishQueue = new LinkedBlockingDeque<>(maxQueued);
	}
	
	
	// public methods
	
	/**
	 * Creates the cloud {@link MqttClientConnector} on the first call,
	 * starts the publish scheduler and connects. connectClient() waits
	 * (bounded) for the broker, and {@link #onConnect()} does the subscribe.
	 * 
	 * @return True when the cloud session is up.
	 */
	@Override
	public synchronized boolean connectClient()
	{
		if (this.mqttClient == null) {
			// true: use [Cloud.GatewayService], as in the book
			this.mqttClient = new MqttClientConnector(true);
			this.mqttClient.setConnectionListener(this);
			
			if (this.dataMsgListener != null) {
				this.mqttClient.setDataMessageListener(this.dataMsgListener);
			}
		}
		
		if (this.publishScheduler == null || this.publishScheduler.isShutdown()) {
			this.publishScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
				Thread thread = new Thread(runnable, "CloudPublishScheduler");
				thread.setDaemon(true);
				return thread;
			});
			
			this.publishScheduler.scheduleWithFixedDelay(
				this::publishNextQueuedMessage,
				this.publishIntervalMillis, this.publishIntervalMillis, TimeUnit.MILLISECONDS);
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
	public synchronized boolean disconnectClient()
	{
		if (this.publishScheduler != null) {
			this.publishScheduler.shutdownNow();
			this.publishScheduler = null;
		}
		
		if (! this.publishQueue.isEmpty()) {
			_Logger.info("Dropping " + this.publishQueue.size() + " unsent cloud message(s) on disconnect.");
			this.publishQueue.clear();
		}
		
		if (this.mqttClient != null && this.mqttClient.isConnected()) {
			if (this.ledTopic != null) {
				this.mqttClient.unsubscribeFromTopic(this.ledTopic);
			}
			
			return this.mqttClient.disconnectClient();
		}
		
		return false;
	}
	
	/**
	 * @return True when the cloud MQTT session is up.
	 */
	public boolean isConnected()
	{
		return (this.mqttClient != null && this.mqttClient.isConnected());
	}
	
	/**
	 * @return How many messages are waiting to be published.
	 */
	public int getQueuedMessageCount()
	{
		return this.publishQueue.size();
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
		
		// Use a separate command channel for Lab 12 so Lab 11 events cannot
		// also command the simulated device during this demonstration.
		String cloudVariable = this.httpsTelemetry == null ? ad.getName() : "lab12-led-command";
		this.ledTopic = createTopicName(ledListener.getResource().getDeviceName(), cloudVariable);
		
		String adJson = DataUtil.getInstance().actuatorDataToTimeAndValueJson(ad);
		
		// front of the queue, so the variable is created before older readings go out
		enqueueMessage(new CloudMessage(this.ledTopic, adJson, false), true);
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
	 * @return True when the message was queued for publishing.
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
	 * @return True when both messages were queued for publishing.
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
			
			boolean diskDataSuccess = true;
			if (resource == ResourceNameEnum.GDA_SYSTEM_PERF_MSG_RESOURCE) {
				SensorData diskData = new SensorData();
				diskData.updateData(data);
				diskData.setName("disk-util");
				diskData.setValue(data.getDiskUtilization());
				diskDataSuccess = sendEdgeDataToCloud(resource, diskData);
			}
			return cpuDataSuccess && memDataSuccess && diskDataSuccess;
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
	
	/**
	 * Queues a message for the publish scheduler.
	 * 
	 * @param topicName The cloud topic.
	 * @param payload The JSON payload.
	 * @return True when the message was queued; false when the client
	 * was never created or the topic or payload is missing.
	 */
	private boolean publishMessageToCloud(String topicName, String payload)
	{
		if (this.mqttClient == null || topicName == null || topicName.isEmpty() || payload == null) {
			_Logger.warning("Cannot publish to cloud. Client, topic or payload is missing. Topic: " + topicName);
			return false;
		}
		
		return enqueueMessage(new CloudMessage(topicName, payload, this.httpsTelemetry != null), false);
	}
	
	/**
	 * Adds a message to the queue. When the queue is full the oldest
	 * message is dropped to make room.
	 * 
	 * @param msg The message.
	 * @param atFront True to send this message next.
	 * @return Always true; the message is in the queue.
	 */
	private boolean enqueueMessage(CloudMessage msg, boolean atFront)
	{
		boolean added = atFront ? this.publishQueue.offerFirst(msg) : this.publishQueue.offerLast(msg);
		
		while (! added) {
			CloudMessage dropped = this.publishQueue.pollFirst();
			
			if (dropped != null) {
				_Logger.warning("Cloud publish queue full. Dropping oldest message for: " + dropped.topicName);
			}
			
			added = atFront ? this.publishQueue.offerFirst(msg) : this.publishQueue.offerLast(msg);
		}
		
		_Logger.finest("Queued payload for CSP: " + msg.topicName + ". Waiting: " + this.publishQueue.size());
		
		return true;
	}
	
	/**
	 * Run by the scheduler: sends the oldest queued message when the
	 * session is up. A failed publish stays at the front and is tried
	 * again on the next tick.
	 */
	private void publishNextQueuedMessage()
	{
		try {
			if (System.currentTimeMillis() < this.nextAttemptMillis) {
				return;
			}
			
			CloudMessage msg = this.publishQueue.peekFirst();
			
			if (msg == null || (!msg.https && (this.mqttClient == null || !this.mqttClient.isConnected()))) {
				return;
			}
			
			boolean sent = msg.https ? this.httpsTelemetry.publish(msg.topicName, msg.payload)
				: this.mqttClient.publishMessage(
					msg.topicName, msg.payload.getBytes(StandardCharsets.UTF_8), this.qosLevel);
			
			if (sent) {
				this.publishQueue.remove(msg);
				_Logger.finest("Published payload to CSP: " + msg.topicName);
				
				if (this.consecutiveFailures > 0) {
					_Logger.info(
						"Cloud publishing resumed after " + this.consecutiveFailures + " failed attempt(s).");
					this.consecutiveFailures = 0;
				}
			} else {
				this.consecutiveFailures++;
				
				// 2 s, 4 s, 8 s ... up to 60 s between attempts while the
				// broker isn't accepting publishes
				long backOffMillis =
					Math.min(MAX_BACK_OFF_MILLIS, this.publishIntervalMillis << Math.min(this.consecutiveFailures, 6));
				
				this.nextAttemptMillis = System.currentTimeMillis() + backOffMillis;
				
				if (this.consecutiveFailures == 1) {
					_Logger.warning(
						"Cloud publishing stalled. Retrying with back-off. Waiting: " +
						this.publishQueue.size() + ". Topic: " + msg.topicName);
				}
			}
		} catch (Exception e) {
			// an exception here would stop the scheduler for good
			_Logger.log(Level.WARNING, "Unexpected error publishing to CSP.", e);
		}
	}
	
	/**
	 * A topic and payload waiting to be published.
	 */
	private static final class CloudMessage
	{
		private final String topicName;
		private final String payload;
		private final boolean https;
		
		CloudMessage(String topicName, String payload, boolean https)
		{
			this.topicName = topicName;
			this.payload = payload;
			this.https = https;
		}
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
				
				// round, so a value such as 0.9999 still counts as ON
				int val = Math.round(actuatorData.getValue());
				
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
				_Logger.log(
					Level.WARNING,
					"Failed to convert message payload to ActuatorData. Topic: " + topic +
					". Payload: " + new String(message.getPayload(), StandardCharsets.UTF_8),
					e);
			}
		}
	}
	
}
