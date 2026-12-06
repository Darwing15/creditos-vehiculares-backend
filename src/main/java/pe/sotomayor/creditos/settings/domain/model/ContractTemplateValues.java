package pe.sotomayor.creditos.settings.domain.model;

import java.util.List;
import java.util.Map;

/**
 * Valores y filas que se imprimen en una plantilla Word.
 *
 * @author DarwinG
 */
public record ContractTemplateValues(Map<String, String> fields, List<Map<String, String>> installments) {
}
