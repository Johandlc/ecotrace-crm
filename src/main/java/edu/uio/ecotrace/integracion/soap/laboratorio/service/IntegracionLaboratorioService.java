package edu.uio.ecotrace.integracion.soap.laboratorio.service;

import edu.uio.ecotrace.integracion.soap.laboratorio.dto.SincronizacionLaboratorioDto;
import java.time.LocalDate;

/**
 * Incorporación de datos de un tercero (laboratorio acreditado) vía SOAP.
 *
 * Conexión: LaboratorioSoapController la usa; la implementación combina el puerto SOAP
 * (LaboratorioResultadosPort) con la capa de integración (IngestaService).
 *
 * SOLID (D): el controlador no sabe que detrás hay SOAP, y el servicio no sabe cómo se arma el sobre.
 */
public interface IntegracionLaboratorioService {

    /** Máximo de días por consulta (límite acordado con el proveedor). */
    int MAX_DIAS = 92;

    SincronizacionLaboratorioDto sincronizar(LocalDate desde, LocalDate hasta, String puntoId);
}
