package pe.sotomayor.creditos.cash.application.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import pe.sotomayor.creditos.cash.application.dto.request.OpenCashSessionRequest;
import pe.sotomayor.creditos.cash.application.dto.request.RegisterCashTransactionRequest;
import pe.sotomayor.creditos.cash.application.dto.response.CashSessionResponse;
import pe.sotomayor.creditos.cash.application.dto.response.CashTransactionPageResponse;
import pe.sotomayor.creditos.cash.application.dto.response.CashTransactionResponse;

import pe.sotomayor.creditos.cash.domain.model.entity.CashSession;
import pe.sotomayor.creditos.cash.domain.model.entity.CashTransaction;
import pe.sotomayor.creditos.cash.domain.model.valueobject.CashTotals;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Convierte los contratos de aplicacion y delega la creacion a las fabricas de Caja.
 *
 * @author DarwinG
 */
@Mapper(componentModel = "spring")
public interface CashMapper {

    @Mapping(target = "expectedAmount", expression = "java(session.expectedAmount(totals))")
    @Mapping(target = "difference", expression = "java(session.difference(totals))")
    CashSessionResponse toSessionResponse(CashSession session, CashTotals totals);

    CashTransactionResponse toTransactionResponse(CashTransaction transaction);

    List<CashTransactionResponse> toTransactionResponses(List<CashTransaction> transactions);

    @Mapping(target = "items", source = "transactions")
    CashTransactionPageResponse toTransactionPage(
            List<CashTransaction> transactions,
            boolean hasNext);

    default CashSession toSession(
            OpenCashSessionRequest request,
            long branchId,
            long actorId,
            OffsetDateTime now) {

        return CashSession.open(
                branchId,
                actorId,
                request.requestId(),
                request.amount(),
                now
        );
    }

    default CashTransaction toTransaction(
            RegisterCashTransactionRequest request,
            long sessionId,
            long actorId,
            OffsetDateTime now) {

        return CashTransaction.create(
                sessionId,
                actorId,
                request.requestId(),
                request.kind(),
                request.amount(),
                request.description(),
                now
        );
    }
}
