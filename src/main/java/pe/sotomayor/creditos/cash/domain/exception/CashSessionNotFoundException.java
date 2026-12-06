package pe.sotomayor.creditos.cash.domain.exception;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;

/**
 * La sesion solicitada no esta disponible en la sucursal del actor.
 *
 * @author DarwinG
 */
public class CashSessionNotFoundException extends ResourceNotFoundException {

    public CashSessionNotFoundException() {
        super(ErrorCode.CASH_SESSION_NOT_FOUND, "No se encontró la sesión de caja.");
    }
}
