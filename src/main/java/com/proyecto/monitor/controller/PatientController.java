
package com.proyecto.monitor.controller;

import com.proyecto.monitor.entity.Patient;
import com.proyecto.monitor.repository.PatientRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/patients")
public class PatientController {

    private final PatientRepository repository;

    public PatientController(PatientRepository repository) {
        this.repository = repository;
    }

    // Consultar todos los pacientes
    @GetMapping
    public List<Patient> getAllPatients() {
        return repository.findAll();
    }

    // Consultar un paciente por su ID
    @GetMapping("/{id}")
    public ResponseEntity<Patient> getPatientById(
            @PathVariable Long id) {

        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // Registrar un nuevo paciente
    @PostMapping
    public ResponseEntity<?> createPatient(
            @RequestBody Patient data) {

        if (data.getName() == null ||
                data.getName().isBlank()) {

            return ResponseEntity.badRequest()
                    .body("El nombre del paciente es obligatorio.");
        }

        if (data.getAge() != null && data.getAge() < 0) {

            return ResponseEntity.badRequest()
                    .body("La edad no puede ser negativa.");
        }

        Patient patient = new Patient(
                data.getName(),
                data.getAge()
        );

        Patient saved = repository.save(patient);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(saved);
    }
}
