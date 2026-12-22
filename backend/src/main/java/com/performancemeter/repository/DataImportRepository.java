package com.performancemeter.repository;

import com.performancemeter.domain.DataImport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DataImportRepository extends JpaRepository<DataImport, Long> {
    List<DataImport> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
}
