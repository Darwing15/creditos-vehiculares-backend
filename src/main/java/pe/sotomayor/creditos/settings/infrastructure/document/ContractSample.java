package pe.sotomayor.creditos.settings.infrastructure.document;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateValues;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

import static java.util.Map.entry;

/**
 * Modelo de prueba fijo para verificar ambas plantillas sin consultar datos operativos.
 *
 * @author DarwinG
 */
final class ContractSample {

    private ContractSample() {
    }

    static ContractTemplateValues forType(ContractTemplateType type) {
        var fields = new HashMap<>(Map.ofEntries(
                entry("CLIENTE_NOMBRE", "MARTA VALERIA EJEMPLO RAMÍREZ"),
                entry("CLIENTE_DNI", "00000000"),
                entry("CLIENTE_DOMICILIO", "AV. DE LA MUESTRA N.° 123, URBANIZACIÓN LOS JARDINES"),
                entry("VEHICULO_MARCA", "MARCA DE PRUEBA"),
                entry("VEHICULO_MODELO", "MODELO DEMOSTRACIÓN"),
                entry("VEHICULO_TIPO", "MOTOCICLETA"),
                entry("VEHICULO_ANIO", "2027"),
                entry("VEHICULO_COLOR", "AZUL"),
                entry("VEHICULO_MOTOR", "MOTOR-MUESTRA-01"),
                entry("VEHICULO_CHASIS", "CHASIS-MUESTRA-01"),
                entry("VEHICULO_PLACA", "POR ASIGNAR"),
                entry("FIRMA_DIA", "18"),
                entry("FIRMA_MES", "enero"),
                entry("FIRMA_ANIO", "2027")));
        if (type == ContractTemplateType.DEBT_RECOGNITION) {
            fields.putAll(Map.of(
                    "PRECIO_VENTA", "S/ 7,500.00",
                    "VENDEDOR", "GRUPO SOTOMAYOR S.A.C.",
                    "MONTO_FINANCIADO", "6,500.00",
                    "MONTO_EN_LETRAS", "Seis mil quinientos con 00/100",
                    "MONEDA_EN_LETRAS", "SOLES",
                    "CUOTAS_EN_LETRAS", "diez",
                    "NUMERO_CUOTAS", "10"));
            return new ContractTemplateValues(Map.copyOf(fields), installmentsExample());
        }
        fields.putAll(Map.ofEntries(
                entry("CLIENTE_DISTRITO", "TOCACHE"),
                entry("CLIENTE_PROVINCIA", "TOCACHE"),
                entry("CLIENTE_DEPARTAMENTO", "SAN MARTÍN"),
                entry("DEUDA_FECHA", "18 de enero de 2027"),
                entry("VEHICULO_CLASE", "MOTOCICLETA DE PRUEBA"),
                entry("VEHICULO_VIN", "VIN-MUESTRA-01"),
                entry("VEHICULO_PARTIDA", "PENDIENTE DE INSCRIPCIÓN"),
                entry("VALOR_ADQUISICION", "7,000.00"),
                entry("GUARDA_DIRECCION", "JIRÓN DE LA DEMOSTRACIÓN N.° 456"),
                entry("GUARDA_DISTRITO", "TOCACHE"),
                entry("GUARDA_PROVINCIA", "TOCACHE"),
                entry("GUARDA_DEPARTAMENTO", "SAN MARTÍN"),
                entry("GUARDA_REFERENCIA", "FRENTE AL PARQUE DE LA MUESTRA"),
                entry("PENALIDAD_RESTITUCION", "15.00"),
                entry("CEDENTE_CORREO", "cedente@example.invalid"),
                entry("CEDENTE_TELEFONO", "000 000 000"),
                entry("CLIENTE_CORREO", "cliente@example.invalid"),
                entry("CLIENTE_TELEFONO", "000 000 000"),
                entry("ACTA_DIA", "20"),
                entry("ACTA_MES", "enero"),
                entry("ACTA_ANIO", "2027"),
                entry("ACTA_KILOMETRAJE", "2"),
                entry("ACTA_DOCUMENTACION", "Ficha técnica y constancia de prueba"),
                entry("ACTA_ACCESORIOS", "Herramientas y accesorios de prueba")));
        return new ContractTemplateValues(Map.copyOf(fields), List.of());
    }

    private static List<Map<String, String>> installmentsExample() {
        var amount = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        var date = DateTimeFormatter.ofPattern("dd/MM/uuuu");
        LocalDate firstDue = LocalDate.of(2027, 2, 12);
        return IntStream.rangeClosed(1, 10)
                .mapToObj(number -> Map.of(
                        "CUOTA_FECHA", firstDue.plusMonths(number - 1L).format(date),
                        "CUOTA_NUMERO", Integer.toString(number),
                        "CUOTA_IMPORTE", amount.format(new BigDecimal("760.50")),
                        "CUOTA_CAPITAL", amount.format(650),
                        "CUOTA_SALDO", amount.format((10 - number) * 650)))
                .toList();
    }
}
