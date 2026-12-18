package pe.sotomayor.creditos.shared.error;

/**
 * Enumeracion que define los codigos de error utilizados por la aplicacion.
 *
 * <p>
 * Cada constante representa una condicion de negocio identificable por los
 * clientes de la API y constituye un contrato estable entre el dominio y la
 * capa de presentacion.
 * </p>
 *
 * <p>
 * Los codigos se agrupan por modulo para facilitar su mantenimiento y
 * evolucion.
 * </p>
 *
 * @author DarwinG
 */
public enum ErrorCode {

    // ==========================================================
    // SECURITY
    // ==========================================================

    USER_NOT_FOUND,

    USER_ALREADY_EXISTS,

    USER_INACTIVE,

    INVALID_CREDENTIALS,

    ROLE_NOT_FOUND,

    ROLE_ALREADY_EXISTS,

    ROLE_IN_USE,

    BRANCH_NOT_FOUND,

    BRANCH_ALREADY_EXISTS,

    BRANCH_IN_USE,

    BRANCH_INACTIVE,

    ACCOUNT_DISABLED,

    NEW_PASSWORD_MUST_BE_DIFFERENT,

    /**
     * La solicitud contiene un codigo de permiso ajeno al catalogo admitido.
     */
    INVALID_PERMISSION,
    /**
     * La operacion dejaria el sistema sin un administrador de seguridad operativo.
     */
    LAST_SECURITY_ADMIN_REQUIRED,
    /**
     * El actor intento desactivar el usuario con el que esta operando.
     */
    SECURITY_SELF_DEACTIVATION,

    // ==========================================================
    // CUSTOMERS
    // ==========================================================

    CUSTOMER_NOT_FOUND,

    CUSTOMER_ALREADY_EXISTS,

    CUSTOMER_INVALID_CE,

    IDENTITY_DOCUMENT_INVALID,

    IDENTITY_NOT_FOUND,

    IDENTITY_LOOKUP_DISABLED,

    IDENTITY_RATE_LIMITED,

    IDENTITY_QUOTA_EXHAUSTED,

    IDENTITY_PROVIDER_UNAVAILABLE,

    IDENTITY_PROVIDER_TIMEOUT,

    IDENTITY_PROVIDER_INVALID_RESPONSE,

    // ==========================================================
    // VEHICLES
    // ==========================================================

    VEHICLE_NOT_FOUND,

    VEHICLE_ALREADY_EXISTS,

    VEHICLE_OUT_OF_STOCK,

    VEHICLE_NOT_EDITABLE,

    // ==========================================================
    // CREDITS
    // ==========================================================

    // CreditApplication

    CREDIT_APPLICATION_INVALID_STATUS_TRANSITION,

    CREDIT_APPLICATION_RESOLUTION_DATE_REQUIRED,

    CREDIT_APPLICATION_RESOLVER_REQUIRED,

    CREDIT_APPLICATION_REJECTION_REASON_REQUIRED,

    CREDIT_APPLICATION_INVALID_DOWN_PAYMENT,

    CREDIT_APPLICATION_INVALID_FINANCED_AMOUNT,

    CREDIT_APPLICATION_INVALID_COMPENSATORY_INTEREST_RATE,

    CREDIT_APPLICATION_INVALID_INSTALLMENT_COUNT,

    CREDIT_APPLICATION_UNFEASIBLE_INSTALLMENTS,

    CREDIT_APPLICATION_PREVIEW_REQUIRES_APPROVAL,

    CREDIT_APPLICATION_ALREADY_FORMALIZED,

    CREDIT_FORMALIZATION_INVALID_DATES,

    CREDIT_APPLICATION_NOT_FOUND,

    // Credit

    CREDIT_NOT_FOUND,

    CREDIT_ALREADY_CANCELLED,

    CREDIT_ALREADY_FINISHED,

    // ==========================================================
    // INSTALLMENTS
    // ==========================================================

    INSTALLMENT_NOT_FOUND,

    INSTALLMENT_ALREADY_PAID,

    INSTALLMENT_INVALID_NUMBER,

    INSTALLMENT_INVALID_PRINCIPAL_AMOUNT,

    INSTALLMENT_INVALID_COMPENSATORY_INTEREST_AMOUNT,

    INSTALLMENT_INVALID_OUTSTANDING_PRINCIPAL,

    // ==========================================================
    // PAYMENTS
    // ==========================================================

    PAYMENT_NOT_FOUND,

    PAYMENT_ALREADY_APPLIED,

    PAYMENT_INVALID_AMOUNT,

    PAYMENT_EXCEEDS_BALANCE,

    PAYMENT_INSTALLMENT_NOT_DUE,

    PAYMENT_METHOD_INVALID,

    PAYMENT_REQUEST_CONFLICT,

    PAYMENT_CASH_SESSION_REQUIRED,

    // ==========================================================
    // CASH
    // ==========================================================

    CASH_TRANSACTION_NOT_FOUND,

    CASH_SESSION_NOT_FOUND,

    CASH_SESSION_ALREADY_OPEN,

    CASH_SESSION_CLOSED,

    CASH_INSUFFICIENT_BALANCE,

    CASH_REQUEST_CONFLICT,

    CASH_MOVEMENTS_CHANGED,

    // ==========================================================
    // GENERALES
    // ==========================================================

    VALIDATION_ERROR,

    /**
     * El enlace de restablecimiento es invalido, vencio o ya se utilizo.
     */
    PASSWORD_RESET_TOKEN_INVALID,
    /**
     * El conjunto filtrado supera el limite de filas de una exportacion.
     */
    REPORT_EXPORT_LIMIT_EXCEEDED,

    RESOURCE_NOT_FOUND,

    RESOURCE_ALREADY_EXISTS,

    UNAUTHORIZED,

    FORBIDDEN,

    /**
     * La escritura no pudo confirmarse porque otra transaccion modifico el registro.
     */
    CONCURRENT_MODIFICATION,

    CONTRACT_TEMPLATE_INVALID,

    CONTRACT_TEMPLATE_PREVIEW_UNAVAILABLE,

    CREDIT_CONTRACT_UNAVAILABLE,

    CREDIT_CONTRACT_DATES_INVALID,

    CREDIT_CONTRACT_FIELDS_INVALID,

    CREDIT_CONTRACT_SIGNATURE_INVALID,

    CREDIT_CONTRACT_PDF_INVALID,

    CREDIT_CONTRACT_ALREADY_ARCHIVED,

    /**
     * Una restriccion persistente impide completar la operacion con los datos recibidos.
     */
    DATA_INTEGRITY_CONFLICT,

    INTERNAL_ERROR

}
