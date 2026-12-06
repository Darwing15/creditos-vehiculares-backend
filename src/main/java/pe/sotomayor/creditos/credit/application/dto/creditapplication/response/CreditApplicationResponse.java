package pe.sotomayor.creditos.credit.application.dto.creditapplication.response;

import com.fasterxml.jackson.annotation.JsonFormat;

import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditApplicationStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Representa la informacion de una solicitud de credito.
 *
 * <p>
 * Contiene la identidad publica, las condiciones financieras
 * registradas y el estado actual de la solicitud.
 * </p>
 *
 * @param applicationCode          codigo publico unico de la solicitud.
 * @param applicationNumber        numero visible de la solicitud.
 * @param customerId               identificador del cliente solicitante.
 * @param vehicleId                identificador del vehiculo asociado.
 * @param branchId                 identificador de la sucursal.
 * @param currency                 moneda de la operacion de financiamiento.
 * @param vehiclePrice             precio del vehiculo registrado.
 * @param downPayment              cuota inicial registrada.
 * @param financedAmount           monto financiado calculado.
 * @param compensatoryInterestRate tasa compensatoria mensual registrada.
 * @param installmentCount         numero de cuotas mensuales.
 * @param status                   estado actual de la solicitud.
 * @param resolvedAt               instante en que la solicitud fue resuelta.
 * @param resolvedBy               identificador del usuario que realizo la resolucion.
 * @param rejectionReason          motivo de rechazo cuando corresponda.
 * @author DarwinG
 */
public record CreditApplicationResponse(

        UUID applicationCode,

        String applicationNumber,

        Long customerId,

        Long vehicleId,

        Long branchId,

        FinancingCurrency currency,

        BigDecimal vehiclePrice,

        BigDecimal downPayment,

        BigDecimal financedAmount,

        BigDecimal compensatoryInterestRate,

        Integer installmentCount,

        CreditApplicationStatus status,

        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime resolvedAt,

        Long resolvedBy,

        String rejectionReason

) {
}
