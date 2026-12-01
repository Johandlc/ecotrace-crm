package edu.uio.ecotrace.integracion.soap.laboratorio.response;

import java.util.List;

/**
 * Respuesta de ObtenerResultados ya interpretada, junto con los mensajes SOAP crudos para auditoría.
 */
public record ObtenerResultadosResponse(LoteLaboratorio lote, List<MuestraLaboratorio> muestras, String peticionXml, String respuestaXml) {
}
