package io.github.fjgtalampas.dasurvia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assumptions.assumeThat;

import java.io.IOException;
import java.net.ConnectException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Starts the real server and talks to it over the network, as a browser would. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class RunningAppTest {

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        TestDatabase.useIn(properties);
    }

    @Test
    void healthSaysUpWithoutDetails() throws Exception {
        var response = get("/actuator/health");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"groups\":[\"liveness\",\"readiness\"],\"status\":\"UP\"}");
    }

    @Test
    void otherManagementEndpointsAreNotExposed() throws Exception {
        for (var endpoint : List.of("env", "beans", "configprops", "heapdump", "loggers", "modulith")) {
            assertThat(get("/actuator/" + endpoint).statusCode()).as(endpoint).isEqualTo(404);
        }
    }

    @Test
    void theAppServesThePageAndItsScript() throws Exception {
        var page = get("/");
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("<div id=\"root\">");

        var script = Pattern.compile("src=\"(/assets/[^\"]+\\.js)\"").matcher(page.body());
        assertThat(script.find()).as("a built script in the page").isTrue();
        assertThat(get(script.group(1)).statusCode()).isEqualTo(200);
    }

    /** The page has its own addresses, which must also work after a reload or from a bookmark. */
    @Test
    void thePagesOwnAddressesOpenThePage() throws Exception {
        assertThat(get("/clinics/any-name").body()).isEqualTo(get("/").body());
        assertThat(get("/clinics/any-name/unknown").statusCode()).isEqualTo(404);
        assertThat(get("/unknown").statusCode()).isEqualTo(404);
    }

    /** Files in a jar carry an old date, so without this a browser could keep an old page for years. */
    @Test
    void browsersAskForANewPageEveryTime() throws Exception {
        for (var path : List.of("/", "/clinics/any-name")) {
            assertThat(get(path).headers().firstValue("Cache-Control")).as(path).contains("no-cache");
        }
    }

    /** "%61" is another way to write "a", and the server answers it all the same. */
    @Test
    void clinicDataIsNeverKeptHoweverTheAddressIsWritten() throws Exception {
        for (var path : List.of("/api/v1/orgs/any-name/booking-options", "/%61pi/v1/orgs/any-name/booking-options")) {
            assertThat(get(path).headers().firstValue("Cache-Control")).as(path).contains("no-store");
        }
    }

    /** Until US-002 there is no real sign-in, so nobody else on the network may reach the app (DEBT-01). */
    @Test
    void onlyThisComputerCanConnect() throws Exception {
        var otherAddresses = NetworkInterface.networkInterfaces()
                .flatMap(NetworkInterface::inetAddresses)
                .filter(Inet4Address.class::isInstance)
                .filter(address -> !address.isLoopbackAddress())
                .toList();
        assumeThat(otherAddresses).as("a network address to try").isNotEmpty();

        for (InetAddress address : otherAddresses) {
            assertThatExceptionOfType(ConnectException.class).as(address.toString()).isThrownBy(() -> connect(address));
        }
    }

    private void connect(InetAddress address) throws IOException {
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress(address, port), 2_000);
        }
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build();
            return client.send(request, BodyHandlers.ofString());
        }
    }
}
