package io.github.fjgtalampas.dasurvia.identity;

import io.github.fjgtalampas.dasurvia.web.ApiProblem;
import java.util.UUID;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Decides whether the signed-in person may use the clinic in the address.
 *
 * <p>DEBT-01: there is no sign-in yet. Everyone who can reach the app is one fixed user of one clinic, which is why the
 * app only listens on this computer. US-002 replaces this with real sessions and memberships.
 */
@Component
@EnableConfigurationProperties(ClinicAccess.TemporaryUser.class)
public class ClinicAccess {

    /** The signed-in person, working in one clinic. */
    public record ClinicUser(UUID userId, UUID clinicId) {}

    @ConfigurationProperties("dasurvia.temporary-user")
    record TemporaryUser(UUID id, UUID clinicId, String clinicSlug) {}

    private final TemporaryUser user;

    ClinicAccess(TemporaryUser user) {
        this.user = user;
    }

    /** A clinic this person can't use gets the same answer as one that doesn't exist. */
    public ClinicUser enter(String slug) {
        if (!user.clinicSlug().equals(slug)) {
            throw ApiProblem.notFound();
        }
        return new ClinicUser(user.id(), user.clinicId());
    }
}
