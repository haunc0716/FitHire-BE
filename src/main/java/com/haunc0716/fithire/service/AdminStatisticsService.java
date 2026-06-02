package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.admin.response.DashboardStatsResponse;
import java.time.LocalDate;

public interface AdminStatisticsService {
    DashboardStatsResponse getDashboardStats(LocalDate fromDate, LocalDate toDate);
}