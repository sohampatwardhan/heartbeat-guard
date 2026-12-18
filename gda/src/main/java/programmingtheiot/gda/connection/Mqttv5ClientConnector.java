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

import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.eclipse.paho.mqttv5.client.IMqttDeliveryToken;
import org.eclipse.paho.mqttv5.client.IMqttToken;
import org.eclipse.paho.mqttv5.client.MqttCallback;
import org.eclipse.paho.mqttv5.client.MqttClient;
import org.eclipse.paho.mqttv5.client.MqttConnectionOptions;
import org.eclipse.paho.mqttv5.client.MqttDisconnectResponse;
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence;
import org.eclipse.paho.mqttv5.common.MqttException;
import org.eclipse.paho.mqttv5.common.MqttMessage;
import org.eclipse.paho.mqttv5.common.MqttPersistenceException;
import org.eclipse.paho.mqttv5.common.MqttSecurityException;
import org.eclipse.paho.mqttv5.common.packet.MqttProperties;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;

/**
 * Shell representation of class for student implementation.
 * 
 */
public class Mqttv5ClientConnector implements IPubSubClient, MqttCallback
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(Mqttv5ClientConnector.class.getName());
	
	// params
	
	
	// constructors
	
	/**
	 * Default.
	 * 
	 */
	public Mqttv5ClientConnector()
	{
		super();
	}
	
	
	// public methods
	
	/**
	 * Connects to the broker.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean connectClient()
	{
		return false;
	}

	/**
	 * Disconnects from the broker.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean disconnectClient()
	{
		return false;
	}

	/**
	 * Checks whether the client is connected.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @return boolean Always false, as this is a shell.
	 */
	public boolean isConnected()
	{
		return false;
	}
	
	/**
	 * Publishes a message to a topic.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param topicName The topic.
	 * @param msg The message to publish.
	 * @param qos The QoS level (0 to 2).
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean publishMessage(ResourceNameEnum topicName, String msg, int qos)
	{
		return false;
	}

	/**
	 * Subscribes to a topic.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param topicName The topic.
	 * @param qos The QoS level (0 to 2).
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean subscribeToTopic(ResourceNameEnum topicName, int qos)
	{
		return false;
	}

	/**
	 * Unsubscribes from a topic.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param topicName The topic.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean unsubscribeFromTopic(ResourceNameEnum topicName)
	{
		return false;
	}

	/**
	 * Sets the listener for connection events.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param listener The listener to use.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean setConnectionListener(IConnectionListener listener)
	{
		return false;
	}
	
	/**
	 * Sets the listener for incoming data.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param listener The listener to use.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean setDataMessageListener(IDataMessageListener listener)
	{
		return false;
	}
	
	// callbacks
	
	/**
	 * Called when an AUTH packet arrives.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param reasonCode The reason code of the AUTH packet.
	 * @param properties The MQTT v5 properties.
	 */
	@Override
	public void authPacketArrived(int reasonCode, MqttProperties properties)
	{
		// TODO: implement this callback
	}

	/**
	 * Called when the connection to the broker completes.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param reconnect True if this was a reconnect.
	 * @param serverURI The URI of the broker.
	 */
	@Override
	public void connectComplete(boolean reconnect, String serverURI)
	{
		// TODO: implement this callback
	}

	/**
	 * Called when a published message is delivered.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param token The token of the delivered message.
	 */
	@Override
	public void deliveryComplete(IMqttToken token)
	{
		// TODO: implement this callback
	}

	/**
	 * Called when the client is disconnected.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param disconnectResponse The disconnect details from the broker.
	 */
	@Override
	public void disconnected(MqttDisconnectResponse disconnectResponse)
	{
		// TODO: implement this callback
	}

	/**
	 * Called when an MQTT error occurs.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param exception The error that occurred.
	 */
	@Override
	public void mqttErrorOccurred(MqttException exception)
	{
		// TODO: implement this callback
	}

	/**
	 * Called when a message arrives on a subscribed topic.
	 * 
	 * Not implemented: the GDA uses {@link MqttClientConnector} (MQTT 3.1.1), so
	 * this stays a shell.
	 * 
	 * @param topic The topic the message arrived on.
	 * @param msg The message to publish.
	 * @throws Exception Not thrown by this shell.
	 */
	@Override
	public void messageArrived(String topic, MqttMessage msg) throws Exception
	{
		// TODO: implement this callback
	}

	
	// private methods
	
	/**
	 * Called by the constructor to set the MQTT client parameters to be used for the connection.
	 * 
	 * @param configSectionName The name of the configuration section to use for
	 * the MQTT client configuration parameters.
	 */
	private void initClientParameters(String configSectionName)
	{
		// TODO: implement this
	}
	
	/**
	 * Called by {@link #initClientParameters(String)} to load credentials.
	 * 
	 * @param configSectionName The name of the configuration section to use for
	 * the MQTT client configuration parameters.
	 */
	private void initCredentialConnectionParameters(String configSectionName)
	{
		// TODO: implement this
	}
	
	/**
	 * Called by {@link #initClientParameters(String)} to enable encryption.
	 * 
	 * @param configSectionName The name of the configuration section to use for
	 * the MQTT client configuration parameters.
	 */
	private void initSecureConnectionParameters(String configSectionName)
	{
		// TODO: implement this
	}

}
