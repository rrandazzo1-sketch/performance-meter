package com.performancemeter.service;

import com.performancemeter.api.dto.Dtos.ImportReportDto;
import com.performancemeter.api.dto.Dtos.ImportRowDto;
import com.performancemeter.api.dto.Dtos.ImportSummaryDto;
import com.performancemeter.api.dto.Dtos.RowError;
import com.performancemeter.api.dto.Dtos.SurveyRequest;
import com.performancemeter.api.dto.Dtos.SurveyResultDto;
import com.performancemeter.api.dto.Dtos.SurveyType;
import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.domain.Company;
import com.performancemeter.domain.DataImport;
import com.performancemeter.domain.Enums.DataQuality;
import com.performancemeter.domain.FinancialStatement;
import com.performancemeter.domain.MetricInput;
import com.performancemeter.engine.Period;
import com.performancemeter.engine.SurveyCalculator;
import com.performancemeter.engine.SurveyCalculator.SurveyResult;
import com.performancemeter.repository.DataImportRepository;
import com.performancemeter.repository.FinancialStatementRepository;
import com.performancemeter.repository.MetricInputRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Import dati in formato "lungo" (una riga per valore): period, code, value[, quality, source, note].
 * - code = codice KPI (valore diretto), componente grezzo (es. crm_active_users) o campo di bilancio "fin.&lt;campo&gt;";
 * - CSV con separatore ',' o ';' (rilevato dall'intestazione; con ';' si accetta la virgola decimale).
 * Le righe valide vengono salvate (upsert), quelle non valide restituite con il numero di riga e il motivo.
 */
@Service
public class ImportService {

    public static final int MAX_ROWS = 50_000;

    private final CompanyService companies;
    private final FinancialStatementRepository fins;
    private final MetricInputRepository metrics;
    private final DataImportRepository imports;
    private final KpiCatalog catalog;

    public ImportService(CompanyService companies, FinancialStatementRepository fins, MetricInputRepository metrics,
                         DataImportRepository imports, KpiCatalog catalog) {
        this.companies = companies;
        this.fins = fins;
        this.metrics = metrics;
        this.imports = imports;
        this.catalog = catalog;
    }

    public record ParsedRow(int row, ImportRowDto data, String error) {
    }

    // ---------------------------------------------------------------- parsing

    public List<ParsedRow> parseCsv(InputStream in) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        reader.mark(8192);
        String header = reader.readLine();
        if (header == null) {
            throw new IllegalArgumentException("File CSV vuoto");
        }
        if (header.startsWith("\uFEFF")) header = header.substring(1);
        char delim = header.chars().filter(c -> c == ';').count() > header.chars().filter(c -> c == ',').count() ? ';' : ',';
        reader.reset();
        CSVFormat fmt = CSVFormat.DEFAULT.builder().setDelimiter(delim).setHeader().setSkipHeaderRecord(true)
                .setTrim(true).setIgnoreEmptyLines(true).setIgnoreHeaderCase(true).get();
        List<ParsedRow> rows = new ArrayList<>();
        try (CSVParser p = CSVParser.parse(new SkipBom(reader), fmt)) {
            Set<String> headers = p.getHeaderMap().keySet().stream().map(h -> h.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
            for (String req : List.of("period", "code", "value")) {
                if (!headers.contains(req)) {
                    throw new IllegalArgumentException("Colonna obbligatoria mancante: '" + req + "' (intestazione attesa: period,code,value[,quality,source,note])");
                }
            }
            for (CSVRecord r : p) {
                int line = (int) r.getRecordNumber() + 1;
                if (rows.size() >= MAX_ROWS) {
                    throw new IllegalArgumentException("Troppe righe (max " + MAX_ROWS + ")");
                }
                try {
                    String raw = get(r, "value");
                    if (raw == null || raw.isBlank()) throw new IllegalArgumentException("valore mancante");
                    double value = delim == ';' ? parseItalian(raw) : Double.parseDouble(raw.trim());
                    String q = get(r, "quality");
                    rows.add(new ParsedRow(line, new ImportRowDto(get(r, "period"), get(r, "code"), value,
                            q == null || q.isBlank() ? null : DataQuality.valueOf(q.trim().toUpperCase(Locale.ROOT)),
                            get(r, "source"), get(r, "note")), null));
                } catch (NumberFormatException e) {
                    rows.add(new ParsedRow(line, null, "valore non numerico: '" + get(r, "value") + "'"));
                } catch (IllegalArgumentException e) {
                    rows.add(new ParsedRow(line, null, e.getMessage().startsWith("No enum")
                            ? "qualità non valida (ammessi: MEASURED, REPORTED, ESTIMATED, PROSPECTIVE)" : e.getMessage()));
                }
            }
        }
        return rows;
    }

    private static final java.util.regex.Pattern IT_THOUSANDS = java.util.regex.Pattern.compile("^[+-]?\\d{1,3}(\\.\\d{3})+$");

    /**
     * Numeri in formato italiano (CSV con ';', es. export di Excel): virgola decimale, punto per le migliaia.
     * "1.234,56" → 1234.56 · "700.000" → 700000 · "6,5" → 6.5 · "6.5" → 6.5 (punto non seguito da gruppi di 3 cifre).
     */
    static double parseItalian(String raw) {
        String t = raw.trim().replace(" ", "").replace("\u00A0", "");
        if (t.contains(",")) {
            return Double.parseDouble(t.replace(".", "").replace(',', '.'));
        }
        if (IT_THOUSANDS.matcher(t).matches()) {
            return Double.parseDouble(t.replace(".", ""));
        }
        return Double.parseDouble(t);
    }

    private static String get(CSVRecord r, String col) {
        for (String h : r.getParser().getHeaderNames()) {
            if (h.equalsIgnoreCase(col)) {
                return r.isSet(h) ? r.get(h) : null;
            }
        }
        return null;
    }

    /** Rimuove un eventuale BOM UTF-8 iniziale (file salvati da Excel). */
    private static final class SkipBom extends java.io.FilterReader {
        private boolean first = true;

        SkipBom(java.io.Reader in) {
            super(in);
        }

        @Override
        public int read(char[] cbuf, int off, int len) throws IOException {
            int n = super.read(cbuf, off, len);
            if (first && n > 0) {
                first = false;
                if (cbuf[off] == '\uFEFF') {
                    System.arraycopy(cbuf, off + 1, cbuf, off, n - 1);
                    return n - 1;
                }
            }
            return n;
        }
    }

    // ---------------------------------------------------------------- persistenza

    @Transactional
    public ImportReportDto importRows(Long companyId, List<ParsedRow> rows, String filename, String format, boolean dryRun) {
        Company c = companies.entity(companyId);
        Set<String> metricCodes = catalog.importableMetricCodes();
        List<RowError> errors = new ArrayList<>();
        int ok = 0;
        for (ParsedRow pr : rows) {
            if (pr.error() != null) {
                errors.add(new RowError(pr.row(), pr.error()));
                continue;
            }
            String err = validate(pr.data(), metricCodes);
            if (err != null) {
                errors.add(new RowError(pr.row(), err));
                continue;
            }
            if (!dryRun) apply(c, pr.data());
            ok++;
        }
        String status = errors.isEmpty() ? "COMPLETED" : ok > 0 ? "PARTIAL" : "FAILED";
        Long id = null;
        if (!dryRun) {
            String errText = errors.stream().limit(200).map(e -> "riga " + e.row() + ": " + e.message())
                    .collect(Collectors.joining("\n"));
            id = imports.save(new DataImport(c, filename, format, rows.size(), ok, errors.size(), status,
                    errText.length() > 19000 ? errText.substring(0, 19000) : errText)).getId();
        }
        return new ImportReportDto(id, status, rows.size(), ok, errors.size(), errors, dryRun);
    }

    String validate(ImportRowDto r, Set<String> metricCodes) {
        if (r.period() == null || !Period.isValid(r.period())) {
            return "periodo non valido: '" + r.period() + "' (es. 2024, 2025-H1, 2025-Q3, 2025-07)";
        }
        if (r.code() == null || r.code().isBlank()) return "codice mancante";
        if (r.value() == null || r.value().isNaN() || r.value().isInfinite()) return "valore mancante o non finito";
        String code = r.code().trim();
        if (code.startsWith("fin.")) {
            if (!FinancialStatement.SETTERS.containsKey(code.substring(4))) {
                return "campo di bilancio sconosciuto: " + code + " (ammessi: fin." + String.join(", fin.", FinancialStatement.SETTERS.keySet()) + ")";
            }
            return null;
        }
        if (!metricCodes.contains(code) && !"DIG_BENEFIT".equals(code)) {
            return "codice sconosciuto: " + code;
        }
        return null;
    }

    private void apply(Company c, ImportRowDto r) {
        String period = Period.parse(r.period()).key();
        String code = r.code().trim();
        if (code.startsWith("fin.")) {
            FinancialStatement f = fins.findByCompanyIdAndPeriod(c.getId(), period)
                    .orElseGet(() -> fins.save(new FinancialStatement(c, period)));
            FinancialStatement.SETTERS.get(code.substring(4)).accept(f, r.value());
            if (r.source() != null) f.setSource(r.source());
            return;
        }
        upsertMetric(c, period, code, r.value(), r.quality() == null ? DataQuality.MEASURED : r.quality(), r.source(), r.note());
    }

    public void upsertMetric(Company c, String period, String code, double value, DataQuality q, String source, String note) {
        MetricInput m = metrics.findByCompanyIdAndPeriodAndCode(c.getId(), period, code)
                .orElseGet(() -> new MetricInput(c, period, code, value, q));
        m.setValue(value);
        m.setQuality(q);
        if (source != null) m.setSource(source);
        if (note != null) m.setNote(note);
        metrics.save(m);
    }

    @Transactional(readOnly = true)
    public List<ImportSummaryDto> history(Long companyId) {
        companies.entity(companyId);
        return imports.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(i -> new ImportSummaryDto(i.getId(), i.getFilename(), i.getFormat(), i.getRowsTotal(), i.getRowsOk(),
                        i.getRowsError(), i.getStatus(), i.getCreatedAt()))
                .toList();
    }

    // ---------------------------------------------------------------- survey

    @Transactional
    public SurveyResultDto survey(Long companyId, SurveyRequest req) {
        Company c = companies.entity(companyId);
        String period = Period.parse(req.period()).key();
        SurveyResult r = req.type() == SurveyType.NPS_0_10
                ? SurveyCalculator.nps0to10(req.responses())
                : SurveyCalculator.likert1to5(req.responses());
        String src = "survey (" + r.responses() + " risposte)";
        if (r.nps() != null) {
            upsertMetric(c, period, "NPS", r.nps(), r.npsIsProxy() ? DataQuality.ESTIMATED : DataQuality.MEASURED, src,
                    r.npsIsProxy() ? "proxy NPS = media Likert × 20 (metodo della tesi §3.3.3)" : null);
        }
        if (r.csat() != null) {
            upsertMetric(c, period, "CSAT", r.csat(), DataQuality.MEASURED, src, null);
        }
        return new SurveyResultDto(period, req.type(), r.responses(), r.nps(), r.npsIsProxy(), r.csat(),
                r.promotersPct(), r.detractorsPct());
    }
}
