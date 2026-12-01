package edu.uio.ecotrace.integracion.soap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.uio.ecotrace.integracion.ingesta.dto.RegistroEntradaDto;
import edu.uio.ecotrace.integracion.ingesta.dto.ResultadoIngestaDto;
import edu.uio.ecotrace.integracion.ingesta.dto.SolicitudIngestaDto;
import edu.uio.ecotrace.integracion.ingesta.service.IngestaService;
import edu.uio.ecotrace.integracion.soap.laboratorio.client.LaboratorioSoapClient;
import edu.uio.ecotrace.integracion.soap.laboratorio.request.ObtenerResultadosRequest;
import edu.uio.ecotrace.integracion.soap.laboratorio.response.ObtenerResultadosResponse;
import edu.uio.ecotrace.shared.exception.IntegracionExternaException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.xml.sax.SAXException;

/**
 * Incorporación de datos de un tercero vía SOAP, de extremo a extremo y sin red:
 * sobre armado por el cliente → laboratorio simulado (MockMvc) → intérprete del cliente (Fault, XSD, XXE)
 * → capa de integración (normalización, validación, duplicados) → núcleo en PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LaboratorioSoapTest {

    private static final MediaType XML = new MediaType("text", "xml", StandardCharsets.UTF_8);

    @Autowired MockMvc mvc;
    @Autowired LaboratorioSoapClient cliente;
    @Autowired IngestaService ingesta;

    /** Envía el sobre al laboratorio simulado y devuelve el XML de respuesta (200 o 500 con Fault). */
    private String intercambiar(String sobre) throws Exception {
        return mvc.perform(post("/simulador/laboratorio/ws").contentType(XML)
                        .header("SOAPAction", "\"" + LaboratorioSoapClient.SOAP_ACTION + "\"").content(sobre))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void elSimuladorPublicaElWsdl() throws Exception {
        String wsdl = mvc.perform(get("/simulador/laboratorio/ws").param("wsdl", "")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(wsdl).contains("LaboratorioResultadosService").contains("soapAction=\"urn:ecotrace:sim:laboratorio:v1/ObtenerResultados\"");
    }

    @Test
    void resultadosDelLaboratorioEntranAlNucleoYSonIdempotentes() throws Exception {
        String sobre = LaboratorioSoapClient.sobre(new ObtenerResultadosRequest("ECOTRACE-DMQ", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null));
        ObtenerResultadosResponse r = cliente.interpretar(intercambiar(sobre), sobre);

        // 2 puntos de agua × 5 semanas (1, 8, 15, 22, 29 nov) × 3 parámetros + 1 muestra de un punto no registrado
        assertThat(r.lote().totalMuestras()).isEqualTo(31);
        assertThat(r.muestras()).hasSize(31);
        assertThat(r.muestras()).extracting(m -> m.parametro()).contains("pH", "DBO5", "SST");

        List<RegistroEntradaDto> registros = r.muestras().stream()
                .map(m -> new RegistroEntradaDto(m.puntoMonitoreo(), m.parametro(), m.valor(), m.unidad(), m.fechaMuestreo())).toList();
        ResultadoIngestaDto primera = ingesta.procesar(new SolicitudIngestaDto("externa", "laboratorio", "Laboratorio SOAP · test", registros));
        assertThat(primera.accepted()).isEqualTo(30);
        assertThat(primera.rejected()).isEqualTo(1);
        assertThat(primera.errors()).singleElement().satisfies(e -> assertThat(e.reason()).contains("P-RIO-07"));

        ResultadoIngestaDto segunda = ingesta.procesar(new SolicitudIngestaDto("externa", "laboratorio", "Laboratorio SOAP · test", registros));
        assertThat(segunda.accepted()).isZero();
        assertThat(segunda.duplicates()).isEqualTo(30);
    }

    @Test
    void unSoapFaultSeTraduceAUnErrorClaro() throws Exception {
        String sobre = LaboratorioSoapClient.sobre(new ObtenerResultadosRequest("ECOTRACE-DMQ", LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1), null));
        String respuesta = intercambiar(sobre);
        assertThat(respuesta).contains("soap:Fault");
        assertThatThrownBy(() -> cliente.interpretar(respuesta, sobre))
                .isInstanceOf(IntegracionExternaException.class).hasMessageContaining("RANGO_INVALIDO");
    }

    @Test
    void rechazaRespuestasQueNoCumplenElContratoOTraenXxe() {
        String fueraDeContrato = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
                + "<ObtenerResultadosResponse xmlns=\"" + LaboratorioSoapClient.NS + "\"><lote><numeroLote>X</numeroLote></lote></ObtenerResultadosResponse>"
                + "</soap:Body></soap:Envelope>";
        assertThatThrownBy(() -> cliente.interpretar(fueraDeContrato, "")).isInstanceOf(SAXException.class);

        String xxe = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
                + "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>&e;</soap:Body></soap:Envelope>";
        assertThatThrownBy(() -> cliente.interpretar(xxe, "")).isInstanceOf(SAXException.class).hasMessageContaining("DOCTYPE");
    }

    @Test
    void elSimuladorRechazaPeticionesFueraDeContrato() throws Exception {
        String malo = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
                + "<ObtenerResultadosRequest xmlns=\"" + LaboratorioSoapClient.NS + "\"><fechaDesde>ayer</fechaDesde></ObtenerResultadosRequest></soap:Body></soap:Envelope>";
        assertThat(intercambiar(malo)).contains("PETICION_INVALIDA");
    }

    @Test
    @WithMockUser(roles = "ANALISTA")
    void laApiInternaLimitaElRangoConsultado() throws Exception {
        mvc.perform(post("/api/v1/integracion/externa/laboratorio/sincronizar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"desde\":\"2026-01-01\",\"hasta\":\"2026-12-01\"}"))
                .andExpect(status().isUnprocessableEntity());
    }
}
