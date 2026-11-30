
package com.proyecto.monitor.controller;

import com.proyecto.monitor.MeasurementRequest;
import com.proyecto.monitor.entity.Measurement;
import com.proyecto.monitor.entity.MonitoringSession;

import com.proyecto.monitor.repository.MeasurementRepository;
import com.proyecto.monitor.repository.SessionRepository;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/measurements")
public class MeasurementController {

    private final MeasurementRepository measurementRepository;
    private final SessionRepository sessionRepository;

    public MeasurementController(
            MeasurementRepository measurementRepository,
            SessionRepository sessionRepository) {

        this.measurementRepository = measurementRepository;
        this.sessionRepository = sessionRepository;
    }

    // Comprobar funcionamiento del servidor
    @GetMapping("/health")
    public Map<String, String> health() {

        return Map.of(
            "status", "OK",
            "message", "Servidor funcionando"
        );
    }

    // Consultar mediciones de una sesion
    @GetMapping("/session/{sessionId}")
    public ResponseEntity<?> getMeasurementsBySession(
            @PathVariable Long sessionId) {

        if (!sessionRepository.existsById(sessionId)) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(
            measurementRepository
                .findTop500BySession_IdOrderByReceivedAtDesc(sessionId)
        );
    }

    // Recibir mediciones del MAX30102
    @PostMapping
    public ResponseEntity<?> receiveMeasurement(
            @RequestBody MeasurementRequest data) {

        if (data.sessionId() == null) {

            return ResponseEntity.badRequest().body(
                Map.of(
                    "status", "error",
                    "message", "Debe indicar el sessionId"
                )
            );
        }

        Optional<MonitoringSession> sessionFound =
                sessionRepository.findById(data.sessionId());

        if (sessionFound.isEmpty()) {

            return ResponseEntity.badRequest().body(
                Map.of(
                    "status", "error",
                    "message", "La sesion no existe"
                )
            );
        }

        MonitoringSession session = sessionFound.get();

        if (!"ACTIVE".equals(session.getStatus())) {

            return ResponseEntity.badRequest().body(
                Map.of(
                    "status", "error",
                    "message", "La sesion ya esta finalizada"
                )
            );
        }

        Measurement measurement =
                new Measurement(data, session);

        Measurement saved =
                measurementRepository.save(measurement);

        System.out.println();
        System.out.println("====== NUEVA MEDICION MAX30102 ======");

        System.out.println("ID: " + saved.getId());

        System.out.println("Sesion: " + data.sessionId());

        System.out.println("Dispositivo: " + data.deviceId());

        System.out.println("RED: " + data.redRaw());

        System.out.println("IR: " + data.irRaw());

        System.out.println("BPM: " + data.bpm());

        System.out.println("SpO2: " + data.spo2());

        System.out.println("BPM valido: " + data.validBpm());

        System.out.println("SpO2 valido: " + data.validSpo2());

        System.out.println("Guardado correctamente en MySQL.");

        System.out.println("====================================");

        return ResponseEntity.ok(
            Map.of(
                "status", "saved",
                "id", saved.getId(),
                "deviceId", data.deviceId(),
                "sessionId", session.getId()
            )
        );
    }
}
