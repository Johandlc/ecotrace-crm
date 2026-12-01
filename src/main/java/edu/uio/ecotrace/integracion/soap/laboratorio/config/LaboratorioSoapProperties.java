package edu.uio.ecotrace.integracion.soap.laboratorio.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades ecotrace.soap.laboratorio.* del servicio SOAP de resultados del laboratorio (tercero).
 *
 * @param url           endpoint SOAP del proveedor. Admite placeholders que se resuelven en cada llamada
 *                      (p. ej. ${local.server.port} para apuntar al simulador local).
 * @param codigoCliente identificador de EcoTrace ante el laboratorio
 * @param timeoutMs     tiempo máximo de conexión y lectura
 * @param simulador     activa el laboratorio simulado en /simulador/laboratorio/ws (sólo desarrollo y pruebas)
 */
@ConfigurationProperties("ecotrace.soap.laboratorio")
public record LaboratorioSoapProperties(String url, String codigoCliente, int timeoutMs, boolean simulador) {
}
