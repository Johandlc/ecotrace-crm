package edu.uio.ecotrace.integracion.soap.laboratorio.client;

import edu.uio.ecotrace.integracion.soap.laboratorio.request.ObtenerResultadosRequest;
import edu.uio.ecotrace.integracion.soap.laboratorio.response.ObtenerResultadosResponse;

/**
 * Puerto (contrato) hacia el servicio de resultados del laboratorio, en términos del dominio.
 *
 * SOLID:
 *  - D: el servicio de negocio depende de este puerto, no de SOAP. Si el laboratorio migra a REST,
 *    sólo cambia la implementación (LaboratorioSoapClient).
 *  - I: una sola operación, la que EcoTrace necesita del WSDL.
 */
public interface LaboratorioResultadosPort {

    /**
     * Invoca ObtenerResultados.
     * @throws edu.uio.ecotrace.shared.exception.IntegracionExternaException si hay error de red, SOAP Fault
     *         o la respuesta no cumple el esquema del WSDL
     */
    ObtenerResultadosResponse obtenerResultados(ObtenerResultadosRequest request);
}
