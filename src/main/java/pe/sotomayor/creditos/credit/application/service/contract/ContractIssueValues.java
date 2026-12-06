package pe.sotomayor.creditos.credit.application.service.contract;

import pe.sotomayor.creditos.credit.application.dto.contract.PrepareContractsRequest;
import pe.sotomayor.creditos.credit.domain.model.entity.CreditApplication;
import pe.sotomayor.creditos.credit.domain.model.valueobject.ContractIssue;
import pe.sotomayor.creditos.credit.domain.model.valueobject.PlannedInstallment;

import pe.sotomayor.creditos.customers.domain.model.entity.Customer;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateValues;
import pe.sotomayor.creditos.vehicles.domain.model.entity.Vehicle;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static java.util.Map.entry;

/**
 * Construye los valores impresos de ambos Word y el Anexo A a partir de la misma operacion.
 *
 * @author DarwinG
 */
final class ContractIssueValues {
    private static final Locale PERU = Locale.forLanguageTag("es-PE");
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' uuuu", PERU);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private ContractIssueValues() {
    }

    static ContractIssue.Snapshot from(CreditApplication application,
                                       Customer customer,
                                       Vehicle vehicle,
                                       PrepareContractsRequest request,
                                       List<PlannedInstallment> schedule) {

        var fields = ContractInputFields.resolve(customer, request.fields());

        var common = Map.ofEntries(
                entry("CLIENTE_NOMBRE", customer.getFullName()),
                entry("CLIENTE_DNI", customer.getDocumentNumber()),
                entry("CLIENTE_DOMICILIO", fields.get("CLIENTE_DOMICILIO")),
                entry("VEHICULO_TIPO", vehicle.getVehicleType()),
                entry("VEHICULO_MARCA", vehicle.getBrand()),
                entry("VEHICULO_MODELO", vehicle.getModel()),
                entry("VEHICULO_ANIO", vehicle.getManufacturingYear().toString()),
                entry("VEHICULO_COLOR", vehicle.getColor()),
                entry("VEHICULO_MOTOR", vehicle.getEngineNumber()),
                entry("VEHICULO_CHASIS", vehicle.getChassisNumber()),
                entry("VEHICULO_PLACA", optional(fields, "VEHICULO_PLACA", "POR ASIGNAR")));

        var debt = new HashMap<>(common);

        debt.putAll(Map.of(
                "PRECIO_VENTA", "S/ " + SpanishContractNumbers.amount(application.getVehiclePrice()),
                "VENDEDOR", fields.get("VENDEDOR"),
                "MONTO_FINANCIADO", SpanishContractNumbers.amount(application.getFinancedAmount()),
                "MONTO_EN_LETRAS", SpanishContractNumbers.solesInWords(application.getFinancedAmount()),
                "MONEDA_EN_LETRAS", "SOLES",
                "NUMERO_CUOTAS", Integer.toString(application.getInstallmentCount()),
                "CUOTAS_EN_LETRAS", SpanishContractNumbers.integer(application.getInstallmentCount())));

        signatureDate(debt, request.debtDate());

        var assignment = new HashMap<>(common);

        for (String key : List.of("CLIENTE_DISTRITO", "CLIENTE_PROVINCIA", "CLIENTE_DEPARTAMENTO",
                "VEHICULO_CLASE", "GUARDA_DIRECCION", "GUARDA_DISTRITO", "GUARDA_PROVINCIA", "GUARDA_DEPARTAMENTO")) {
            assignment.put(key, fields.get(key));
        }

        assignment.put("VEHICULO_VIN", optional(fields, "VEHICULO_VIN", "POR ASIGNAR"));
        assignment.put("VEHICULO_PARTIDA", optional(fields, "VEHICULO_PARTIDA", "PENDIENTE DE INSCRIPCIÓN"));

        for (String key : List.of("GUARDA_REFERENCIA", "CEDENTE_CORREO", "CEDENTE_TELEFONO", "CLIENTE_CORREO",
                "CLIENTE_TELEFONO")) {
            assignment.put(key, optional(fields, key, "NO CONSIGNADO"));
        }

        assignment.put("DEUDA_FECHA", request.debtDate().format(LONG_DATE));

        for (String key : List.of("VALOR_ADQUISICION", "PENALIDAD_RESTITUCION")) {
            assignment.put(key, SpanishContractNumbers.amount(new BigDecimal(fields.get(key))));
        }

        for (String key : List.of("ACTA_DIA", "ACTA_MES", "ACTA_ANIO", "ACTA_KILOMETRAJE", "ACTA_DOCUMENTACION",
                "ACTA_ACCESORIOS")) {
            assignment.put(key, "________");
        }

        signatureDate(assignment, request.assignmentDate());

        var rows = schedule.stream().map(row -> Map.of(
                "CUOTA_FECHA", row.dueDate().format(SHORT_DATE),
                "CUOTA_NUMERO", Integer.toString(row.number()),
                "CUOTA_IMPORTE", SpanishContractNumbers.amount(row.amount()),
                "CUOTA_CAPITAL", SpanishContractNumbers.amount(row.principal()),
                "CUOTA_SALDO", SpanishContractNumbers.amount(row.outstandingPrincipal()))).toList();

        return new ContractIssue.Snapshot(
                application.getVehiclePrice(),
                application.getDownPayment(),
                application.getFinancedAmount(),
                application.getCompensatoryInterestRate(),
                List.copyOf(schedule),
                fields,
                new ContractTemplateValues(Map.copyOf(debt), rows),
                new ContractTemplateValues(Map.copyOf(assignment), List.of()));
    }

    private static void signatureDate(Map<String, String> fields, LocalDate date) {
        fields.put("FIRMA_DIA", Integer.toString(date.getDayOfMonth()));
        fields.put("FIRMA_MES", date.format(DateTimeFormatter.ofPattern("MMMM", PERU)));
        fields.put("FIRMA_ANIO", Integer.toString(date.getYear()));
    }

    private static String optional(Map<String, String> fields, String key, String absent) {
        var value = fields.get(key);
        return value.isEmpty() ? absent : value;
    }
}
