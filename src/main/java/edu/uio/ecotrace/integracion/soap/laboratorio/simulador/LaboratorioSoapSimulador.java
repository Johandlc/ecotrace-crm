package edu.uio.ecotrace.integracion.soap.laboratorio.simulador;

import edu.uio.ecotrace.integracion.soap.laboratorio.client.LaboratorioSoapClient;
import edu.uio.ecotrace.integracion.soap.laboratorio.client.SoapXml;
import edu.uio.ecotrace.puntomonitoreo.model.PuntoMonitoreo;
import edu.uio.ecotrace.puntomonitoreo.repository.PuntoMonitoreoRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Random;
import javax.xml.transform.dom.DOMSource;
import javax.xml.validation.Schema;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Element;

/**
 * TERCERO SIMULADO: servicio SOAP del "Laboratorio Ambiental Andino" (ficticio) para desarrollo y pruebas.
 *
 * Sólo existe con ecotrace.soap.laboratorio.simulador=true (perfiles dev y test). En producción
 * ecotrace.soap.laboratorio.url apunta al endpoint real del proveedor y esta clase no se registra.
 *
 *   GET  /simulador/laboratorio/ws?wsdl  → el WSDL (con la dirección del servidor actual)
 *   POST /simulador/laboratorio/ws       → ObtenerResultados (SOAP 1.1), o soap:Fault
 *
 * Genera resultados deterministas (misma consulta ⇒ mismos datos) para los puntos de agua del núcleo:
 * muestras semanales de pH, DBO₅ y SST, algunas fuera de norma, y una muestra de un punto que EcoTrace no
 * tiene registrado, para que se vea cómo la capa de integración la rechaza.
 */
@RestController
@RequestMapping("/simulador/laboratorio/ws")
@ConditionalOnProperty(name = "ecotrace.soap.laboratorio.simulador", havingValue = "true")
public class LaboratorioSoapSimulador {

    private static final String NS = LaboratorioSoapClient.NS;
    private static final MediaType XML = new MediaType("text", "xml", StandardCharsets.UTF_8);
    private static final ZoneOffset QUITO = ZoneOffset.ofHours(-5);

    private final PuntoMonitoreoRepository puntos;
    private final String wsdl;
    private final Schema esquema;

