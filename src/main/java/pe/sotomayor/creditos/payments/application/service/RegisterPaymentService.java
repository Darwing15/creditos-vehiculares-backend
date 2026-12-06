package pe.sotomayor.creditos.payments.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.cash.application.usecase.RegisterCashCollectionUseCase;

import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditStatus;
import pe.sotomayor.creditos.credit.domain.repository.CreditRepository;
import pe.sotomayor.creditos.credit.domain.repository.InstallmentRepository;

import pe.sotomayor.creditos.payments.application.dto.request.RegisterPaymentRequest;
import pe.sotomayor.creditos.payments.application.dto.response.PaymentResponse;
import pe.sotomayor.creditos.payments.application.mapper.PaymentMapper;
import pe.sotomayor.creditos.payments.application.usecase.RegisterPaymentUseCase;

import pe.sotomayor.creditos.payments.domain.model.entity.Payment;
import pe.sotomayor.creditos.payments.domain.model.enumeration.PaymentMethod;
import pe.sotomayor.creditos.payments.domain.repository.PaymentRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Coordina el pago, el saldo y el ingreso de efectivo bajo una sola transaccion.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RegisterPaymentService implements RegisterPaymentUseCase {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final CreditRepository credits;
    private final InstallmentRepository installments;
    private final PaymentRepository payments;
    private final RegisterCashCollectionUseCase cash;
    private final CurrentBranchProvider branches;
    private final CurrentUserProvider users;
    private final PaymentMapper mapper;
    private final Clock clock;

    @Override
    public PaymentResponse register(
            UUID creditCode,
            int installmentNumber,
            RegisterPaymentRequest request) {

        var credit = credits.findForPayment(creditCode, branches.getCurrentBranchId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CREDIT_NOT_FOUND, "Crédito no encontrado."));

        var schedule = installments.findAllByCreditIdOrderByInstallmentNumberAsc(credit.getId());

        var installment = schedule.stream()
                .filter(candidate -> candidate.getInstallmentNumber() == installmentNumber)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.INSTALLMENT_NOT_FOUND, "Cuota no encontrada."));

        String reference = request.reference() == null ? null : request.reference().strip();

        var replay = payments.findByInstallmentIdAndRequestId(installment.getId(), request.requestId());

        if (replay.isPresent()) {
            Payment previous = replay.get();
            previous.verifyReplay(request.amount(), request.method(), reference);
            return mapper.toResponse(previous);
        }

        if (credit.getStatus() == CreditStatus.PAID_OFF || installment.getBalance().signum() == 0) {
            throw new ConflictException(ErrorCode.INSTALLMENT_ALREADY_PAID, "La cuota ya está pagada.");
        }

        var paidAt = OffsetDateTime.ofInstant(clock.instant().truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC);

        if (installment.getDueDate().isAfter(paidAt.atZoneSameInstant(LIMA).toLocalDate())) {
            throw new ConflictException(ErrorCode.PAYMENT_INSTALLMENT_NOT_DUE, "Solo se cobran cuotas exigibles.");
        }

        var payment = Payment.apply(installment, credit.getCurrency(), request.requestId(), request.amount(),
                request.method(), reference, paidAt, users.getCurrentUserId());

        if (payment.getMethod() == PaymentMethod.CASH) {
            cash.register(payment.getCode(), payment.getAmount(),
                    "Cobro " + credit.getCreditNumber() + " / Cuota " + installmentNumber);
        }

        credit.settleIfFullyPaid(schedule);

        return mapper.toResponse(payments.save(payment));
    }
}
