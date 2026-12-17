package programmingtheiot.gda.connection;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.logging.Logger;

/** Sends gateway telemetry to the Ubidots Devices API over HTTPS. */
final class UbidotsHttpsTelemetry
{
	private static final Logger LOGGER = Logger.getLogger(UbidotsHttpsTelemetry.class.getName());
	private static final String BASE = "https://industrial.api.ubidots.com/api/v1.6/devices/";
	private final HttpClient client = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NEVER).build();
	private final String token;

	UbidotsHttpsTelemetry(String token)
	{
		if (token == null || token.isBlank()) {
			throw new IllegalArgumentException("An Ubidots token is required");
		}
		this.token = token;
	}

	/** Creates a timestamped request without connecting to the service. */
	HttpRequest build(String topic, String payload)
	{
		final String prefix = "/v1.6/devices/";
		if (topic == null || !topic.startsWith(prefix)) {
			throw new IllegalArgumentException("Unexpected Ubidots telemetry topic");
		}
		String[] labels = topic.substring(prefix.length()).toLowerCase(Locale.ROOT).split("/", -1);
		if (labels.length != 2 || !labels[0].matches("[a-z0-9_-]+") || !labels[1].matches("[a-z0-9_-]+")) {
			throw new IllegalArgumentException("Invalid Ubidots device or variable label");
		}
		JsonObject body = new JsonObject();
		body.add(labels[1], JsonParser.parseString(payload).getAsJsonObject());
		return HttpRequest.newBuilder(URI.create(BASE + labels[0] + "/"))
			.timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
			.header("X-Auth-Token", token).POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
	}

	/** Sends one queued measurement and reports only success or sanitized status. */
	boolean publish(String topic, String payload)
	{
		try {
			int status = client.send(build(topic, payload), HttpResponse.BodyHandlers.discarding()).statusCode();
			if (status < 200 || status >= 300) {
				LOGGER.warning("Ubidots HTTPS telemetry returned HTTP " + status);
				return false;
			}
			LOGGER.info("Ubidots HTTPS telemetry accepted: " + topic);
			return true;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		} catch (IOException | IllegalArgumentException e) {
			LOGGER.warning("Ubidots HTTPS telemetry failed: " + e.getClass().getSimpleName());
			return false;
		}
	}
}
