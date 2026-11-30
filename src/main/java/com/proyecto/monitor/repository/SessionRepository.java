package com.proyecto.monitor.repository;

import com.proyecto.monitor.entity.MonitoringSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SessionRepository
        extends JpaRepository<MonitoringSession, Long> {

    Optional<MonitoringSession> findFirstByStatusOrderByStartTimeDesc(
            String status
    );
}