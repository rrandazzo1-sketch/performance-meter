package com.performancemeter.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThan;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Flusso reale end-to-end con DB in memoria, modelli ONNX reali e tenant demo:
 * creazione azienda → import CSV → scorecard → previsione → What-If → raccomandazioni.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:itest;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "pm.demo.seed=true"})
@AutoConfigureMockMvc
class ApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    private static final String ADMIN = "admin";
    private static final String ADMIN_PWD = "admin-dev";

    @Test
    void securityRequiresAuthenticationAndRoles() throws Exception {
        mvc.perform(get("/api/v1/companies")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/companies").with(httpBasic("viewer", "viewer-dev"))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/companies").with(httpBasic("viewer", "viewer-dev"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\",\"templateCode\":\"generic-manufacturing\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void demoScorecardReflectsThesisValues() throws Exception {
        mvc.perform(get("/api/v1/companies/1/scorecard").param("asOf", "2025").with(httpBasic("viewer", "viewer-dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perspectives", hasSize(4)))
                .andExpect(jsonPath("$.perspectives[3].kpis[?(@.code=='CRM_ADOPT')].value").value(50.0))
                .andExpect(jsonPath("$.perspectives[3].kpis[?(@.code=='BI_ADOPT')].value").value(32.5))
                .andExpect(jsonPath("$.perspectives[0].kpis[?(@.code=='CCC')].value").value(hasItem(closeTo(-40.3, 0.5))));
        mvc.perform(get("/api/v1/companies/1/kpis/EBITDA_M/history").with(httpBasic("viewer", "viewer-dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points[?(@.period=='2024')].value").value(hasItem(closeTo(16.89, 0.01))));
    }

    @Test
    void endToEndNewCompanyImportScoreForecastWhatIfRecommend() throws Exception {
        String created = mvc.perform(post("/api/v1/companies").with(httpBasic(ADMIN, ADMIN_PWD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Metalmeccanica Rossi\",\"templateCode\":\"generic-manufacturing\",\"marketGrowth\":0.02}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = created.replaceAll(".*\"id\":(\\d+).*", "$1");

        String csv = """
                period,code,value,quality
                2023,fin.revenue,10000000,
                2023,fin.ebit,700000,
                2023,fin.depreciation,300000,
                2024,fin.revenue,10800000,
                2024,fin.ebit,860000,
                2024,fin.depreciation,320000,
                2024,fin.digital_investment,150000,
                2024,fin.trade_receivables,2500000,
                2024,SCRAP,6,MEASURED
                2024,OEE,68,MEASURED
                2024,CRM_ADOPT,40,MEASURED
                2024,DATA_Q,72,ESTIMATED
                2024,NON_ESISTE,1,
                """;
        mvc.perform(multipart("/api/v1/companies/" + id + "/imports")
                        .file(new MockMultipartFile("file", "dati.csv", "text/csv", csv.getBytes()))
                        .with(httpBasic(ADMIN, ADMIN_PWD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rowsOk").value(12))
                .andExpect(jsonPath("$.rowsError").value(1))
                .andExpect(jsonPath("$.errors[0].row").value(14));

        mvc.perform(get("/api/v1/companies/" + id + "/scorecard").with(httpBasic("viewer", "viewer-dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.asOf").value("2024"))
                .andExpect(jsonPath("$.perspectives[0].kpis[?(@.code=='EBITDA_M')].value").value(hasItem(closeTo(10.93, 0.01))))
                .andExpect(jsonPath("$.perspectives[0].kpis[?(@.code=='REV_G')].value").value(hasItem(closeTo(8.0, 0.01))));

        mvc.perform(get("/api/v1/companies/" + id + "/forecast").with(httpBasic("viewer", "viewer-dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targets", hasSize(3)))
                .andExpect(jsonPath("$.targets[0].predictedPct").value(greaterThan(0.0)))
                .andExpect(jsonPath("$.targets[0].drivers").isNotEmpty());

        mvc.perform(post("/api/v1/companies/" + id + "/what-if").with(httpBasic("viewer", "viewer-dev"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changes\":{\"SCRAP\":3,\"OEE\":80}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targets[0].deltaPp").value(greaterThan(0.0)))
                .andExpect(jsonPath("$.computeMicros").value(lessThan(2_000_000)));

        mvc.perform(post("/api/v1/companies/" + id + "/what-if").with(httpBasic("viewer", "viewer-dev"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"changes\":{\"PIPPO\":3}}"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/companies/" + id + "/recommendations").with(httpBasic("viewer", "viewer-dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isNotEmpty());
    }

    @Test
    void validationErrorsAreProblemDetails() throws Exception {
        mvc.perform(post("/api/v1/companies").with(httpBasic(ADMIN, ADMIN_PWD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\",\"templateCode\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
        mvc.perform(get("/api/v1/companies/999/scorecard").with(httpBasic(ADMIN, ADMIN_PWD)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/companies/1/scorecard").param("asOf", "2025-H9").with(httpBasic(ADMIN, ADMIN_PWD)))
                .andExpect(status().isBadRequest());
    }
}
