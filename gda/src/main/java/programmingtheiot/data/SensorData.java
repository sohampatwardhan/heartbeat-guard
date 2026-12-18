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
 * Data container for a single sensor reading (e.g. temperature).
 * <p>
 * Field names match the CDA's Python SensorData – the JSON from either
 * app maps onto the other's container.
 */
public class SensorData extends BaseIotData implements Serializable
{
	// static
	
	private static final long serialVersionUID = -2903478310227154326L;
	
	// private var's
	
	private float value = ConfigConst.DEFAULT_VAL;
	
	// constructors
	
	private String heartbeatSession;
	private long heartbeatSequence;

	/** @return The boot session from a simulated power reading, or null. */
	public String getHeartbeatSession()
	{
		return this.heartbeatSession;
	}

	/** @return The positive sequence of a heartbeat, or zero for other readings. */
	public long getHeartbeatSequence()
	{
		return this.heartbeatSequence;
	}

	/**
	 * Default. Uses the base class defaults (name, location ID and time stamp).
	 * 
	 */
	public SensorData()
	{
		super();
	}
	
	/**
	 * Constructor that also sets the type ID.
	 * 
	 * @param sensorType The sensor type ID (e.g. {@link ConfigConst#TEMP_SENSOR_TYPE}).
	 */
	public SensorData(int sensorType)
	{
		super();
		
		super.setTypeID(sensorType);
	}
	
	
	// public methods
	
	/**
	 * Returns the sensor reading.
	 * 
	 * @return float The value. Default is {@link ConfigConst#DEFAULT_VAL}.
	 */
	public float getValue()
	{
		return this.value;
	}
	
	/**
	 * Sets the sensor reading and updates the time stamp.
	 * 
	 * @param val The value to set.
	 */
	public void setValue(float val)
	{
		super.updateTimeStamp();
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
		sb.append(ConfigConst.VALUE_PROP).append('=').append(this.getValue());
		
		return sb.toString();
	}
	
	
	// protected methods
	
	/**
	 * Copies the value from another SensorData. Anything else is ignored.
	 * 
	 * @param data The SensorData to copy from.
	 */
	protected void handleUpdateData(BaseIotData data)
	{
		if (data instanceof SensorData) {
			SensorData sData = (SensorData) data;
			
			this.setValue(sData.getValue());
		}
	}
	
}
