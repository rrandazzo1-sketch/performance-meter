package com.performancemeter.service;

import com.performancemeter.api.dto.Dtos.ImportReportDto;
import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.domain.Company;
import com.performancemeter.domain.DataImport;
import com.performancemeter.domain.Enums.DataQuality;
import com.performancemeter.domain.FinancialStatement;
import com.performancemeter.domain.MetricInput;
import com.performancemeter.repository.DataImportRepository;
import com.performancemeter.repository.FinancialStatementRepository;
import com.performancemeter.repository.MetricInputRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportServiceTest {

    @Mock CompanyService companies;
    @Mock FinancialStatementRepository fins;
    @Mock MetricInputRepository metrics;
    @Mock DataImportRepository imports;

    private ImportService service;
    private final Company company = new Company("ACME", "test", "generic-manufacturing");

    @BeforeEach
    void setUp() {
        service = new ImportService(companies, fins, metrics, imports, new KpiCatalog());
        lenient().when(companies.entity(anyLong())).thenReturn(company);
        lenient().when(imports.save(any(DataImport.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(metrics.findByCompanyIdAndPeriodAndCode(any(), anyString(), anyString())).thenReturn(Optional.empty());
        lenient().when(fins.findByCompanyIdAndPeriod(any(), anyString())).thenReturn(Optional.empty());
        lenient().when(fins.save(any(FinancialStatement.class))).thenAnswer(i -> i.getArgument(0));
    }

    private List<ImportService.ParsedRow> csv(String s) throws Exception {
        return service.parseCsv(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void validRowsAreSavedAndInvalidRowsReportedWithLineNumbers() throws Exception {
        String file = """
                period,code,value,quality
                2024,fin.revenue,5539000,
                2024,SCRAP,15,ESTIMATED
                2024,UNKNOWN_KPI,3,
                2024-H3,CSAT,4.5,
                2025,CRM_ADOPT,abc,
                2025,crm_active_users,15,MEASURED
                """;
        ImportReportDto r = service.importRows(1L, csv(file), "dati.csv", "CSV", false);
        assertThat(r.rowsTotal()).isEqualTo(6);
        assertThat(r.rowsOk()).isEqualTo(3);
        assertThat(r.status()).isEqualTo("PARTIAL");
        assertThat(r.errors()).extracting(e -> e.row()).containsExactly(4, 5, 6);
        assertThat(r.errors().get(0).message()).contains("codice sconosciuto");
        assertThat(r.errors().get(1).message()).contains("periodo non valido");
        assertThat(r.errors().get(2).message()).contains("non numerico");

        ArgumentCaptor<MetricInput> saved = ArgumentCaptor.forClass(MetricInput.class);
        verify(metrics, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(MetricInput::getCode).containsExactly("SCRAP", "crm_active_users");
        assertThat(saved.getAllValues().get(0).getQuality()).isEqualTo(DataQuality.ESTIMATED);
        verify(fins).save(any(FinancialStatement.class));
    }

    @Test
    void semicolonCsvWithItalianDecimalsAndBom() throws Exception {
        String file = "\uFEFFperiod;code;value\n2024;fin.revenue;5.539.000,50\n2024;CSAT;4,66\n";
        var rows = csv(file);
        assertThat(rows).allMatch(r -> r.error() == null);
        assertThat(rows.get(0).data().value()).isEqualTo(5_539_000.50);
        assertThat(rows.get(1).data().value()).isEqualTo(4.66);
    }

    @Test
    void italianNumberFormats() {
        assertThat(ImportService.parseItalian("1.234,56")).isEqualTo(1234.56);
        assertThat(ImportService.parseItalian("700.000")).isEqualTo(700_000.0);
        assertThat(ImportService.parseItalian("10.000.000")).isEqualTo(10_000_000.0);
        assertThat(ImportService.parseItalian("-2.500.000")).isEqualTo(-2_500_000.0);
        assertThat(ImportService.parseItalian("6,5")).isEqualTo(6.5);
        assertThat(ImportService.parseItalian("6.5")).isEqualTo(6.5);
        assertThat(ImportService.parseItalian("4,66")).isEqualTo(4.66);
        assertThat(ImportService.parseItalian("12")).isEqualTo(12.0);
    }

    @Test
    void dryRunValidatesWithoutPersisting() throws Exception {
        ImportReportDto r = service.importRows(1L, csv("period,code,value\n2024,SCRAP,12\n"), "x.csv", "CSV", true);
        assertThat(r.rowsOk()).isEqualTo(1);
        assertThat(r.importId()).isNull();
        verify(metrics, never()).save(any());
        verify(imports, never()).save(any());
    }

    @Test
    void missingRequiredColumnIsRejected() {
        assertThatThrownBy(() -> csv("periodo,codice,valore\n2024,SCRAP,1\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("period");
    }

    @Test
    void unknownFinancialFieldIsRejected() throws Exception {
        when(companies.entity(1L)).thenReturn(company);
        ImportReportDto r = service.importRows(1L, csv("period,code,value\n2024,fin.ricavi,10\n"), "x.csv", "CSV", false);
        assertThat(r.status()).isEqualTo("FAILED");
        assertThat(r.errors().get(0).message()).contains("campo di bilancio sconosciuto");
    }
}
