
package com.proyecto.monitor.controller;

import com.proyecto.monitor.entity.MonitoringSession;
import com.proyecto.monitor.entity.Patient;
import com.proyecto.monitor.repository.SessionRepository;
import com.proyecto.monitor.repository.PatientRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1/sessions")
public class SessionController {

    private final SessionRepository sessionRepository;
    private final PatientRepository patientRepository;

    public SessionController(
            SessionRepository sessionRepository,
            PatientRepository patientRepository) {

        this.sessionRepository = sessionRepository;
        this.patientRepository = patientRepository;
    }

    // CREAR SESION PARA UN PACIENTE
    @PostMapping
    public ResponseEntity<?> createSession(
            @RequestBody Map<String, Long> body) {

        Long patientId = body.get("patientId");

        if (patientId == null) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "Debe indicar el ID del paciente")
            );
        }

        // Comprobar que no exista otra sesion activa
        Optional<MonitoringSession> activeSession =
                sessionRepository.findFirstByStatusOrderByStartTimeDesc(
                        "ACTIVE"
                );

        if (activeSession.isPresent()) {

            MonitoringSession current = activeSession.get();

            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                Map.of(
                    "error", "Ya existe una sesion activa",
                    "activeSessionId", current.getId(),
                    "patientName", current.getPatient().getName()
                )
            );
        }

        Optional<Patient> patientFound =
                patientRepository.findById(patientId);

        if (patientFound.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("error", "Paciente no encontrado")
            );
        }

        MonitoringSession session =
                new MonitoringSession(patientFound.get());

        MonitoringSession saved =
                sessionRepository.save(session);

        return ResponseEntity.status(HttpStatus.CREATED).body(
            Map.of(
                "status", "created",
                "id", saved.getId(),
                "patientId", saved.getPatient().getId(),
                "patientName", saved.getPatient().getName(),
                "startTime", saved.getStartTime(),
                "sessionStatus", saved.getStatus()
            )
        );
    }

    // CONSULTAR TODAS LAS SESIONES
    @GetMapping
    public List<Map<String, Object>> getSessions() {

        return sessionRepository.findAll().stream().map(session -> {

            Map<String, Object> result = new LinkedHashMap<>();

            result.put("id", session.getId());
            result.put("patientId", session.getPatient().getId());
            result.put("patientName", session.getPatient().getName());
            result.put("startTime", session.getStartTime());
            result.put("endTime", session.getEndTime());
            result.put("status", session.getStatus());

            return result;

        }).toList();
    }

    // CONSULTAR SESION ACTIVA PARA EL ESP32
    @GetMapping("/active")
    public ResponseEntity<Map<String, Object>> getActiveSession() {

        Optional<MonitoringSession> activeSession =
                sessionRepository.findFirstByStatusOrderByStartTimeDesc(
                        "ACTIVE"
                );

        if (activeSession.isEmpty()) {

            return ResponseEntity.ok(
                Map.of("active", false)
            );
        }

        MonitoringSession session = activeSession.get();

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("active", true);
        result.put("sessionId", session.getId());
        result.put("patientId", session.getPatient().getId());
        result.put("patientName", session.getPatient().getName());

        return ResponseEntity.ok(result);
    }

    // FINALIZAR SESION
    @PatchMapping("/{id}/finish")
    public ResponseEntity<?> finishSession(@PathVariable Long id) {

        Optional<MonitoringSession> sessionFound =
                sessionRepository.findById(id);

        if (sessionFound.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("error", "Sesion no encontrada")
            );
        }

        MonitoringSession session = sessionFound.get();

        if (!"ACTIVE".equalsIgnoreCase(session.getStatus())) {

            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                Map.of(
                    "error", "La sesion ya esta finalizada",
                    "id", session.getId(),
                    "sessionStatus", session.getStatus()
                )
            );
        }

        session.setEndTime(LocalDateTime.now());
        session.setStatus("FINISHED");

        MonitoringSession saved =
                sessionRepository.save(session);

        return ResponseEntity.ok(
            Map.of(
                "status", "finished",
                "id", saved.getId(),
                "sessionStatus", saved.getStatus(),
                "endTime", saved.getEndTime()
            )
        );
    }
}
