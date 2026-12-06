package pe.sotomayor.creditos.credit.application.usecase.creditapplication;

import pe.sotomayor.creditos.credit.application.dto.contract.ContractPreparationResponse;
import pe.sotomayor.creditos.credit.application.dto.contract.PrepareContractsRequest;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Prepara y archiva ambos contratos dentro del expediente de la solicitud.
 *
 * @author DarwinG
 */
public interface CreditContractUseCase {
    int MAX_PDF_BYTES = 10 * 1024 * 1024;

    ContractPreparationResponse get(UUID applicationCode);

    ContractPreparationResponse.Issue issue(UUID applicationCode, PrepareContractsRequest request);

    ContractPreparationResponse.Issue archive(UUID applicationCode, UUID issueCode, ContractTemplateType type,
                                              LocalDate signedOn, boolean confirmed, byte[] pdf);

    byte[] download(UUID applicationCode, UUID issueCode, ContractTemplateType type, boolean signed);
}
