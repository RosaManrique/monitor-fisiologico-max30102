
package com.proyecto.monitor.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.proyecto.monitor.MeasurementRequest;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "measurements")
public class Measurement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private MonitoringSession session;

    @Column(name = "device_id")
    private String deviceId;

    @Column(name = "uptime_ms")
    private long uptimeMs;

    @Column(name = "red_raw")
    private long redRaw;

    @Column(name = "ir_raw")
    private long irRaw;

    @Column(name = "bpm")
    private int bpm;

    @Column(name = "spo2")
    private int spo2;

    @Column(name = "valid_bpm")
    private boolean validBpm;

    @Column(name = "valid_spo2")
    private boolean validSpo2;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    public Measurement() {
    }

    public Measurement(
            MeasurementRequest data,
            MonitoringSession session) {

        this.session = session;

        this.deviceId = data.deviceId();
        this.uptimeMs = data.uptimeMs();

        this.redRaw = data.redRaw();
        this.irRaw = data.irRaw();

        this.bpm = data.bpm();
        this.spo2 = data.spo2();

        this.validBpm = data.validBpm();
        this.validSpo2 = data.validSpo2();
    }

    @PrePersist
    public void prePersist() {

        if (receivedAt == null) {
            receivedAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public MonitoringSession getSession() {
        return session;
    }

    public void setSession(MonitoringSession session) {
        this.session = session;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public long getUptimeMs() {
        return uptimeMs;
    }

    public long getRedRaw() {
        return redRaw;
    }

    public long getIrRaw() {
        return irRaw;
    }

    public int getBpm() {
        return bpm;
    }

    public int getSpo2() {
        return spo2;
    }

    public boolean isValidBpm() {
        return validBpm;
    }

    public boolean isValidSpo2() {
        return validSpo2;
    }

    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }
}
