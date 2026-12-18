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

package programmingtheiot.data;

import java.io.Serializable;

import programmingtheiot.common.ConfigConst;

/**
 * Data container for an actuator command or the response to one. Carries
 * the command (e.g. ON / OFF), a float value, optional state data and a
 * response flag.
 * <p>
 * Field names match the CDA's Python ActuatorData – the JSON from either
 * app maps onto the other's container.
 */
public class ActuatorData extends BaseIotData implements Serializable
{
	// static
	
	private static final long serialVersionUID = 4513720885237101551L;
	
	// private var's
	
	private int     command    = ConfigConst.DEFAULT_COMMAND;
	private float   value      = ConfigConst.DEFAULT_VAL;
	private boolean isResponse = false;
	private String  stateData  = "";
	
	// constructors
	
	/**
	 * Default. Uses the base class defaults (name, location ID and time stamp).
	 * 
	 */
	public ActuatorData()
	{
		super();
	}
	
	
	// public methods
	
	/**
	 * Returns the actuator command.
	 * 
	 * @return int The command. Default is {@link ConfigConst#DEFAULT_COMMAND}.
	 */
	public int getCommand()
	{
		return this.command;
	}
	
	/**
	 * Returns the state data (e.g. text for an LED display).
	 * 
	 * @return String The state data. Default is an empty string.
	 */
	public String getStateData()
	{
		return this.stateData;
	}
	
	/**
	 * Returns the actuator value (e.g. the HVAC set point).
	 * 
	 * @return float The value. Default is {@link ConfigConst#DEFAULT_VAL}.
	 */
	public float getValue()
	{
		return this.value;
	}
	
	/**
	 * Checks if this instance is a response to a command.
	 * 
	 * @return boolean True if {@link #setAsResponse()} was called; false otherwise.
	 */
	public boolean isResponseFlagEnabled()
	{
		return this.isResponse;
	}
	
	/**
	 * Flags this instance as a response and updates the time stamp.
	 * 
	 */
	public void setAsResponse()
	{
		updateTimeStamp();
		this.isResponse = true;
	}
	
	/**
	 * Sets the actuator command and updates the time stamp.
	 * 
	 * @param command The command to set (e.g. {@link ConfigConst#ON_COMMAND}).
	 */
	public void setCommand(int command)
	{
		updateTimeStamp();
		this.command = command;
	}
	
	/**
	 * Sets the state data and updates the time stamp. A null value is ignored.
	 * 
	 * @param stateData The state data to set.
	 */
	public void setStateData(String stateData)
	{
		updateTimeStamp();
		
		if (stateData != null) {
			this.stateData = stateData;
		}
	}
	
	/**
	 * Sets the actuator value and updates the time stamp.
	 * 
	 * @param val The value to set.
	 */
	public void setValue(float val)
	{
		updateTimeStamp();
		this.value = val;
	}
	
	/**
	 * Returns a string representation of this instance. This will invoke the base class
	 * {@link #toString()} method, then append the output from this call.
	 * 
	 * @return String The string representing this instance, returned in CSV 'key=value' format.
	 */
	public String toString()
	{
		StringBuilder sb = new StringBuilder(super.toString());
		
		sb.append(',');
		sb.append(ConfigConst.COMMAND_PROP).append('=').append(this.getCommand()).append(',');
		sb.append(ConfigConst.IS_RESPONSE_PROP).append('=').append(this.isResponseFlagEnabled()).append(',');
		sb.append(ConfigConst.STATE_DATA_PROP).append('=').append(this.getStateData()).append(',');
		sb.append(ConfigConst.VALUE_PROP).append('=').append(this.getValue());
		
		return sb.toString();
	}
	
	
	// protected methods
	
	/**
	 * Copies the command, value, state data and response flag from another
	 * ActuatorData. Anything else is ignored.
	 * 
	 * @param data The ActuatorData to copy from.
	 */
	protected void handleUpdateData(BaseIotData data)
	{
		if (data instanceof ActuatorData) {
			ActuatorData aData = (ActuatorData) data;
			
			this.setCommand(aData.getCommand());
			this.setValue(aData.getValue());
			this.setStateData(aData.getStateData());
			
			if (aData.isResponseFlagEnabled()) {
				this.isResponse = true;
			}
		}
	}
	
}
