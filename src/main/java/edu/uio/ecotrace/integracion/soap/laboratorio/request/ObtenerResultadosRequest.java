package edu.uio.ecotrace.integracion.soap.laboratorio.request;

import java.time.LocalDate;

/**
 * Datos de la operación SOAP ObtenerResultados (elemento tns:ObtenerResultadosRequest del WSDL).
 * puntoMonitoreo es opcional: null = todos los puntos contratados.
 */
public record ObtenerResultadosRequest(String codigoCliente, LocalDate fechaDesde, LocalDate fechaHasta, String puntoMonitoreo) {
}
