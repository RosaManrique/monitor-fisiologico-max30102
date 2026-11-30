
package com.proyecto.monitor;

public record MeasurementRequest(
        String deviceId,
        long uptimeMs,
        long redRaw,
        long irRaw,
        int bpm,
        int spo2,
        boolean validBpm,
        boolean validSpo2,
        Long sessionId
) {
}
