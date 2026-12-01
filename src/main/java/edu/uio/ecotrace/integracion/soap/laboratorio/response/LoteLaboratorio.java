package edu.uio.ecotrace.integracion.soap.laboratorio.response;

import java.time.OffsetDateTime;

/** Cabecera del lote de resultados (tipo tns:Lote del WSDL). */
public record LoteLaboratorio(String numeroLote, OffsetDateTime fechaEmision, String laboratorio, String acreditacionSAE, int totalMuestras) {
}
