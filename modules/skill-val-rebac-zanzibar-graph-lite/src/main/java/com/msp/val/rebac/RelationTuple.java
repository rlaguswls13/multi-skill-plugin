package com.msp.val.rebac;

/**
 * Immutable Zanzibar-style relationship tuple: {@code (object, relation, subject)}.
 * <p>
 * Example direct tuple: {@code ("doc:readme", "viewer", "user:alice")}<br>
 * Example userset tuple: {@code ("doc:readme", "viewer", "group:engineering#member")}
 */
public record RelationTuple(String object, String relation, String subject) {

    public RelationTuple {
        object = requireNonBlank(object, "object");
        relation = requireNonBlank(relation, "relation");
        subject = requireNonBlank(subject, "subject");
    }

    public boolean isUsersetSubject() {
        int hash = subject.indexOf('#');
        return hash > 0 && hash < subject.length() - 1;
    }

    public String usersetObject() {
        if (!isUsersetSubject()) {
            throw new IllegalStateException("Subject is not a userset: " + subject);
        }
        return subject.substring(0, subject.indexOf('#'));
    }

    public String usersetRelation() {
        if (!isUsersetSubject()) {
            throw new IllegalStateException("Subject is not a userset: " + subject);
        }
        return subject.substring(subject.indexOf('#') + 1);
    }

    public String objectNamespace() {
        int colon = object.indexOf(':');
        return colon > 0 ? object.substring(0, colon) : object;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be null or blank");
        }
        return value.trim();
    }
}