    public LaboratorioSoapSimulador(PuntoMonitoreoRepository puntos) throws Exception {
        this.puntos = puntos;
        try (InputStream in = new ClassPathResource("wsdl/laboratorio-resultados.wsdl").getInputStream()) {
            this.wsdl = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (InputStream in = new ClassPathResource("wsdl/laboratorio-resultados.wsdl").getInputStream()) {
            this.esquema = SoapXml.esquemaDesdeWsdl(in);
        }
    }

    @GetMapping
    public ResponseEntity<String> wsdl(HttpServletRequest request) {
        String direccion = request.getRequestURL().toString();
        return ResponseEntity.ok().contentType(XML).body(wsdl.replace("http://localhost:8080/simulador/laboratorio/ws", direccion));
    }

    @PostMapping(consumes = {"text/xml", "application/soap+xml", "application/xml"})
    public ResponseEntity<String> obtenerResultados(@RequestBody String sobre) {
        Element req;
        try {
            req = SoapXml.contenidoBody(SoapXml.leer(sobre));
            // Un proveedor serio valida la petición contra su propio contrato.
            esquema.newValidator().validate(new DOMSource(req));
        } catch (IOException | org.xml.sax.SAXException | IllegalArgumentException e) {
            return fault("soap:Client", "PETICION_INVALIDA", "La petición no cumple el contrato: " + e.getMessage());
        }
        if (!"ObtenerResultadosRequest".equals(req.getLocalName())) {
            return fault("soap:Client", "OPERACION_DESCONOCIDA", "Operación no soportada: " + req.getLocalName());
        }
        LocalDate desde, hasta;
        try {
            desde = LocalDate.parse(SoapXml.texto(req, "fechaDesde"));
            hasta = LocalDate.parse(SoapXml.texto(req, "fechaHasta"));
        } catch (DateTimeParseException e) {
            return fault("soap:Client", "FECHA_INVALIDA", "Fechas en formato AAAA-MM-DD");
        }
        if (desde.isAfter(hasta)) return fault("soap:Client", "RANGO_INVALIDO", "fechaDesde es posterior a fechaHasta");
        String filtro = SoapXml.texto(req, "puntoMonitoreo");

        List<String> puntosAgua = puntos.findByMedio("agua").stream().map(PuntoMonitoreo::getId)
                .filter(id -> filtro == null || filtro.equalsIgnoreCase(id)).sorted().toList();
        String lote = "LAA-" + hasta.format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + String.format("%04d", Math.abs((desde + "|" + filtro).hashCode()) % 10000);
        StringBuilder muestras = new StringBuilder();
        int n = 0;
        for (String punto : puntosAgua) {
            for (LocalDate dia = desde; !dia.isAfter(hasta); dia = dia.plusDays(7)) {
                Random rnd = new Random((punto + dia).hashCode());
                n = muestra(muestras, lote, n, punto, dia, "pH", "%.2f".formatted(6.6 + rnd.nextDouble() * (rnd.nextInt(10) == 0 ? 2.3 : 1.6)), "", "SM 4500-H+ B");
                n = muestra(muestras, lote, n, punto, dia, "DBO5", "%.1f".formatted(12 + rnd.nextDouble() * 26), "mg/L", "SM 5210 B");
                n = muestra(muestras, lote, n, punto, dia, "SST", "%.1f".formatted(18 + rnd.nextDouble() * 40), "mg/L", "SM 2540 D");
            }
        }
        // Muestra de un punto que EcoTrace no tiene registrado: la capa de integración debe rechazarla.
        if (filtro == null && n > 0) n = muestra(muestras, lote, n, "P-RIO-07", hasta, "pH", "7.05", "", "SM 4500-H+ B");

        String cuerpo = "<ObtenerResultadosResponse xmlns=\"" + NS + "\"><lote>"
                + "<numeroLote>" + lote + "</numeroLote>"
                + "<fechaEmision>" + OffsetDateTime.now(QUITO).withNano(0) + "</fechaEmision>"
                + "<laboratorio>Laboratorio Ambiental Andino (simulado)</laboratorio>"
                + "<acreditacionSAE>SAE LEN 00-000 (ficticia)</acreditacionSAE>"
                + "<totalMuestras>" + n + "</totalMuestras></lote>" + muestras + "</ObtenerResultadosResponse>";
        return ResponseEntity.ok().contentType(XML).body(sobre(cuerpo));
    }

    private static int muestra(StringBuilder sb, String lote, int n, String punto, LocalDate dia, String parametro, String valor, String unidad, String metodo) {
        sb.append("<muestra>")
                .append("<codigoMuestra>").append(lote).append("-M").append(String.format("%03d", n + 1)).append("</codigoMuestra>")
                .append("<puntoMonitoreo>").append(SoapXml.escapar(punto)).append("</puntoMonitoreo>")
                .append("<parametro>").append(parametro).append("</parametro>")
                .append("<valor>").append(valor.replace(',', '.')).append("</valor>")
                .append("<unidad>").append(unidad).append("</unidad>")
                .append("<fechaMuestreo>").append(dia.atTime(9, 30, 0).atOffset(QUITO).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)).append("</fechaMuestreo>")
                .append("<metodo>").append(metodo).append("</metodo>")
                .append("<cadenaCustodia>CC-").append(lote).append("-").append(n + 1).append("</cadenaCustodia>")
                .append("</muestra>");
        return n + 1;
    }

    private static String sobre(String cuerpo) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><soap:Envelope xmlns:soap=\"" + SoapXml.SOAP11 + "\"><soap:Body>" + cuerpo + "</soap:Body></soap:Envelope>";
    }

    /** SOAP 1.1: los Fault se responden con HTTP 500 y el detalle tipado del WSDL. */
    private static ResponseEntity<String> fault(String faultcode, String codigo, String mensaje) {
        String m = SoapXml.escapar(mensaje);
        String cuerpo = "<soap:Fault><faultcode>" + faultcode + "</faultcode><faultstring xml:lang=\"es\">" + m + "</faultstring>"
                + "<detail><ErrorLaboratorio xmlns=\"" + NS + "\"><codigo>" + codigo + "</codigo><mensaje>" + m + "</mensaje></ErrorLaboratorio></detail></soap:Fault>";
        return ResponseEntity.internalServerError().contentType(XML).body(sobre(cuerpo));
    }
}
