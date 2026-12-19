package pe.sotomayor.creditos.payments.application.usecase;

import pe.sotomayor.creditos.payments.application.dto.request.CollectionBand;
import pe.sotomayor.creditos.payments.application.dto.response.CollectionPage;
import pe.sotomayor.creditos.payments.application.dto.response.UpcomingPage;

/**
 * Consulta cuotas por cobrar, avisos e indicadores de la sucursal autenticada.
 *
 * @author DarwinG
 */
public interface ListCollectionsUseCase {

    /**
     * @param search texto a buscar en el cliente o numero de credito
     * @param band   tramo de atraso
     * @param page   pagina desde cero
     * @param size   tamanio de pagina
     * @return cartera e indicadores del día comercial en Lima
     */
    CollectionPage list(String search, CollectionBand band, int page, int size);

    /**
     * Consulta los vencimientos de hoy y los proximos siete días en la sede autenticada.
     *
     * @param page pagina desde cero
     * @param size maximo de avisos, cero para obtener solo el total
     * @return avisos y cantidad de cuotas con saldo
     */
    UpcomingPage upcoming(int page, int size);
}
