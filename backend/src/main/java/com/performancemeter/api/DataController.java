package com.performancemeter.api;

import com.performancemeter.api.dto.Dtos.ImportJsonRequest;
import com.performancemeter.api.dto.Dtos.ImportReportDto;
import com.performancemeter.api.dto.Dtos.ImportSummaryDto;
import com.performancemeter.api.dto.Dtos.SurveyRequest;
import com.performancemeter.api.dto.Dtos.SurveyResultDto;
import com.performancemeter.service.ImportService;
import com.performancemeter.service.ImportService.ParsedRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.IntStream;

@RestController
@RequestMapping("/api/v1/companies/{id}")
@Tag(name = "Dati aziendali")
public class DataController {

    private final ImportService service;

    public DataController(ImportService service) {
        this.service = service;
    }

    @PostMapping(value = "/imports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Importa un file CSV (period,code,value[,quality,source,note]) o JSON ({rows:[...]})",
            description = "code: codice KPI, componente grezzo (es. crm_active_users) o campo di bilancio fin.<campo> "
                    + "(es. fin.revenue). Con dryRun=true valida senza salvare.")
    public ImportReportDto importFile(@PathVariable Long id, @RequestPart("file") MultipartFile file,
                                      @RequestParam(defaultValue = "false") boolean dryRun) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File vuoto");
        }
        String name = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();
        boolean json = name.toLowerCase().endsWith(".json") || MediaType.APPLICATION_JSON_VALUE.equals(file.getContentType());
        try (InputStream in = file.getInputStream()) {
            if (json) {
                ImportJsonRequest req = com.performancemeter.catalog.Json.MAPPER.readValue(in, ImportJsonRequest.class);
                return service.importRows(id, toParsed(req), name, "JSON", dryRun);
            }
            return service.importRows(id, service.parseCsv(in), name, "CSV", dryRun);
        }
    }

    @PostMapping(value = "/imports/json", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Importa righe in formato JSON")
    public ImportReportDto importJson(@PathVariable Long id, @Valid @RequestBody ImportJsonRequest req,
                                      @RequestParam(defaultValue = "false") boolean dryRun) {
        return service.importRows(id, toParsed(req), "api", "JSON", dryRun);
    }

    @GetMapping("/imports")
    public List<ImportSummaryDto> imports(@PathVariable Long id) {
        return service.history(id);
    }

    @PostMapping("/surveys")
    @Operation(summary = "Calcola NPS/CSAT dalle risposte di una survey clienti e li registra come metriche",
            description = "NPS_0_10: NPS standard (promotori − detrattori). LIKERT_1_5: CSAT = media, NPS proxy = media × 20 (metodo della tesi).")
    public SurveyResultDto survey(@PathVariable Long id, @Valid @RequestBody SurveyRequest req) {
        return service.survey(id, req);
    }

    private static List<ParsedRow> toParsed(ImportJsonRequest req) {
        if (req.rows() == null) {
            throw new IllegalArgumentException("Campo 'rows' mancante");
        }
        return IntStream.range(0, req.rows().size())
                .mapToObj(i -> new ParsedRow(i + 1, req.rows().get(i), null))
                .toList();
    }
}
