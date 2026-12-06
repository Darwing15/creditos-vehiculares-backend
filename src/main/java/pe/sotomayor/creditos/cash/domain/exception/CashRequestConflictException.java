package pe.sotomayor.creditos.cash.domain.exception;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;

/**
 * Una clave de reintento ya identifica una operacion con otros datos.
 *
 * @author DarwinG
 */
public class CashRequestConflictException extends ConflictException {

    public CashRequestConflictException() {
        super(ErrorCode.CASH_REQUEST_CONFLICT, "La solicitud ya se usó con otros datos.");
    }
}
