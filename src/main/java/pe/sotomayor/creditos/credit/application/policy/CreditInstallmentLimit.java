package pe.sotomayor.creditos.credit.application.policy;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;

/**
 * Limite de plazo vigente para nuevas simulaciones y solicitudes.
 *
 * @author DarwinG
 */
public interface CreditInstallmentLimit {
    /**
     * Devuelve el maximo vigente de cuotas mensuales.
     */
    int maximum();

    /**
     * Valida el plazo frente al limite operativo.
     */
    default void validate(int installmentCount) {
        if (installmentCount > maximum()) {
            throw new ValidationException(ErrorCode.CREDIT_APPLICATION_INVALID_INSTALLMENT_COUNT,
                    "Installment count exceeds the current credit policy");
        }
    }
}
