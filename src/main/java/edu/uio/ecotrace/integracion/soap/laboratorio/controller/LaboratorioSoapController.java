package edu.uio.ecotrace.integracion.soap.laboratorio.controller;

import edu.uio.ecotrace.integracion.soap.laboratorio.dto.SincronizacionLaboratorioDto;
import edu.uio.ecotrace.integracion.soap.laboratorio.dto.SincronizarLaboratorioRequest;
import edu.uio.ecotrace.integracion.soap.laboratorio.service.IntegracionLaboratorioService;
import edu.uio.ecotrace.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST interna que dispara la incorporación SOAP del laboratorio (requiere rol ADMIN o ANALISTA).
 *   POST /api/v1/integracion/externa/laboratorio/sincronizar  {desde, hasta, puntoId?}
 *     200 lote integrado · 422 rango demasiado grande · 502 SOAP Fault o laboratorio no disponible
 *
 * SOLID (S/D): traduce HTTP ⇄ servicio; no conoce el sobre SOAP ni el WSDL.
 */
@Tag(name = "Integración — laboratorio (SOAP)")
@RestController
@RequestMapping("/api/v1/integracion/externa/laboratorio")
public class LaboratorioSoapController {

    private final IntegracionLaboratorioService service;

    public LaboratorioSoapController(IntegracionLaboratorioService service) {
        this.service = service;
    }

    @Operation(summary = "Consulta resultados de laboratorio por SOAP y los integra al núcleo")
    @PostMapping("/sincronizar")
    public ApiResponse<SincronizacionLaboratorioDto> sincronizar(@RequestBody(required = false) SincronizarLaboratorioRequest r) {
        SincronizarLaboratorioRequest p = r == null ? new SincronizarLaboratorioRequest(null, null, null) : r;
        SincronizacionLaboratorioDto res = service.sincronizar(p.desde(), p.hasta(), p.puntoId());
        String msg = res.ingesta() == null ? "El laboratorio no reportó muestras en ese rango"
                : "Lote %s: %d nuevos · %d ya existían · %d rechazados".formatted(res.numeroLote(), res.ingesta().accepted(), res.ingesta().duplicates(), res.ingesta().rejected());
        return ApiResponse.ok(msg, res);
    }
}
