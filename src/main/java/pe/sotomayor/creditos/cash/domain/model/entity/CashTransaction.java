package pe.sotomayor.creditos.cash.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.SQLRestriction;

import pe.sotomayor.creditos.cash.domain.exception.CashRequestConflictException;
import pe.sotomayor.creditos.cash.domain.model.enumeration.CashTransactionKind;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.persistence.SoftDeleteEntity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Movimiento inmutable de efectivo, asociado a una sesion y a un usuario responsable.
 *
 * @author DarwinG
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "cash_movements")
@Immutable
@SQLRestriction("is_deleted = false")
public class CashTransaction extends SoftDeleteEntity {

    @Column(
            name = "session_id",
            nullable = false,
            updatable = false
    )
    private long sessionId;

    @Column(
            name = "request_id",
            nullable = false,
            updatable = false
    )
    private UUID requestId;

    @Column(
            name = "recorded_by",
            nullable = false,
            updatable = false
    )
    private long recordedBy;

    @Column(
            name = "recorded_at",
            nullable = false,
            updatable = false
    )
    private OffsetDateTime recordedAt;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "kind",
            nullable = false,
            updatable = false,
            length = 7
    )
    private CashTransactionKind kind;

    @Positive
    @Digits(integer = 10, fraction = 2)
    @Column(
            name = "amount",
            nullable = false,
            updatable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal amount;

    @NotBlank
    @Size(max = 200)
    @Column(
            name = "description",
            nullable = false,
            updatable = false,
            length = 200
    )
    private String description;

    public static CashTransaction create(
            long sessionId,
            long actorId,
            UUID requestId,
            CashTransactionKind kind,
            BigDecimal amount,
            String description,
            OffsetDateTime now) {

        if (amount == null || amount.signum() <= 0) {
            throw new ValidationException(ErrorCode.VALIDATION_ERROR,
                    "El importe del movimiento debe ser positivo.");
        }

        if (description == null || description.isBlank()) {
            throw new ValidationException(ErrorCode.VALIDATION_ERROR,
                    "El concepto del movimiento es obligatorio.");
        }

        var transaction = new CashTransaction();
        transaction.sessionId = sessionId;
        transaction.requestId = requestId;
        transaction.recordedBy = actorId;
        transaction.recordedAt = now;
        transaction.kind = kind;
        transaction.amount = amount;
        transaction.description = description.strip();
        transaction.setCreatedBy(actorId);
        return transaction;
    }

    public void verifyReplay(CashTransaction requested) {
        if (recordedBy != requested.recordedBy
                || kind != requested.kind
                || amount.compareTo(requested.amount) != 0
                || !description.equals(requested.description)) {
            throw new CashRequestConflictException();
        }
    }
}
