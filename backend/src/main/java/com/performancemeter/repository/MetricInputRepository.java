package com.performancemeter.repository;

import com.performancemeter.domain.MetricInput;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MetricInputRepository extends JpaRepository<MetricInput, Long> {
    List<MetricInput> findByCompanyId(Long companyId);

    Optional<MetricInput> findByCompanyIdAndPeriodAndCode(Long companyId, String period, String code);
}
