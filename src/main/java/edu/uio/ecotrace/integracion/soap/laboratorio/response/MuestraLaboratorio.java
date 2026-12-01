package edu.uio.ecotrace.integracion.soap.laboratorio.response;

/**
 * Resultado de una muestra (tipo tns:Muestra del WSDL). valor y fechaMuestreo se conservan como texto:
 * la normalización y validación las hace la capa de integración, igual que con cualquier otra fuente.
 */
public record MuestraLaboratorio(String codigoMuestra, String puntoMonitoreo, String parametro, String valor, String unidad,
                                 String fechaMuestreo, String metodo, String cadenaCustodia) {
}
