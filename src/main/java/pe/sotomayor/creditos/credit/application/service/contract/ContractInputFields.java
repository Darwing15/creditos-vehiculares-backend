package pe.sotomayor.creditos.credit.application.service.contract;

import pe.sotomayor.creditos.credit.application.dto.contract.ContractPreparationResponse.Input;
import pe.sotomayor.creditos.customers.domain.model.entity.Customer;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Define los campos de captura que completan el cliente y la unidad de la solicitud.
 *
 * @author DarwinG
 */
enum ContractInputFields {
    CLIENTE_DOMICILIO("Domicilio contractual", true, "text"),
    CLIENTE_DISTRITO("Distrito del cliente", true, "text"),
    CLIENTE_PROVINCIA("Provincia del cliente", true, "text"),
    CLIENTE_DEPARTAMENTO("Departamento del cliente", true, "text"),
    CLIENTE_CORREO("Correo del cliente", false, "email"),
    CLIENTE_TELEFONO("Teléfono o WhatsApp del cliente", false, "text"),
    VEHICULO_CLASE("Clase del vehículo", true, "text"),
    VEHICULO_VIN("Serie o VIN", false, "text"),
    VEHICULO_PLACA("Placa", false, "text"),
    VEHICULO_PARTIDA("Partida registral", false, "text"),
    VALOR_ADQUISICION("Valor de adquisición en soles", true, "money"),
    GUARDA_DIRECCION("Dirección de guarda", true, "text"),
    GUARDA_DISTRITO("Distrito de guarda", true, "text"),
    GUARDA_PROVINCIA("Provincia de guarda", true, "text"),
    GUARDA_DEPARTAMENTO("Departamento de guarda", true, "text"),
    GUARDA_REFERENCIA("Referencia de guarda", false, "text"),
    VENDEDOR("Proveedor o vendedor", true, "text"),
    CEDENTE_CORREO("Correo del cedente", false, "email"),
    CEDENTE_TELEFONO("Teléfono o WhatsApp del cedente", false, "text"),
    PENALIDAD_RESTITUCION("Penalidad diaria de restitución en soles", true, "money");

    private static final Pattern MONEY = Pattern.compile("[0-9]{1,10}(?:[.][0-9]{1,2})?");
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+[.][^\\s@]+");
    private final String label;
    private final boolean required;
    private final String format;

    ContractInputFields(String label, boolean required, String format) {
        this.label = label;
        this.required = required;
        this.format = format;
    }

    static List<Input> defaults(Customer customer) {
        return Arrays.stream(values()).map(field -> new Input(
                field.name(),
                field.label,
                field.valueFrom(customer),
                field.required,
                field.format)).toList();
    }

    static Map<String, String> resolve(Customer customer, Map<String, String> input) {
        Map<String, String> result = new LinkedHashMap<>();
        for (var field : values()) {
            String value = input.getOrDefault(field.name(), field.valueFrom(customer)).strip();
            field.validate(value);
            result.put(field.name(), value);
        }
        if (!result.keySet().containsAll(input.keySet())) {
            throw invalid();
        }
        return Map.copyOf(result);
    }

    private String valueFrom(Customer customer) {
        String value = switch (this) {
            case CLIENTE_DOMICILIO -> customer.getAddress();
            case CLIENTE_CORREO -> customer.getEmail();
            case CLIENTE_TELEFONO -> customer.getPhone();
            case VENDEDOR -> "GRUPO SOTOMAYOR S.A.C.";
            default -> "";
        };
        return value == null ? "" : value;
    }

    private void validate(String value) {
        if (value.length() > 300 || value.codePoints().anyMatch(Character::isISOControl)
                || (required && value.isEmpty())) {
            throw invalid();
        }
        if ("money".equals(format) && (!MONEY.matcher(value).matches()
                || (this == VALOR_ADQUISICION && new BigDecimal(value).signum() == 0))) {
            throw invalid();
        }
        if ("email".equals(format) && !value.isEmpty() && !EMAIL.matcher(value).matches()) {
            throw invalid();
        }
    }

    private static ValidationException invalid() {
        return new ValidationException(ErrorCode.CREDIT_CONTRACT_FIELDS_INVALID,
                "Missing or invalid supplemental contract fields");
    }
}
