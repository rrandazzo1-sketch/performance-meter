package com.performancemeter.repository;

import com.performancemeter.domain.KpiConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface KpiConfigRepository extends JpaRepository<KpiConfig, Long> {
    List<KpiConfig> findByCompanyId(Long companyId);

    Optional<KpiConfig> findByCompanyIdAndKpiCode(Long companyId, String kpiCode);
}
