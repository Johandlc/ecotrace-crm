package edu.uio.ecotrace.integracion.soap.laboratorio.client;

import edu.uio.ecotrace.integracion.soap.laboratorio.config.LaboratorioSoapProperties;
import edu.uio.ecotrace.integracion.soap.laboratorio.request.ObtenerResultadosRequest;
import edu.uio.ecotrace.integracion.soap.laboratorio.response.LoteLaboratorio;
import edu.uio.ecotrace.integracion.soap.laboratorio.response.MuestraLaboratorio;
import edu.uio.ecotrace.integracion.soap.laboratorio.response.ObtenerResultadosResponse;
import edu.uio.ecotrace.shared.exception.IntegracionExternaException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.xml.transform.dom.DOMSource;
import javax.xml.validation.Schema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/**
 * Cliente SOAP 1.1 (document/literal) del servicio del laboratorio, según src/main/resources/wsdl/laboratorio-resultados.wsdl.
 *
 * Flujo de una llamada:
 *   1. Arma el sobre SOAP con los datos escapados (sin concatenar texto del usuario sin escapar).
 *   2. POST con Content-Type text/xml y la cabecera SOAPAction del WSDL.
 *   3. Lee el XML con un parser endurecido (sin DOCTYPE/entidades: anti-XXE).
 *   4. Si el Body trae soap:Fault, lo traduce a IntegracionExternaException con el código del laboratorio.
 *   5. Valida el contenido contra el XSD del WSDL antes de usarlo (contrato estricto).
 *
 * Usa sólo JAXP del JDK y RestClient de Spring: no hace falta generar clases con JAXB para un contrato pequeño.
 * La URL se resuelve en cada llamada para admitir ${local.server.port} (simulador en pruebas).
 */
@Component
public class LaboratorioSoapClient implements LaboratorioResultadosPort {

    public static final String NS = "urn:ecotrace:sim:laboratorio:v1";
    public static final String SOAP_ACTION = NS + "/ObtenerResultados";
    private static final String WSDL = "wsdl/laboratorio-resultados.wsdl";
    private static final Logger log = LoggerFactory.getLogger(LaboratorioSoapClient.class);

    private final RestClient http;
    private final Environment env;
    private final Schema esquema;

