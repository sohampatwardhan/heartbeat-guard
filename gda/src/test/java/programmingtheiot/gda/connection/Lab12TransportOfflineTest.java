package programmingtheiot.gda.connection;

import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import programmingtheiot.common.ResourceNameEnum;
import static org.junit.Assert.*;

public class Lab12TransportOfflineTest
{
    @Test public void requestBuildsHttpsPostAndTimestampedBodyWithoutSending() throws Exception
    {
        var request = new UbidotsHttpsTelemetry("offline-test-token").build(
            "/v1.6/devices/Lab-A/Power-Watts", "{\"value\":118,\"timestamp\":1700000000000}");
        assertEquals("POST", request.method());
        assertEquals("https://industrial.api.ubidots.com/api/v1.6/devices/lab-a/", request.uri().toString());
        assertEquals("offline-test-token", request.headers().firstValue("X-Auth-Token").orElseThrow());
        assertEquals("application/json", request.headers().firstValue("Content-Type").orElseThrow());
        var body = new ByteArrayOutputStream();
        var done = new CompletableFuture<Void>();
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<ByteBuffer>() {
            public void onSubscribe(Flow.Subscription s) { s.request(Long.MAX_VALUE); }
            public void onNext(ByteBuffer b) { byte[] a = new byte[b.remaining()]; b.get(a); body.writeBytes(a); }
            public void onError(Throwable t) { done.completeExceptionally(t); }
            public void onComplete() { done.complete(null); }
        });
        done.get(2, TimeUnit.SECONDS);
        var sample = JsonParser.parseString(body.toString(StandardCharsets.UTF_8))
            .getAsJsonObject().getAsJsonObject("power-watts");
        assertEquals(118, sample.get("value").getAsInt());
        assertEquals(1700000000000L, sample.get("timestamp").getAsLong());
    }

    @Test public void commandRoutesOnlyToNamedDeviceWithoutBroker()
    {
        var sent = new java.util.ArrayList<String>();
        var connector = new MqttClientConnector() {
            @Override protected boolean publishMessage(String topic, byte[] payload, int qos) {
                sent.add(topic);
                return true;
            }
        };
        var resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE;
        assertTrue(connector.publishMessage(resource, "alpha", "{}", 1));
        assertTrue(connector.publishMessage(resource, "beta", "{}", 1));
        assertFalse(connector.publishMessage(resource, "+", "{}", 1));
        assertFalse(connector.publishMessage(resource, "alpha/beta", "{}", 1));
        assertEquals(java.util.List.of(
            resource.getProductName() + "/alpha/" + resource.getResourceType(),
            resource.getProductName() + "/beta/" + resource.getResourceType()), sent);
    }
}
