package com.performancemeter.service;

import com.performancemeter.api.dto.Dtos.CompanyDto;
import com.performancemeter.api.dto.Dtos.CreateCompanyRequest;
import com.performancemeter.api.dto.Dtos.KpiConfigDto;
import com.performancemeter.api.dto.Dtos.KpiConfigUpdate;
import com.performancemeter.api.dto.Dtos.TemplateDto;
import com.performancemeter.api.dto.Dtos.UpdateCompanyRequest;
import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.catalog.KpiDefinition;
import com.performancemeter.catalog.TemplateRegistry;
import com.performancemeter.catalog.TemplateRegistry.Template;
import com.performancemeter.catalog.TemplateRegistry.TemplateKpi;
import com.performancemeter.domain.Company;
import com.performancemeter.domain.KpiConfig;
import com.performancemeter.repository.CompanyRepository;
import com.performancemeter.repository.KpiConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CompanyService {

    private final CompanyRepository companies;
    private final KpiConfigRepository configs;
    private final TemplateRegistry templates;
    private final KpiCatalog catalog;

    public CompanyService(CompanyRepository companies, KpiConfigRepository configs, TemplateRegistry templates,
                          KpiCatalog catalog) {
        this.companies = companies;
        this.configs = configs;
        this.templates = templates;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<CompanyDto> list() {
        return companies.findAll().stream().sorted(Comparator.comparing(Company::getId)).map(CompanyService::toDto).toList();
    }

    @Transactional(readOnly = true)
    public CompanyDto get(Long id) {
        return toDto(entity(id));
    }

    public Company entity(Long id) {
        return companies.findById(id).orElseThrow(() -> new NotFoundException("Azienda " + id + " non trovata"));
    }

    @Transactional
    public Company create(CreateCompanyRequest req) {
        Template t = templates.find(req.templateCode())
                .orElseThrow(() -> new IllegalArgumentException("Template sconosciuto: " + req.templateCode()));
        Company c = new Company(req.name().trim(), req.sector() != null ? req.sector() : t.sector(), t.code());
        if (req.marketGrowth() != null) {
            c.setMarketGrowth(req.marketGrowth());
        }
        c.setPerspectiveWeights(t.perspectiveWeights());
        companies.save(c);
        Map<String, TemplateKpi> tk = t.kpis().stream().collect(Collectors.toMap(TemplateKpi::code, Function.identity()));
        for (KpiDefinition d : catalog.all()) {
            KpiConfig kc = new KpiConfig(c, d.code());
            TemplateKpi k = tk.get(d.code());
            kc.setActive(k != null);
            if (k != null) {
                kc.setTarget(k.target());
                kc.setTargetMax(k.targetMax());
                if (k.greenFrom() != null) kc.setGreenFrom(k.greenFrom());
                if (k.yellowFrom() != null) kc.setYellowFrom(k.yellowFrom());
                kc.setOwner(k.owner());
                kc.setNote(k.note());
            }
            configs.save(kc);
        }
        return c;
    }

    @Transactional
    public CompanyDto update(Long id, UpdateCompanyRequest req) {
        Company c = entity(id);
        if (req.name() != null && !req.name().isBlank()) c.setName(req.name().trim());
        if (req.sector() != null) c.setSector(req.sector());
        if (req.marketGrowth() != null) c.setMarketGrowth(req.marketGrowth());
        if (req.perspectiveWeights() != null && !req.perspectiveWeights().isEmpty()) {
            c.setPerspectiveWeights(req.perspectiveWeights());
        }
        return toDto(c);
    }

    @Transactional
    public void delete(Long id) {
        companies.delete(entity(id));
    }

    public List<TemplateDto> templates() {
        return templates.all().stream()
                .map(t -> new TemplateDto(t.code(), t.name(), t.sector(), t.description(), t.source(),
                        t.perspectiveWeights(), t.kpis().size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<KpiConfigDto> kpiConfig(Long companyId) {
        entity(companyId);
        return configs.findByCompanyId(companyId).stream()
                .filter(k -> catalog.find(k.getKpiCode()).isPresent())
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public List<KpiConfigDto> updateKpiConfig(Long companyId, List<KpiConfigUpdate> updates) {
        Company c = entity(companyId);
        for (KpiConfigUpdate u : updates) {
            catalog.get(u.kpiCode());
            KpiConfig k = configs.findByCompanyIdAndKpiCode(companyId, u.kpiCode())
                    .orElseGet(() -> configs.save(new KpiConfig(c, u.kpiCode())));
            if (u.active() != null) k.setActive(u.active());
            if (u.target() != null) k.setTarget(u.target());
            if (u.targetMax() != null) k.setTargetMax(u.targetMax());
            if (u.greenFrom() != null) k.setGreenFrom(u.greenFrom());
            if (u.yellowFrom() != null) k.setYellowFrom(u.yellowFrom());
            if (k.getYellowFrom() > k.getGreenFrom()) {
                throw new IllegalArgumentException("Soglia gialla > soglia verde per " + u.kpiCode());
            }
            if (u.weight() != null) k.setWeight(u.weight());
            if (u.owner() != null) k.setOwner(u.owner());
        }
        return kpiConfig(companyId);
    }

    private KpiConfigDto toDto(KpiConfig k) {
        KpiDefinition d = catalog.get(k.getKpiCode());
        return new KpiConfigDto(k.getKpiCode(), d.name(), d.perspective(), d.unit(), d.direction(), k.isActive(),
                k.getTarget(), k.getTargetMax(), k.getGreenFrom(), k.getYellowFrom(), k.getWeight(), k.getOwner(),
                k.getNote());
    }

    static CompanyDto toDto(Company c) {
        return new CompanyDto(c.getId(), c.getName(), c.getSector(), c.getTemplateCode(), c.getMarketGrowth(),
                c.perspectiveWeights(), c.isDemo(), c.getCreatedAt());
    }
}
