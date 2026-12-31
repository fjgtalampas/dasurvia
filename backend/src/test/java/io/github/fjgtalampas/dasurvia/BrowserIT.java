package io.github.fjgtalampas.dasurvia;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** TC-01 and TC-09: starts the app with a new clinic and a fixed date, then runs the browser tests in frontend/e2e. */
@Import(TestClock.Config.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class BrowserIT {

    private static final TestClinic CLINIC = TestClinic.create();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        TestDatabase.useIn(properties);
        properties.add("dasurvia.temporary-user.id", UUID::randomUUID);
        properties.add("dasurvia.temporary-user.clinic-id", CLINIC::id);
        properties.add("dasurvia.temporary-user.clinic-slug", CLINIC::slug);
    }

    @Test
    void theBrowserTestsPass() throws Exception {
        TestDatabase.asMigrator()
                .sql("INSERT INTO service (organization_id, id, name, usual_minutes) VALUES (?, ?, 'Assessment', 30)")
                .params(CLINIC.id(), UUID.randomUUID())
                .update();
        var frontend = new File("../frontend").getCanonicalFile();
        var command = new ProcessBuilder(
                        new File(frontend, ".node/node/node").getPath(), "node_modules/@playwright/test/cli.js", "test")
                .directory(frontend)
                .redirectErrorStream(true);
        command.environment().put("DASURVIA_URL", "http://127.0.0.1:" + port);
        command.environment().put("DASURVIA_CLINIC", CLINIC.slug());

        var browserTests = command.start();
        try (var output = browserTests.inputReader()) {
            output.lines().forEach(System.out::println);
        }

        assertThat(browserTests.waitFor(1, TimeUnit.MINUTES)).isTrue();
        assertThat(browserTests.exitValue()).as("see the browser test output above").isZero();
    }
}
