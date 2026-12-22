package com.performancemeter.api;

import com.performancemeter.api.dto.Dtos.CompanyDto;
import com.performancemeter.api.dto.Dtos.CreateCompanyRequest;
import com.performancemeter.api.dto.Dtos.KpiConfigDto;
import com.performancemeter.api.dto.Dtos.KpiConfigUpdate;
import com.performancemeter.api.dto.Dtos.TemplateDto;
import com.performancemeter.api.dto.Dtos.UpdateCompanyRequest;
import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.catalog.KpiDefinition;
import com.performancemeter.service.CompanyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Aziende e configurazione")
public class CompanyController {

    private final CompanyService service;
    private final KpiCatalog catalog;

    public CompanyController(CompanyService service, KpiCatalog catalog) {
        this.service = service;
        this.catalog = catalog;
    }

    @GetMapping("/companies")
    public List<CompanyDto> list() {
        return service.list();
    }

    @PostMapping("/companies")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un'azienda a partire da un template di settore")
    public CompanyDto create(@Valid @RequestBody CreateCompanyRequest req) {
        return service.get(service.create(req).getId());
    }

    @GetMapping("/companies/{id}")
    public CompanyDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/companies/{id}")
    public CompanyDto update(@PathVariable Long id, @Valid @RequestBody UpdateCompanyRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/companies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/templates")
    @Operation(summary = "Template di settore disponibili")
    public List<TemplateDto> templates() {
        return service.templates();
    }

    @GetMapping("/kpi-definitions")
    @Operation(summary = "Catalogo KPI con formule e riferimenti alla tesi")
    public Collection<KpiDefinition> definitions() {
        return catalog.all();
    }

    @GetMapping("/companies/{id}/kpi-config")
    public List<KpiConfigDto> kpiConfig(@PathVariable Long id) {
        return service.kpiConfig(id);
    }

    @PutMapping("/companies/{id}/kpi-config")
    @Operation(summary = "Aggiorna target, soglie semaforiche, pesi e owner dei KPI")
    public List<KpiConfigDto> updateKpiConfig(@PathVariable Long id, @Valid @RequestBody List<@Valid KpiConfigUpdate> updates) {
        return service.updateKpiConfig(id, updates);
    }
}
