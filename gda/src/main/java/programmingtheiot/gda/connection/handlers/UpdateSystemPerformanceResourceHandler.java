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

import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;

import org.eclipse.californium.core.CoapResource;
import org.eclipse.californium.core.coap.CoAP.ResponseCode;
import org.eclipse.californium.core.server.resources.CoapExchange;

import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SystemPerformanceData;

/**
 * CoAP resource that accepts system-performance updates from the CDA.
 * <p>
 * A PUT carries {@link SystemPerformanceData} as UTF-8 JSON. The handler
 * converts it and hands it to {@link IDataMessageListener}. GET is logged
 * and answered; POST and DELETE are left to {@link CoapResource}, which
 * replies 4.05 (Method Not Allowed). The response is sent immediately so
 * Californium can piggyback it on the ACK.
 */
public class UpdateSystemPerformanceResourceHandler extends CoapResource
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(UpdateSystemPerformanceResourceHandler.class.getName());
	
	// params
	
	private IDataMessageListener dataMsgListener = null;
	
	
	// constructors
	
	/**
	 * Creates the handler. The name passed in is the leaf name
	 * (for example {@code SystemPerfMsg}); {@code CoapServerGateway}
	 * places it in the resource tree.
	 * 
	 * @param resourceName The leaf resource name.
	 */
	public UpdateSystemPerformanceResourceHandler(String resourceName)
	{
		super(resourceName);
		
		_Logger.info("Resource handler created with name: " + resourceName);
	}
	
	
	// public methods
	
	/**
	 * Logs the GET and replies 2.05 (Content). This resource is written
	 * by PUT; the GET exists so a client can confirm the resource is there.
	 * 
	 * @param context The CoAP exchange for this request.
	 */
	@Override
	public void handleGET(CoapExchange context)
	{
		_Logger.info("GET request handled: " + super.getName());
		
		context.respond(ResponseCode.CONTENT, "GET successful.");
	}
	
	/**
	 * Converts the PUT payload from JSON into {@link SystemPerformanceData}
	 * and passes it to the listener. Replies 2.04 (Changed) on success,
	 * 4.00 (Bad Request) when the payload cannot be parsed, and 5.03
	 * (Service Unavailable) when no listener is set.
	 * <p>
	 * The same payload sent again is still forwarded. Deduplicating a
	 * repeated message is left to the listener, which keeps this handler
	 * idempotent in the sense that it does not keep its own copy of the data.
	 * 
	 * @param context The CoAP exchange for this request.
	 */
	@Override
	public void handlePUT(CoapExchange context)
	{
		ResponseCode code = ResponseCode.NOT_ACCEPTABLE;
		
		if (this.dataMsgListener != null) {
			try {
				String jsonData = new String(context.getRequestPayload(), StandardCharsets.UTF_8);
				
				SystemPerformanceData sysPerfData =
					DataUtil.getInstance().jsonToSystemPerformanceData(jsonData);
				
				this.dataMsgListener.handleSystemPerformanceMessage(
					ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, sysPerfData);
				
				code = ResponseCode.CHANGED;
			} catch (Exception e) {
				_Logger.warning(
					"Failed to handle PUT request. Message: " + e.getMessage());
				
				code = ResponseCode.BAD_REQUEST;
			}
		} else {
			_Logger.warning(
				"No callback listener for request. Ignoring PUT.");
			
			code = ResponseCode.SERVICE_UNAVAILABLE;
		}
		
		String msg =
			"Update system perf data request handled: " + super.getName();
		
		context.respond(code, msg);
	}
	
	/**
	 * Stores the callback that receives converted
	 * {@link SystemPerformanceData}. A null listener is ignored.
	 * 
	 * @param listener The listener, normally the GDA's DeviceDataManager.
	 */
	public void setDataMessageListener(IDataMessageListener listener)
	{
		if (listener != null) {
			this.dataMsgListener = listener;
		}
	}
	
}
