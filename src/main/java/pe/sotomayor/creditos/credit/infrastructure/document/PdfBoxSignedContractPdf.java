package pe.sotomayor.creditos.credit.infrastructure.document;

import org.apache.pdfbox.Loader;

import org.springframework.stereotype.Component;

import pe.sotomayor.creditos.credit.application.port.contract.SignedContractPdf;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import java.io.IOException;

/**
 * Valida un PDF firmado estructuralmente. Las firmas y el contenido se revisan en la operacion.
 *
 * @author DarwinG
 */
@Component
public class PdfBoxSignedContractPdf implements SignedContractPdf {

    @Override
    public int inspect(byte[] pdf) {
        if (pdf.length < 5 || pdf[0] != '%' || pdf[1] != 'P' || pdf[2] != 'D'
                || pdf[3] != 'F' || pdf[4] != '-') {
            throw invalid();
        }
        try (var document = Loader.loadPDF(pdf)) {
            int pages = document.getNumberOfPages();
            if (document.isEncrypted() || pages < 1 || pages > 100) {
                throw invalid();
            }
            return pages;
        } catch (IOException failure) {
            throw invalid();
        }
    }

    private static ValidationException invalid() {
        return new ValidationException(ErrorCode.CREDIT_CONTRACT_PDF_INVALID,
                "The signed document must be a readable PDF with no encryption");
    }
}
