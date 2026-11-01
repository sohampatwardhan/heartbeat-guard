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

import org.eclipse.californium.core.CoapHandler;
import org.eclipse.californium.core.CoapResponse;

import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SystemPerformanceData;

/**
 * Handles OBSERVE notifications that carry {@link SystemPerformanceData}
 * as JSON. Each successful notification is converted and passed to the listener.
 */
public class SystemPerformanceObserverHandler implements CoapHandler
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(SystemPerformanceObserverHandler.class.getName());
	
	// params
	
	private IDataMessageListener dataMsgListener = null;
	private ResourceNameEnum resourceType = null;
	
	
	// constructors
	
	/**
	 * @param dataMsgListener The listener that receives each update.
	 * @param resourceType The resource the observation was registered on.
	 */
	public SystemPerformanceObserverHandler(
		IDataMessageListener dataMsgListener, ResourceNameEnum resourceType)
	{
		super();
		
		this.dataMsgListener = dataMsgListener;
		this.resourceType = resourceType;
	}
	
	
	// public methods
	
	/**
	 * Logs an observation error. Californium calls this when the
	 * observation fails or is rejected.
	 */
	@Override
	public void onError()
	{
		_Logger.warning("Handling CoAP error for system performance observation...");
	}
	
	/**
	 * Converts a successful notification into {@link SystemPerformanceData}
	 * and passes it to the listener.
	 * 
	 * @param response The notification from the server.
	 */
	@Override
	public void onLoad(CoapResponse response)
	{
		if (response != null && response.isSuccess()) {
			String jsonData = response.getResponseText();
			
			_Logger.info(
				"Received CoAP response (payload should be SystemPerformanceData in JSON): " + jsonData);
			
			if (this.dataMsgListener != null && jsonData != null && ! jsonData.isBlank()) {
				SystemPerformanceData data =
					DataUtil.getInstance().jsonToSystemPerformanceData(jsonData);
				
				this.dataMsgListener.handleSystemPerformanceMessage(this.resourceType, data);
			}
		} else {
			_Logger.warning(
				"Response received with error: " + (response == null ? "null" : response.getCode()));
		}
	}
	
}
