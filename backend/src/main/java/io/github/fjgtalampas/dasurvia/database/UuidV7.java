package io.github.fjgtalampas.dasurvia.database;

import java.security.SecureRandom;
import java.util.UUID;

/** IDs that sort by the time they were made (RFC 9562, version 7). The other 74 bits are random. */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {}

    public static UUID next() {
        long timeAndVersion = System.currentTimeMillis() << 16 | 0x7000 | RANDOM.nextInt(0x1000);
        long variantAndRandom = 0x8000_0000_0000_0000L | RANDOM.nextLong() >>> 2;
        return new UUID(timeAndVersion, variantAndRandom);
    }
}
