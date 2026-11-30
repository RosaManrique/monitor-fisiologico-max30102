package com.proyecto.monitor.repository;

import com.proyecto.monitor.entity.Patient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepository extends JpaRepository<Patient, Long> {
}