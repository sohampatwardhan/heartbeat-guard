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

package programmingtheiot.gda.connection.handlers;

import java.util.logging.Logger;

import org.eclipse.californium.core.CoapResource;
import org.eclipse.californium.core.coap.CoAP.ResponseCode;
import org.eclipse.californium.core.server.resources.CoapExchange;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;


/**
 * Default CoAP resource handler for every {@link ResourceNameEnum} entry
 * that has no dedicated handler. {@code CoapServerGateway} registers one
 * instance per remaining entry, so each one shows up in discovery and
 * answers a GET. PUT, POST and DELETE are logged and answered with 4.05
 * (Method Not Allowed), because nothing on the GDA consumes that data yet.
 */
public class GenericCoapResourceHandler extends CoapResource
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(GenericCoapResourceHandler.class.getName());
	
	// params
	
	private IDataMessageListener dataMsgListener = null;
	
	// constructors
	
	/**
	 * Constructor. Uses the last segment of the resource's path as the
	 * name, because Californium does not allow '/' in a resource name.
	 * {@code CoapServerGateway} builds the parent path around it.
	 * 
	 * @param resource Basically, the path (or topic)
	 */
	public GenericCoapResourceHandler(ResourceNameEnum resource)
	{
		this(resource.getResourceType());
	}
	
	/**
	 * Constructor.
	 * 
	 * @param resourceName The name of the resource.
	 */
	public GenericCoapResourceHandler(String resourceName)
	{
		super(resourceName);
		
		_Logger.fine("Generic resource handler created with name: " + resourceName);
	}
	
	
	// public methods
	
	/**
	 * Logs the DELETE and replies 4.05 (Method Not Allowed).
	 * 
	 * @param context The CoAP exchange for this request.
	 */
	@Override
	public void handleDELETE(CoapExchange context)
	{
		_Logger.info("DELETE not supported: " + super.getName());
		
		context.respond(ResponseCode.METHOD_NOT_ALLOWED);
	}
	
	/**
	 * Logs the GET and replies 2.05 (Content) with a short message, so a
	 * client can confirm the resource is registered.
	 * 
	 * @param context The CoAP exchange for this request.
	 */
	@Override
	public void handleGET(CoapExchange context)
	{
		_Logger.info("GET request handled: " + super.getURI());
		
		context.respond(ResponseCode.CONTENT, "GET successful.");
	}
	
	/**
	 * Logs the POST and replies 4.05 (Method Not Allowed).
	 * 
	 * @param context The CoAP exchange for this request.
	 */
	@Override
	public void handlePOST(CoapExchange context)
	{
		_Logger.info("POST not supported: " + super.getName());
		
		context.respond(ResponseCode.METHOD_NOT_ALLOWED);
	}
	
	/**
	 * Logs the PUT and replies 4.05 (Method Not Allowed).
	 * 
	 * @param context The CoAP exchange for this request.
	 */
	@Override
	public void handlePUT(CoapExchange context)
	{
		_Logger.info("PUT not supported: " + super.getName());
		
		context.respond(ResponseCode.METHOD_NOT_ALLOWED);
	}
	
	/**
	 * Stores the listener for later use. A null listener is ignored.
	 * 
	 * @param listener The data message listener.
	 */
	public void setDataMessageListener(IDataMessageListener listener)
	{
		if (listener != null) {
			this.dataMsgListener = listener;
		}
	}
	
}
