package io.github.fjgtalampas.dasurvia;

import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/** One real PostgreSQL for all tests: the image from compose.yaml, the same users, and every migration. */
public final class TestDatabase {

    private static final PostgreSQLContainer POSTGRES = start();
    private static final JdbcClient MIGRATOR = JdbcClient.create(migratorPool("dasurvia"));

    static {
        flyway("dasurvia").load().migrate();
    }

    private TestDatabase() {}

    public static void useIn(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> url("dasurvia"));
    }

    /** Sees every clinic. Tests use it to prepare data and to check what was really saved. */
    public static JdbcClient asMigrator() {
        return MIGRATOR;
    }

    /** The app's own user, without the app's safety wrapper. */
    public static HikariDataSource appPool(int connections) {
        return pool("dasurvia", "dasurvia_app", "local-only-app", connections);
    }

    public static HikariDataSource migratorPool(String database) {
        return pool(database, "dasurvia_migrator", "local-only-migrator", 4);
    }

    public static HikariDataSource pool(String database, String user, String password, int connections) {
        var pool = new HikariDataSource();
        pool.setJdbcUrl(url(database));
        pool.setUsername(user);
        pool.setPassword(password);
        pool.setMaximumPoolSize(connections);
        pool.setMinimumIdle(0);
        return pool;
    }

    public static FluentConfiguration flyway(String database) {
        return Flyway.configure()
                .dataSource(url(database), "dasurvia_migrator", "local-only-migrator")
                .locations("classpath:db/migration");
    }

    public static void asSuperuser(String... statements) {
        try (var connection = POSTGRES.createConnection("");
                var statement = connection.createStatement()) {
            for (var sql : statements) {
                statement.execute(sql);
            }
        } catch (java.sql.SQLException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static String url(String database) {
        return "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + database;
    }

    private static PostgreSQLContainer start() {
        var container = new PostgreSQLContainer(
                        DockerImageName.parse(imageFromCompose()).asCompatibleSubstituteFor("postgres"))
                .withDatabaseName("dasurvia")
                .withCopyFileToContainer(
                        MountableFile.forHostPath(Path.of("../db/roles.sql")),
                        "/docker-entrypoint-initdb.d/roles.sql");
        container.start();
        return container;
    }

    private static String imageFromCompose() {
        try {
            var image = Pattern.compile("image: (postgres:\\S+)").matcher(Files.readString(Path.of("../compose.yaml")));
            if (!image.find()) {
                throw new IllegalStateException("compose.yaml has no postgres image");
            }
            return image.group(1);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
