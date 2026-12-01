package edu.uio.ecotrace.integracion.soap.laboratorio.dto;

import edu.uio.ecotrace.integracion.ingesta.dto.ResultadoIngestaDto;

/**
 * Resultado de una sincronización SOAP con el laboratorio: cabecera del lote, qué pasó en la capa de
 * integración (aceptados, ya existían, rechazados) y los mensajes SOAP intercambiados (recortados) para auditoría.
 */
public record SincronizacionLaboratorioDto(String numeroLote, String laboratorio, String acreditacion, Long fechaEmision,
                                           int totalMuestras, ResultadoIngestaDto ingesta, String peticionXml, String respuestaXml) {
}
