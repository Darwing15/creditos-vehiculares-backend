package pe.sotomayor.creditos.credit.application.port.contract;

/**
 * Inspecciona la estructura de un PDF de archivo.
 *
 * @author DarwinG
 */
public interface SignedContractPdf {

    /**
     * Devuelve el numero de paginas si el archivo es legible y admite el archivo.
     */
    int inspect(byte[] pdf);
}
