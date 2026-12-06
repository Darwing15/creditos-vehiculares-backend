package pe.sotomayor.creditos.reports.presentation.controller;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import pe.sotomayor.creditos.reports.application.dto.response.OperationalReportPage;
import pe.sotomayor.creditos.reports.application.model.OperationalReport;
import pe.sotomayor.creditos.reports.application.usecase.GetOperationalReportUseCase;
import pe.sotomayor.creditos.reports.presentation.export.OperationalReportPdfWriter;
import pe.sotomayor.creditos.reports.presentation.export.OperationalReportXlsxWriter;

import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityErrorHandler;
import pe.sotomayor.creditos.security.infrastructure.security.jwt.JwtService;
import pe.sotomayor.creditos.security.infrastructure.security.service.CustomUserDetailsService;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@WebMvcTest(OperationalReportController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class,
        OperationalReportPdfWriter.class, OperationalReportXlsxWriter.class})
class OperationalReportControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private JwtService jwt;
    @MockitoBean
    private CustomUserDetailsService users;
    @MockitoBean
    private GetOperationalReportUseCase reports;

    @Test
    @WithMockUser(authorities = "payments:read")
    void authorizesArrearsAndRejectsTheOtherReportsAndTheirExports() throws Exception {

        /* Arrange */

        var cutoff = LocalDate.of(2026, 11, 19);
        var type = OperationalReport.ARREARS;
        when(reports.page(type, null, cutoff, 0, 20))
                .thenReturn(new OperationalReportPage(type.columns(), List.of(), 0));

        /* Act */

        var arrears = mvc.perform(get("/api/reports/ARREARS")
                        .param("to", cutoff.toString())
                        .param("branchId", "999"))
                .andReturn().getResponse();
        var placements = mvc.perform(get("/api/reports/PLACEMENTS")
                        .param("to", cutoff.toString()))
                .andReturn().getResponse();
        var export = mvc.perform(get("/api/reports/ADVISORS/export")
                        .param("to", cutoff.toString())
                        .param("format", "XLSX"))
                .andReturn().getResponse();

        /* Assert */

        assertThat(arrears.getStatus()).isEqualTo(200);
        assertThat(arrears.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(arrears.getContentAsString()).contains("\"totalElements\":0");
        assertThat(placements.getStatus()).isEqualTo(403);
        assertThat(export.getStatus()).isEqualTo(403);
    }

    @Test
    void requiresAuthenticationForDownload() throws Exception {

        /* Arrange */

        var request = get("/api/reports/ARREARS/export")
                .param("to", "2026-11-19")
                .param("format", "PDF");

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(401);
        verifyNoInteractions(reports);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void returnsAnAttachmentAndRejectsInvalidPagination() throws Exception {

        /* Arrange */

        var type = OperationalReport.PLACEMENTS;
        var from = LocalDate.of(2026, 11, 1);
        var to = LocalDate.of(2026, 11, 19);
        when(reports.export(type, from, to))
                .thenReturn(new OperationalReportPage(type.columns(), List.of(), 0));

        /* Act */

        var export = mvc.perform(get("/api/reports/PLACEMENTS/export")
                        .param("from", from.toString())
                        .param("to", to.toString())
                        .param("format", "PDF"))
                .andReturn().getResponse();
        var invalidPage = mvc.perform(get("/api/reports/PLACEMENTS")
                        .param("from", from.toString())
                        .param("to", to.toString())
                        .param("size", "101"))
                .andReturn().getResponse();

        /* Assert */

        assertThat(export.getStatus()).isEqualTo(200);
        assertThat(export.getContentType()).isEqualTo("application/pdf");
        assertThat(export.getHeader("Content-Disposition"))
                .contains("attachment", "reporte-placements-2026-11-19.pdf");
        assertThat(export.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(export.getContentAsByteArray()).startsWith((byte) '%', (byte) 'P', (byte) 'D', (byte) 'F');
        assertThat(invalidPage.getStatus()).isEqualTo(400);
    }
}
