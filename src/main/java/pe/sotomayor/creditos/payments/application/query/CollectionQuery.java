package pe.sotomayor.creditos.payments.application.query;

import pe.sotomayor.creditos.payments.application.dto.request.CollectionBand;
import pe.sotomayor.creditos.payments.application.dto.response.CollectionPage;
import pe.sotomayor.creditos.payments.application.dto.response.UpcomingPage;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Puerto de lectura paginada para la cartera y los avisos de la sucursal.
 *
 * @author DarwinG
 */
public interface CollectionQuery {

    /**
     * Consulta vencimientos, saldos e ingresos para un dia comercial.
     *
     * @param branchId   sucursal autenticada
     * @param date       fecha comercial
     * @param startOfDay inicio del dia comercial para los ingresos
     * @param nextDay    inicio del dia comercial siguiente
     * @param search     busqueda parcial de cliente o credito
     * @param band       tramo solicitado
     * @param page       pagina desde cero
     * @param size       cantidad de filas
     * @return pagina con indicadores para la sucursal
     */
    CollectionPage find(
            long branchId,
            LocalDate date,
            OffsetDateTime startOfDay,
            OffsetDateTime nextDay,
            String search,
            CollectionBand band,
            int page,
            int size
    );

    /**
     * Devuelve avisos de una sede entre ambas fechas inclusive.
     * Si el tamaño es cero, solo consulta la cantidad de cuotas.
     */
    UpcomingPage upcoming(long branchId, LocalDate today, LocalDate through, int page, int size);
}
