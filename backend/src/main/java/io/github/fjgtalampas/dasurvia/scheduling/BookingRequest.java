package io.github.fjgtalampas.dasurvia.scheduling;

import io.github.fjgtalampas.dasurvia.audit.Actor;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

/**
 * What staff ask for. The start is a time at the branch, as staff type it (BR-01). The request key is new for each
 * booking and the same for each retry of it (INV-06).
 */
public record BookingRequest(
        UUID requestKey,
        UUID branchId,
        UUID practitionerId,
        UUID clientId,
        UUID serviceId,
        LocalDateTime startsAt,
        Duration length) {

    /** Tells a real retry from the same key used for something else. Covers the sender and every detail. */
    String fingerprint(Actor sender) {
        var details = String.join(
                "|",
                sender.type().name(),
                sender.id().toString(),
                branchId.toString(),
                practitionerId.toString(),
                clientId.toString(),
                serviceId.toString(),
                startsAt.toString(),
                length.toString());
        try {
            var hash = MessageDigest.getInstance("SHA-256").digest(details.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Every Java has SHA-256", impossible);
        }
    }
}
