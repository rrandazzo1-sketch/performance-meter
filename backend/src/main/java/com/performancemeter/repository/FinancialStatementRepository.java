package com.performancemeter.repository;

import com.performancemeter.domain.FinancialStatement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FinancialStatementRepository extends JpaRepository<FinancialStatement, Long> {
    List<FinancialStatement> findByCompanyId(Long companyId);

    Optional<FinancialStatement> findByCompanyIdAndPeriod(Long companyId, String period);
}
