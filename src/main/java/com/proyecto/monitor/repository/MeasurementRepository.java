package com.proyecto.monitor.repository;

import com.proyecto.monitor.entity.Measurement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MeasurementRepository
        extends JpaRepository<Measurement, Long> {

    List<Measurement> findTop500BySession_IdOrderByReceivedAtDesc(
            Long sessionId
    );
}