package programmingtheiot.gda.app;

import java.util.LinkedHashMap;
import java.util.Map;

/** Tracks ordered energy telemetry independently for each connected device. */
final class EnergyHealthMonitor
{
	/** The current classification and numeric value for the dashboard. */
	enum Health { OK, SUSPECT, ALERT }

	/** One observed outcome. A rejected sample never refreshes liveness. */
	static final class Observation
	{
		final Health health;
		final boolean accepted;
		final boolean changed;
		final long missed;

		Observation(Health health, boolean accepted, boolean changed, long missed)
		{
			this.health = health;
			this.accepted = accepted;
			this.changed = changed;
			this.missed = missed;
		}
	}

	private static final int MAX_DEVICES = 64;
	private final Map<String, State> states = new LinkedHashMap<>();
	private final long staleNanos;

	EnergyHealthMonitor(long staleNanos)
	{
		if (staleNanos <= 0) {
			throw new IllegalArgumentException("Stale timeout must be positive");
		}
		this.staleNanos = staleNanos;
	}

	/** Classifies a decoded sample, using gateway monotonic receive time. */
	synchronized Observation accept(String device, String session, long sequence, long now)
	{
		if (device == null || device.isBlank() || session == null || session.isBlank() || sequence < 1) {
			return new Observation(Health.SUSPECT, false, false, 0);
		}

		State state = states.get(device);
		if (state == null) {
			if (states.size() >= MAX_DEVICES) {
				return new Observation(Health.SUSPECT, false, false, 0);
			}
			state = new State(session, sequence, now);
			states.put(device, state);
			return new Observation(Health.OK, true, true, 0);
		}

		if (!state.session.equals(session)) {
			// A new session may start only after the previous session has gone stale.
			if (sequence != 1 || now - state.lastAccepted < staleNanos) {
				return new Observation(state.health, false, false, state.missed);
			}
			states.put(device, new State(session, sequence, now));
			return new Observation(Health.OK, true, state.health != Health.OK, state.missed);
		}

		Health before = state.health;
		if (sequence <= state.sequence) {
			if (before == Health.OK) {
				state.health = Health.SUSPECT;
			}
			return new Observation(state.health, false, state.health != before, state.missed);
		}

		long gap = sequence - state.sequence - 1;
		state.missed += gap;
		state.sequence = sequence;
		state.lastAccepted = now;
		state.health = gap >= 3 ? Health.ALERT : gap > 0 ? Health.SUSPECT : Health.OK;
		return new Observation(state.health, true, state.health != before, state.missed);
	}

	/** Return newly stale devices once per transition, with cumulative missed count. */
	synchronized Map<String, Observation> expire(long now)
	{
		Map<String, Observation> transitions = new LinkedHashMap<>();
		states.forEach((device, state) -> {
			if (state.health != Health.ALERT && now - state.lastAccepted >= staleNanos) {
				state.health = Health.ALERT;
				transitions.put(device, new Observation(Health.ALERT, false, true, state.missed));
			}
		});
		return transitions;
	}

	private static final class State
	{
		final String session;
		long sequence;
		long lastAccepted;
		long missed;
		Health health = Health.OK;

		State(String session, long sequence, long now)
		{
			this.session = session;
			this.sequence = sequence;
			this.lastAccepted = now;
		}
	}
}
