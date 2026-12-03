package com.assetpilot.audit.grpc;

import com.assetpilot.audit.grpc.v1.AuditEvent;
import com.assetpilot.audit.store.AuditEventEntity;
import com.google.protobuf.Timestamp;

import java.time.Instant;

/** Conversion des entrées du journal vers les messages Protobuf. */
final class ProtoMapper {

    private ProtoMapper() {
    }

    static AuditEvent toProto(AuditEventEntity e) {
        return AuditEvent.newBuilder()
                .setSequence(e.getSequence())
                .setEventId(e.getEventId())
                .setType(e.getEventType())
                .setSource(e.getSource())
                .setActor(nullToEmpty(e.getActor()))
                .setSubject(nullToEmpty(e.getSubject()))
                .setOccurredAt(timestamp(e.getOccurredAt()))
                .setRecordedAt(timestamp(e.getRecordedAt()))
                .setPayloadJson(e.getPayload())
                .setPreviousHash(e.getPreviousHash())
                .setHash(e.getHash())
                .build();
    }

    static Timestamp timestamp(Instant instant) {
        return Timestamp.newBuilder().setSeconds(instant.getEpochSecond()).setNanos(instant.getNano()).build();
    }

    static Instant instant(Timestamp ts) {
        return Instant.ofEpochSecond(ts.getSeconds(), ts.getNanos());
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
