package pe.sotomayor.creditos.credit.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditApplicationStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.credit.domain.model.enumeration.InstallmentPaymentStatus;
import pe.sotomayor.creditos.shared.persistence.SoftDeleteEntity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Representa una obligacion financiera formalmente otorgada
 * a un cliente para el financiamiento de un vehiculo.
 *
 * <p>
 * Un credito unicamente puede existir como consecuencia de una
 * solicitud de credito previamente aprobada y despues de haberse
 * formalizado contractualmente la operacion.
 * </p>
 *
 * <p>
 * La entidad conserva las condiciones financieras formalizadas
 * para la operacion y representa la evolucion financiera de la
 * obligacion durante su ciclo de vida.
 * </p>
 *
 * @author DarwinG
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "credits")
@SQLRestriction("is_deleted = false")
public class Credit extends SoftDeleteEntity {

    /**
     * Codigo publico unico del credito.
     */
    @Column(
            name = "credit_code",
            nullable = false,
            unique = true
    )
    private UUID creditCode;

    /**
     * Numero visible utilizado para identificar comercialmente el credito.
     */
    @Column(
            name = "credit_number",
            nullable = false,
            unique = true,
            length = 20
    )
    private String creditNumber;

    /**
     * Identificador de la solicitud de credito que origino
     * la obligacion financiera.
     *
     * <p>
     * Cada credito pertenece exactamente a una solicitud aprobada
     * y una solicitud puede originar como maximo un credito.
     * </p>
     */
    @Column(
            name = "credit_application_id",
            nullable = false,
            unique = true
    )
    private Long creditApplicationId;

    /**
     * Moneda contractual de la operacion financiera.
     */
    @Enumerated(EnumType.STRING)
    @Column(
            name = "currency",
            nullable = false,
            length = 3
    )
    private FinancingCurrency currency;

    /**
     * Precio de venta del vehiculo conservado como condicion
     * contractual del financiamiento.
     */
    @Column(
            name = "vehicle_price",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal vehiclePrice;

    /**
     * Cuota inicial correspondiente a la operacion formalizada.
     */
    @Column(
            name = "down_payment",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal downPayment;

    /**
     * Monto efectivamente financiado.
     *
     * <p>
     * Corresponde al precio de venta del vehiculo menos
     * la cuota inicial.
     * </p>
     */
    @Column(
            name = "financed_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal financedAmount;

    /**
     * Tasa compensatoria mensual formalizada para el credito.
     *
     * <p>
     * Se almacena como porcentaje. Por ejemplo, 1.50 representa 1.50 %.
     * </p>
     */
    @Column(
            name = "compensatory_interest_rate",
            nullable = false,
            precision = 5,
            scale = 2
    )
    private BigDecimal compensatoryInterestRate;

    /**
     * Tasa moratoria contractual fijada para el credito.
     *
     * <p>
     * El calculo y aplicacion de la mora corresponde al proceso
     * especifico de cuotas y cobranza.
     * </p>
     */
    @Column(
            name = "moratory_interest_rate",
            nullable = false,
            precision = 5,
            scale = 2
    )
    private BigDecimal moratoryInterestRate;

    /**
     * Numero de cuotas mensuales pactadas para el financiamiento.
     */
    @Column(
            name = "installment_count",
            nullable = false
    )
    private Integer installmentCount;

    /**
     * Instante en que se formalizo la obligacion mediante
     * la firma del contrato de financiamiento.
     */
    @Column(
            name = "contract_signed_at",
            nullable = false
    )
    private OffsetDateTime contractSignedAt;

    /**
     * Identificador interno del cliente titular del credito.
     */
    @Column(
            name = "customer_id",
            nullable = false
    )
    private Long customerId;

    /**
     * Identificador interno del vehiculo financiado.
     */
    @Column(
            name = "vehicle_id",
            nullable = false
    )
    private Long vehicleId;

    /**
     * Identificador interno de la sucursal asociada al credito.
     */
    @Column(
            name = "branch_id",
            nullable = false
    )
    private Long branchId;

    /**
     * Estado financiero actual de la obligacion.
     */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(
            name = "status",
            nullable = false,
            columnDefinition = "credit_status"
    )
    private CreditStatus status;

    /**
     * Formaliza las condiciones de una solicitud aprobada, previamente persistida.
     *
     * @param application  solicitud que origina la obligacion
     * @param code         identificador publico generado por el sistema
     * @param number       numero comercial generado por el sistema
     * @param signedAt     instante de firma declarado por el operador
     * @param moratoryRate tasa moratoria diaria pactada expresada en porcentaje
     * @return credito activo con las condiciones historicas de la solicitud
     */
    public static Credit formalize(
            CreditApplication application,
            UUID code,
            String number,
            OffsetDateTime signedAt,
            BigDecimal moratoryRate) {

        Objects.requireNonNull(application);
        Objects.requireNonNull(code);
        Objects.requireNonNull(signedAt);
        Objects.requireNonNull(moratoryRate);

        if (application.getId() == null
                || application.getStatus() != CreditApplicationStatus.APPROVED
                || number == null || number.isBlank() || moratoryRate.signum() < 0) {
            throw new IllegalArgumentException("Invalid credit formalization conditions");
        }
        Credit credit = new Credit();
        credit.creditCode = code;
        credit.creditNumber = number;
        credit.creditApplicationId = application.getId();
        credit.currency = application.getCurrency();
        credit.vehiclePrice = application.getVehiclePrice();
        credit.downPayment = application.getDownPayment();
        credit.financedAmount = application.getFinancedAmount();
        credit.compensatoryInterestRate = application.getCompensatoryInterestRate();
        credit.moratoryInterestRate = moratoryRate;
        credit.installmentCount = application.getInstallmentCount();
        credit.contractSignedAt = signedAt;
        credit.customerId = application.getCustomerId();
        credit.vehicleId = application.getVehicleId();
        credit.branchId = application.getBranchId();
        credit.status = CreditStatus.ACTIVE;
        return credit;
    }


    /**
     * Marca como liquidado un credito con su cronograma contractual completo y pagado.
     *
     * @param schedule cuotas vigentes del crédito
     */
    public void settleIfFullyPaid(List<Installment> schedule) {
        if (schedule.size() == installmentCount
                && schedule.stream().allMatch(installment -> getId().equals(installment.getCreditId())
                        && installment.getPaymentStatus() == InstallmentPaymentStatus.PAID)) {
            status = CreditStatus.PAID_OFF;
        }
    }
}
