package pe.sotomayor.creditos.cash.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

import pe.sotomayor.creditos.cash.domain.exception.CashRequestConflictException;
import pe.sotomayor.creditos.cash.domain.model.enumeration.CashTransactionKind;
import pe.sotomayor.creditos.cash.domain.model.valueobject.CashTotals;

import pe.sotomayor.creditos.shared.error.ErrorCode;

import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.persistence.SoftDeleteEntity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Sesion de caja de una sucursal. Protege el saldo disponible y la consistencia del arqueo.
 *
 * @author DarwinG
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "cash_sessions")
@SQLRestriction("is_deleted = false")
public class CashSession extends SoftDeleteEntity {

    @Column(
            name = "branch_id",
            nullable = false,
            updatable = false
    )
    private long branchId;

    @Column(
            name = "opened_by",
            nullable = false,
            updatable = false
    )
    private long openedBy;

    @Column(
            name = "opened_at",
            nullable = false,
            updatable = false
    )
    private OffsetDateTime openedAt;

    @PositiveOrZero
    @Digits(integer = 10, fraction = 2)
    @Column(
            name = "opening_amount",
            nullable = false,
            updatable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal openingAmount;

    @Column(
            name = "opening_request_id",
            nullable = false,
            updatable = false
    )
    private UUID openingRequestId;

    @Column(name = "closed_by")
    private Long closedBy;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @PositiveOrZero
    @Digits(integer = 10, fraction = 2)
    @Column(
            name = "counted_amount",
            precision = 12,
            scale = 2
    )
    private BigDecimal countedAmount;

    @Column(name = "closing_request_id")
    private UUID closingRequestId;

    public static CashSession open(
            long branchId,
            long actorId,
            UUID requestId,
            BigDecimal amount,
            OffsetDateTime now) {

        requireNonNegative(amount);
        var session = new CashSession();
        session.branchId = branchId;
        session.openedBy = actorId;
        session.openedAt = now;
        session.openingAmount = amount;
        session.openingRequestId = requestId;
        session.setCreatedBy(actorId);
        return session;
    }

    public void verifyOpeningReplay(long actorId, BigDecimal amount) {
        if (openedBy != actorId || openingAmount.compareTo(amount) != 0) {
            throw new CashRequestConflictException();
        }
    }

    public BigDecimal expectedAmount(CashTotals totals) {
        return openingAmount.add(totals.income()).subtract(totals.expense());
    }

    public BigDecimal difference(CashTotals totals) {
        return countedAmount == null ? null : countedAmount.subtract(expectedAmount(totals));
    }

    public void validateTransaction(CashTransaction transaction, CashTotals totals) {
        requireOpen();
        if (transaction.getKind() == CashTransactionKind.EXPENSE
                && transaction.getAmount().compareTo(expectedAmount(totals)) > 0) {
            throw new ConflictException(ErrorCode.CASH_INSUFFICIENT_BALANCE,
                    "El egreso supera el efectivo esperado.");
        }
    }

    public void close(
            long actorId,
            UUID requestId,
            BigDecimal counted,
            long movementCount,
            CashTotals totals,
            OffsetDateTime now) {

        requireNonNegative(counted);
        if (requestId.equals(closingRequestId)) {
            if (closedBy != actorId || countedAmount.compareTo(counted) != 0
                    || totals.movementCount() != movementCount) {
                throw new CashRequestConflictException();
            }
            return;
        }
        requireOpen();
        if (totals.movementCount() != movementCount) {
            throw new ConflictException(ErrorCode.CASH_MOVEMENTS_CHANGED,
                    "Los movimientos cambiaron antes del cierre.");
        }
        closedBy = actorId;
        closedAt = now;
        countedAmount = counted;
        closingRequestId = requestId;
        setUpdatedBy(actorId);
    }

    private void requireOpen() {
        if (closedAt != null) {
            throw new ConflictException(ErrorCode.CASH_SESSION_CLOSED,
                    "La sesión de caja ya está cerrada.");
        }
    }

    private static void requireNonNegative(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new ValidationException(ErrorCode.VALIDATION_ERROR,
                    "El monto de caja debe ser mayor o igual a cero.");
        }
    }
}
