package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.AiUsageLog;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, UUID> {

    @Query("select coalesce(sum(a.totalTokens), 0) from AiUsageLog a")
    Long sumTotalTokens();

    @Query("select coalesce(sum(a.estimatedCostUsd), 0) from AiUsageLog a")
    BigDecimal sumEstimatedCostUsd();
}
