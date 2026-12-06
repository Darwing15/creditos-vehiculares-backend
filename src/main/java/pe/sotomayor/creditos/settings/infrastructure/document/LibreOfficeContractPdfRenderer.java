package pe.sotomayor.creditos.settings.infrastructure.document;

import lombok.extern.slf4j.Slf4j;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import pe.sotomayor.creditos.settings.application.port.ContractTemplatePdf;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateValues;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.BusinessException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Convierte un Word validado en un PDF de muestra, con perfil temporal y tiempo limitado.
 *
 * @author DarwinG
 */
@Slf4j
@Component
public class LibreOfficeContractPdfRenderer implements ContractTemplatePdf {

    private static final int MAX_PDF_BYTES = 10 * 1024 * 1024;
    private static final int MAX_PAGES = 64;
    private static final int TIMEOUT_SECONDS = 30;
    private final Semaphore conversions = new Semaphore(1);
    private final ContractDocx docx = new ContractDocx();
    private final String executable;

    public LibreOfficeContractPdfRenderer(
            @Value("${app.contract-templates.soffice:soffice}") String executable) {
        this.executable = executable;
    }

    @Override
    public Result render(byte[] original, ContractTemplateValues values, String reference) {
        if (!conversions.tryAcquire()) {
            throw unavailable("Another contract preview is being generated", null);
        }
        Path directory = null;
        try {
            byte[] filled = docx.fill(original, values);
            directory = Files.createTempDirectory("contract-preview-");
            Path word = Files.write(directory.resolve("sample.docx"), filled).toAbsolutePath();
            convert(directory, word);
            Path pdf = directory.resolve("sample.pdf");
            if (!Files.isRegularFile(pdf)) {
                log.warn("LibreOffice terminó sin generar el PDF de muestra");
                throw unavailable("The contract sample PDF could not be generated", null);
            }
            if (Files.size(pdf) > MAX_PDF_BYTES) {
                throw unavailable("The sample PDF exceeds the supported size", null);
            }
            return addReference(Files.readAllBytes(pdf), reference);
        } catch (IOException failure) {
            log.warn("Error al preparar o leer los archivos de la muestra PDF ({})",
                    failure.getClass().getSimpleName());
            throw unavailable("The contract preview files could not be processed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw unavailable("The contract preview was interrupted", failure);
        } finally {
            removeTemporaryFiles(directory);
            conversions.release();
        }
    }

    private void convert(Path directory, Path word) throws InterruptedException {
        var builder = new ProcessBuilder(executable, "-env:UserInstallation=" + directory.resolve("profile").toUri(),
                "--headless", "--nologo", "--norestore", "--convert-to", "pdf:writer_pdf_Export",
                "--outdir", directory.toAbsolutePath().toString(), word.toString());
        builder.environment().keySet().retainAll(
                Set.of("PATH", "LANG", "LC_ALL", "LC_CTYPE", "LD_LIBRARY_PATH", "FONTCONFIG_PATH"));
        builder.environment().put("HOME", directory.toAbsolutePath().toString());
        builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        Process process;
        try {
            process = builder.start();
        } catch (IOException failure) {
            log.warn("No se pudo iniciar LibreOffice Writer con '{}': {}. Revisa APP_CONTRACT_TEMPLATES_SOFFICE.",
                    executable, failure.getMessage());
            throw unavailable("LibreOffice Writer could not be started", failure);
        }
        try {
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("LibreOffice excedió el tiempo máximo de {} segundos para la muestra PDF", TIMEOUT_SECONDS);
                throw unavailable("The contract preview conversion timed out", null);
            }
            int exitCode = process.exitValue();
            if (exitCode != 0) {
                log.warn("LibreOffice terminó con código {} al generar la muestra PDF", exitCode);
                throw unavailable("LibreOffice Writer could not convert the contract sample", null);
            }
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
    }

    private static Result addReference(byte[] pdf, String reference) throws IOException {
        try (var document = Loader.loadPDF(pdf); var output = new ByteArrayOutputStream()) {
            if (document.getNumberOfPages() == 0 || document.getNumberOfPages() > MAX_PAGES) {
                throw unavailable("The sample exceeds the supported page count", null);
            }
            var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            float textWidth = font.getStringWidth(reference) * 10 / 1000;
            for (var page : document.getPages()) {
                try (var content = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND,
                        true, true)) {
                    var box = page.getCropBox();
                    content.setNonStrokingColor(0.52f, 0.15f, 0.15f);
                    content.beginText();
                    content.setFont(font, 10);
                    content.newLineAtOffset(box.getLowerLeftX() + (box.getWidth() - textWidth) / 2,
                            box.getUpperRightY() - 20);
                    content.showText(reference);
                    content.endText();
                }
            }
            document.save(output);
            if (output.size() > MAX_PDF_BYTES) {
                throw unavailable("The sample PDF exceeds the supported size", null);
            }
            return new Result(output.toByteArray(), document.getNumberOfPages());
        }
    }

    private static void removeTemporaryFiles(Path directory) {
        if (directory == null) {
            return;
        }
        try (var files = Files.walk(directory)) {
            for (Path path : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ex) {
            /* Una falla de limpieza no invalida una conversion ya terminada. */
        }
    }

    private static BusinessException unavailable(String message, Throwable cause) {
        return new PreviewUnavailableException(message, cause);
    }

    private static final class PreviewUnavailableException extends BusinessException {
        private PreviewUnavailableException(String message, Throwable cause) {
            super(ErrorCode.CONTRACT_TEMPLATE_PREVIEW_UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE, message, cause);
        }
    }
}
