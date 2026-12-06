package pe.sotomayor.creditos.cash.application.usecase;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Registra el ingreso de un cobro en la sesión de efectivo de la sucursal.
 *
 * @author DarwinG
 */
public interface RegisterCashCollectionUseCase {

    /**
     * Registra un ingreso de efectivo en soles.
     *
     * @param paymentCode referencia única al pago registrado
     * @param amount importe recibido en soles
     * @param description descripción del ingreso para el arqueo
     */
    void register(UUID paymentCode, BigDecimal amount, String description);
}
