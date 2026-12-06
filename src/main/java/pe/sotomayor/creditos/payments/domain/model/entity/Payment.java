package pe.sotomayor.creditos.payments.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import pe.sotomayor.creditos.credit.domain.model.entity.Installment;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.payments.domain.model.enumeration.PaymentMethod;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.persistence.BaseEntity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Evidencia inmutable de un pago aplicado a una cuota.
 *
 * @author DarwinG
 */
@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends BaseEntity {

    @Column(
            nullable = false,
            updatable = false
    )
    private UUID code;

    @Column(
            nullable = false,
            updatable = false
    )
    private Long installmentId;

    @Column(
            nullable = false,
            updatable = false
    )
    private UUID requestId;

    @Column(
            nullable = false,
            updatable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal amount;

    @Column(
            nullable = false,
            updatable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal balanceAfter;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            updatable = false,
            length = 3
    )
    private FinancingCurrency currency;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            updatable = false,
            length = 8
    )
    private PaymentMethod method;

    @Column(
            updatable = false,
            length = 100
    )
    private String reference;

    @Column(
            nullable = false,
            updatable = false
    )
    private OffsetDateTime paidAt;

    @Column(
            nullable = false,
            updatable = false
    )
    private Long receivedBy;

    /**
     * Crea un registro de pago y reduce el saldo contractual de la cuota.
     *
     * @param installment cuota que recibe el pago
     * @param currency    moneda del credito
     * @param requestId   clave de reintento
     * @param amount      importe recibido
     * @param method      medio del pago
     * @param reference   numero de operacion depurado para transferencia o Yape, o nulo para efectivo
     * @param paidAt      instante de recepcion
     * @param receivedBy  operador autenticado
     * @return pago aplicado
     */
    public static Payment apply(
            Installment installment,
            FinancingCurrency currency,
            UUID requestId,
            BigDecimal amount,
            PaymentMethod method,
            String reference,
            OffsetDateTime paidAt,
            long receivedBy) {
        Payment payment = new Payment();
        payment.code = UUID.randomUUID();
        payment.installmentId = Objects.requireNonNull(installment.getId());
        payment.currency = Objects.requireNonNull(currency);
        payment.requestId = Objects.requireNonNull(requestId);
        payment.method = Objects.requireNonNull(method);
        payment.paidAt = Objects.requireNonNull(paidAt);
        payment.receivedBy = receivedBy;
        validateMethod(currency, method, reference);
        payment.balanceAfter = installment.applyPayment(amount);
        payment.amount = amount.setScale(2);
        payment.reference = reference;
        return payment;
    }

    private static void validateMethod(
            FinancingCurrency currency,
            PaymentMethod method,
            String reference) {
        boolean hasReference = reference != null && !reference.isBlank() && reference.length() <= 100;
        boolean valid = switch (method) {
            case CASH -> currency == FinancingCurrency.PEN && reference == null;
            case TRANSFER -> hasReference;
            case YAPE -> currency == FinancingCurrency.PEN && hasReference;
        };
        if (!valid) {
            throw new ValidationException(ErrorCode.PAYMENT_METHOD_INVALID,
                    "El efectivo y Yape se registran en soles. Yape y las transferencias requieren un número de operación.");
        }
    }

    /**
     * Comprueba que un reintento represente la misma operacion.
     *
     * @param requestedAmount    importe enviado nuevamente
     * @param requestedMethod    medio enviado nuevamente
     * @param requestedReference referencia enviada nuevamente
     */
    public void verifyReplay(
            BigDecimal requestedAmount,
            PaymentMethod requestedMethod,
            String requestedReference) {
        if (amount.compareTo(requestedAmount) != 0
                || method != requestedMethod
                || !Objects.equals(reference, requestedReference)) {
            throw new ConflictException(ErrorCode.PAYMENT_REQUEST_CONFLICT,
                    "La referencia de reintento ya corresponde a otro pago.");
        }
    }
}
