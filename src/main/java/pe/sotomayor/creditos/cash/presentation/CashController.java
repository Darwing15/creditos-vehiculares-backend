package pe.sotomayor.creditos.cash.presentation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.cash.application.dto.request.CloseCashSessionRequest;
import pe.sotomayor.creditos.cash.application.dto.request.OpenCashSessionRequest;
import pe.sotomayor.creditos.cash.application.dto.request.RegisterCashTransactionRequest;
import pe.sotomayor.creditos.cash.application.dto.response.CashSessionResponse;
import pe.sotomayor.creditos.cash.application.dto.response.CashTransactionPageResponse;

import pe.sotomayor.creditos.cash.application.usecase.CloseCashSessionUseCase;
import pe.sotomayor.creditos.cash.application.usecase.ListCashSessionsUseCase;
import pe.sotomayor.creditos.cash.application.usecase.ListCashTransactionsUseCase;
import pe.sotomayor.creditos.cash.application.usecase.OpenCashSessionUseCase;
import pe.sotomayor.creditos.cash.application.usecase.RegisterCashTransactionUseCase;

import java.util.List;

/**
 * Expone la operacion manual de caja en soles de la sucursal autenticada.
 *
 * @author DarwinG
 */
@RestController
@RequestMapping("/api/cash")
@RequiredArgsConstructor
@Validated
public class CashController {

    private final ListCashSessionsUseCase listSessions;
    private final ListCashTransactionsUseCase listTransactions;
    private final OpenCashSessionUseCase openSession;
    private final RegisterCashTransactionUseCase registerTransaction;
    private final CloseCashSessionUseCase closeSession;

    @GetMapping
    public List<CashSessionResponse> recentSessions() {
        return listSessions.list();
    }

    @GetMapping("/sessions/{id}/movements")
    public CashTransactionPageResponse movements(
            @PathVariable @Positive long id,
            @RequestParam(defaultValue = "0") @PositiveOrZero int page) {
        return listTransactions.list(id, page);
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void open(@Valid @RequestBody OpenCashSessionRequest request) {
        openSession.open(request);
    }

    @PostMapping("/sessions/{id}/movements")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void record(
            @PathVariable @Positive long id,
            @Valid @RequestBody RegisterCashTransactionRequest request) {
        registerTransaction.register(id, request);
    }

    @PostMapping("/sessions/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(
            @PathVariable @Positive long id,
            @Valid @RequestBody CloseCashSessionRequest request) {
        closeSession.close(id, request);
    }
}
