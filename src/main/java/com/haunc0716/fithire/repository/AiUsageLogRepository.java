package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.AiUsageLog;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, UUID> {
}
