package pe.sotomayor.creditos.settings.infrastructure.document;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.BusinessException;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class LibreOfficeContractPdfRendererTest {

    @TempDir
    Path directory;

    @Test
    void shouldReportConverterStartupFailureWhenExecutableIsMissing() throws IOException {
        /* Arrange */
        var type = ContractTemplateType.VEHICLE_USE_ASSIGNMENT;
        var executable = directory.resolve("missing-soffice");
        var converter = new LibreOfficeContractPdfRenderer(executable.toString());
        byte[] original = sampleWord(type);

        /* Act */
        var failure = catchThrowableOfType(BusinessException.class, () -> converter.render(original, ContractSample.forType(type), "Muestra"));

        /* Assert */
        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.CONTRACT_TEMPLATE_PREVIEW_UNAVAILABLE);
        assertThat(failure.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(failure).hasMessage("LibreOffice Writer could not be started")
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void shouldReportInvalidTemplateWhenWordCannotBeRead() {
        /* Arrange */
        var converter = new LibreOfficeContractPdfRenderer(directory.resolve("missing-soffice").toString());
        byte[] original = {1, 2, 3};

        /* Act */
        var failure = catchThrowableOfType(ValidationException.class,
                () -> converter.render(original, ContractSample.forType(ContractTemplateType.DEBT_RECOGNITION), "Muestra"));

        /* Assert */
        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.CONTRACT_TEMPLATE_INVALID);
    }

    private static byte[] sampleWord(ContractTemplateType type) throws IOException {
        try (var document = new XWPFDocument(); var output = new ByteArrayOutputStream()) {
            ContractSample.forType(type).fields().keySet().stream().sorted().forEach(field ->
                    document.createParagraph().createRun().setText("{{" + field + "}}"));
            document.write(output);
            return output.toByteArray();
        }
    }
}
