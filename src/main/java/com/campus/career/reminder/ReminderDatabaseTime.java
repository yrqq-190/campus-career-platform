package com.campus.career.reminder;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** MySQL DATETIME has no offset. Store and compare M6 times in UTC. */
final class ReminderDatabaseTime {

    private ReminderDatabaseTime() {
    }

    static LocalDateTime toDatabase(OffsetDateTime dateTime) {
        return dateTime == null ? null : dateTime.withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime().withNano(0);
    }

    static OffsetDateTime fromDatabase(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.atOffset(ZoneOffset.UTC);
    }
}
