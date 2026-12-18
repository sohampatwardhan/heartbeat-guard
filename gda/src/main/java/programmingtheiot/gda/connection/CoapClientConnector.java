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

import java.util.logging.Level;
import java.util.logging.Logger;

import org.eclipse.californium.core.CoapClient;
import org.eclipse.californium.core.CoapResponse;
import org.eclipse.californium.core.WebLink;
import org.eclipse.californium.core.coap.CoAP.ResponseCode;
import org.eclipse.californium.core.coap.MediaTypeRegistry;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;

import programmingtheiot.data.DataUtil;

/**
 * Shell representation of class for student implementation.
 *
 */
public class CoapClientConnector implements IRequestResponseClient
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(CoapClientConnector.class.getName());
	
	// params
	
	
	// constructors
	
	/**
	 * Default.
	 * 
	 * All config data will be loaded from the config file.
	 */
	public CoapClientConnector()
	{
	}
		
	/**
	 * Constructor.
	 * 
	 * @param host The host name or IP address of the CoAP server.
	 * @param isSecure True to use DTLS (coaps).
	 * @param enableConfirmedMsgs True to send confirmable (CON) messages.
	 */
	public CoapClientConnector(String host, boolean isSecure, boolean enableConfirmedMsgs)
	{
	}
	
	
	// public methods
	
	/**
	 * Sends a discovery request.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param timeout The seconds to wait for a response.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean sendDiscoveryRequest(int timeout)
	{
		return false;
	}

	/**
	 * Sends a DELETE request.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param resource The resource to use.
	 * @param name An optional name added to the resource path.
	 * @param enableCON True to send a confirmable (CON) message.
	 * @param timeout The seconds to wait for a response.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean sendDeleteRequest(ResourceNameEnum resource, String name, boolean enableCON, int timeout)
	{
		return false;
	}

	/**
	 * Sends a GET request.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param resource The resource to use.
	 * @param name An optional name added to the resource path.
	 * @param enableCON True to send a confirmable (CON) message.
	 * @param timeout The seconds to wait for a response.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean sendGetRequest(ResourceNameEnum resource, String name, boolean enableCON, int timeout)
	{
		return false;
	}

	/**
	 * Sends a POST request.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param resource The resource to use.
	 * @param name An optional name added to the resource path.
	 * @param enableCON True to send a confirmable (CON) message.
	 * @param payload The message payload.
	 * @param timeout The seconds to wait for a response.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean sendPostRequest(ResourceNameEnum resource, String name, boolean enableCON, String payload, int timeout)
	{
		return false;
	}

	/**
	 * Sends a PUT request.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param resource The resource to use.
	 * @param name An optional name added to the resource path.
	 * @param enableCON True to send a confirmable (CON) message.
	 * @param payload The message payload.
	 * @param timeout The seconds to wait for a response.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean sendPutRequest(ResourceNameEnum resource, String name, boolean enableCON, String payload, int timeout)
	{
		return false;
	}

	/**
	 * Sets the listener for incoming data.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param listener The listener to use.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean setDataMessageListener(IDataMessageListener listener)
	{
		return false;
	}

	/**
	 * Clears the endpoint path.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 */
	public void clearEndpointPath()
	{
	}
	
	/**
	 * Sets the endpoint path for the given resource.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param resource The resource to use.
	 */
	public void setEndpointPath(ResourceNameEnum resource)
	{
	}
	
	/**
	 * Starts observing a resource.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param resource The resource to use.
	 * @param name An optional name added to the resource path.
	 * @param ttl The seconds the observation should last.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean startObserver(ResourceNameEnum resource, String name, int ttl)
	{
		return false;
	}

	/**
	 * Stops observing a resource.
	 * 
	 * Not implemented: the GDA is the CoAP server (Lab Module 08) and the CDA is
	 * the client (Lab Module 09), so this stays a shell.
	 * 
	 * @param resourceType The resource to use.
	 * @param name An optional name added to the resource path.
	 * @param timeout The seconds to wait for a response.
	 * @return boolean Always false, as this is a shell.
	 */
	@Override
	public boolean stopObserver(ResourceNameEnum resourceType, String name, int timeout)
	{
		return false;
	}

	
	// private methods
	
}