    public LaboratorioSoapClient(LaboratorioSoapProperties props, Environment env) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(props.timeoutMs());
        f.setReadTimeout(props.timeoutMs());
        this.http = RestClient.builder().requestFactory(f).defaultHeader("User-Agent", "EcoTrace-CRM/0.2").build();
        this.env = env;
        try (InputStream wsdl = new ClassPathResource(WSDL).getInputStream()) {
            this.esquema = SoapXml.esquemaDesdeWsdl(wsdl);
        } catch (IOException | SAXException e) {
            throw new IllegalStateException("No se pudo cargar el contrato " + WSDL, e);
        }
    }

    @Override
    public ObtenerResultadosResponse obtenerResultados(ObtenerResultadosRequest r) {
        String peticion = sobre(r);
        String url = env.resolveRequiredPlaceholders(env.getRequiredProperty("ecotrace.soap.laboratorio.url"));
        String respuesta;
        try {
            respuesta = http.post().uri(url)
                    .contentType(new MediaType("text", "xml", StandardCharsets.UTF_8))
                    .header("SOAPAction", "\"" + SOAP_ACTION + "\"")
                    .body(peticion)
                    // SOAP 1.1 devuelve los Fault con HTTP 500: se lee el cuerpo en cualquier estado.
                    .exchange((req, res) -> new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8));
        } catch (RestClientException e) {
            throw new IntegracionExternaException("No se pudo contactar al servicio SOAP del laboratorio: " + e.getMessage(), e);
        }
        try {
            return interpretar(respuesta, peticion);
        } catch (IOException | SAXException | RuntimeException e) {
            if (e instanceof IntegracionExternaException iee) throw iee;
            log.warn("Respuesta SOAP inválida del laboratorio: {}", e.getMessage());
            throw new IntegracionExternaException("Respuesta SOAP inválida del laboratorio: " + e.getMessage(), e);
        }
    }

    /** Sobre SOAP 1.1 de la operación ObtenerResultados (público para pruebas y auditoría). */
    public static String sobre(ObtenerResultadosRequest r) {
        StringBuilder sb = new StringBuilder()
                .append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<soap:Envelope xmlns:soap=\"").append(SoapXml.SOAP11).append("\" xmlns:lab=\"").append(NS).append("\">")
                .append("<soap:Body><lab:ObtenerResultadosRequest>")
                .append("<lab:codigoCliente>").append(SoapXml.escapar(r.codigoCliente())).append("</lab:codigoCliente>")
                .append("<lab:fechaDesde>").append(r.fechaDesde()).append("</lab:fechaDesde>")
                .append("<lab:fechaHasta>").append(r.fechaHasta()).append("</lab:fechaHasta>");
        if (r.puntoMonitoreo() != null && !r.puntoMonitoreo().isBlank()) {
            sb.append("<lab:puntoMonitoreo>").append(SoapXml.escapar(r.puntoMonitoreo())).append("</lab:puntoMonitoreo>");
        }
        return sb.append("</lab:ObtenerResultadosRequest></soap:Body></soap:Envelope>").toString();
    }

    /** Convierte el sobre de respuesta en objetos del dominio, o lanza el Fault como IntegracionExternaException. */
    public ObtenerResultadosResponse interpretar(String xml, String peticion) throws IOException, SAXException {
        Document doc = SoapXml.leer(xml);
        Element contenido = SoapXml.contenidoBody(doc);
        if ("Fault".equals(contenido.getLocalName()) && SoapXml.SOAP11.equals(contenido.getNamespaceURI())) {
            String codigo = SoapXml.textoProfundo(contenido, "codigo");
            String mensaje = SoapXml.textoProfundo(contenido, "mensaje");
            if (mensaje == null) mensaje = SoapXml.texto(contenido, "faultstring");
            throw new IntegracionExternaException("El laboratorio rechazó la consulta" + (codigo != null ? " [" + codigo + "]" : "") + ": " + mensaje);
        }
        if (!"ObtenerResultadosResponse".equals(contenido.getLocalName()) || !NS.equals(contenido.getNamespaceURI())) {
            throw new IntegracionExternaException("Operación SOAP inesperada en la respuesta: " + contenido.getLocalName());
        }
        // Contrato estricto: la respuesta debe cumplir el XSD del WSDL.
        esquema.newValidator().validate(new DOMSource(contenido));

        LoteLaboratorio lote = null;
        List<MuestraLaboratorio> muestras = new ArrayList<>();
        for (Node n = contenido.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (!(n instanceof Element e)) continue;
            if ("lote".equals(e.getLocalName())) {
                lote = new LoteLaboratorio(SoapXml.texto(e, "numeroLote"), OffsetDateTime.parse(SoapXml.texto(e, "fechaEmision")),
                        SoapXml.texto(e, "laboratorio"), SoapXml.texto(e, "acreditacionSAE"), Integer.parseInt(SoapXml.texto(e, "totalMuestras")));
            } else if ("muestra".equals(e.getLocalName())) {
                muestras.add(new MuestraLaboratorio(SoapXml.texto(e, "codigoMuestra"), SoapXml.texto(e, "puntoMonitoreo"),
                        SoapXml.texto(e, "parametro"), SoapXml.texto(e, "valor"), SoapXml.texto(e, "unidad"),
                        SoapXml.texto(e, "fechaMuestreo"), SoapXml.texto(e, "metodo"), SoapXml.texto(e, "cadenaCustodia")));
            }
        }
        return new ObtenerResultadosResponse(lote, muestras, peticion, xml);
    }
}
