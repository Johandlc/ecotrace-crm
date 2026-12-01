package edu.uio.ecotrace.integracion.soap.laboratorio.service;

import edu.uio.ecotrace.integracion.ingesta.dto.RegistroEntradaDto;
import edu.uio.ecotrace.integracion.ingesta.dto.ResultadoIngestaDto;
import edu.uio.ecotrace.integracion.ingesta.dto.SolicitudIngestaDto;
import edu.uio.ecotrace.integracion.ingesta.service.IngestaService;
import edu.uio.ecotrace.integracion.soap.laboratorio.client.LaboratorioResultadosPort;
import edu.uio.ecotrace.integracion.soap.laboratorio.config.LaboratorioSoapProperties;
import edu.uio.ecotrace.integracion.soap.laboratorio.dto.SincronizacionLaboratorioDto;
import edu.uio.ecotrace.integracion.soap.laboratorio.request.ObtenerResultadosRequest;
import edu.uio.ecotrace.integracion.soap.laboratorio.response.ObtenerResultadosResponse;
import edu.uio.ecotrace.shared.exception.BusinessException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Implementación: consulta el laboratorio por SOAP y entrega las muestras a IngestaService como un lote
 * de canal "laboratorio". Así los datos del tercero pasan por la MISMA normalización (alias pH/DBO5/SST,
 * unidades, fechas con zona horaria) y validación (punto existente, valores negativos, duplicados) que
 * cualquier otra fuente, y las excedencias abren hallazgos automáticamente.
 */
@Service
public class IntegracionLaboratorioServiceImpl implements IntegracionLaboratorioService {

    private static final int MAX_XML = 6000;

    private final LaboratorioResultadosPort laboratorio;
    private final IngestaService ingesta;
    private final LaboratorioSoapProperties props;

    public IntegracionLaboratorioServiceImpl(LaboratorioResultadosPort laboratorio, IngestaService ingesta, LaboratorioSoapProperties props) {
        this.laboratorio = laboratorio;
        this.ingesta = ingesta;
        this.props = props;
    }

    @Override
    public SincronizacionLaboratorioDto sincronizar(LocalDate desde, LocalDate hasta, String puntoId) {
        LocalDate h = hasta != null ? hasta : LocalDate.now();
        LocalDate d = desde != null ? desde : h.minusDays(30);
        // El rango invertido se deja pasar a propósito: el laboratorio responde con un SOAP Fault (RANGO_INVALIDO).
        if (Math.abs(ChronoUnit.DAYS.between(d, h)) > MAX_DIAS) throw new BusinessException("Consulta como máximo " + MAX_DIAS + " días por llamada");

        ObtenerResultadosResponse r = laboratorio.obtenerResultados(new ObtenerResultadosRequest(props.codigoCliente(), d, h, puntoId));
        List<RegistroEntradaDto> registros = r.muestras().stream()
                .map(m -> new RegistroEntradaDto(m.puntoMonitoreo(), m.parametro(), m.valor(), m.unidad(), m.fechaMuestreo()))
                .toList();

        ResultadoIngestaDto resultado = registros.isEmpty() ? null
                : ingesta.procesar(new SolicitudIngestaDto("externa", "laboratorio", "Laboratorio SOAP · lote " + r.lote().numeroLote(), registros));
        return new SincronizacionLaboratorioDto(r.lote().numeroLote(), r.lote().laboratorio(), r.lote().acreditacionSAE(),
                r.lote().fechaEmision().toInstant().toEpochMilli(), r.lote().totalMuestras(), resultado,
                recortar(r.peticionXml()), recortar(r.respuestaXml()));
    }

    private static String recortar(String xml) {
        return xml.length() <= MAX_XML ? xml : xml.substring(0, MAX_XML) + "\n<!-- … " + (xml.length() - MAX_XML) + " caracteres más -->";
    }
}
