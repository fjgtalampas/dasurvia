package io.github.fjgtalampas.dasurvia.audit;

import java.util.UUID;

/** Who made a change: a person who works at the clinic, an operator, or a scheduled job. */
public record Actor(Type type, UUID id) {

    public enum Type {
        MEMBER,
        OPERATOR,
        JOB
    }

    public static Actor member(UUID id) {
        return new Actor(Type.MEMBER, id);
    }
}
