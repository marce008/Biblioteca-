package edu.uio.biblioteca.soap;

import org.springframework.ws.soap.SoapFault;
import org.springframework.ws.soap.SoapFaultDetail;
import org.springframework.ws.soap.server.endpoint.SoapFaultAnnotationExceptionResolver;

import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamSource;
import java.io.StringReader;
import java.util.Map;

/**
 * Igual que el resolver de @SoapFault de Spring-WS, pero añade al Fault un &lt;detail&gt; con
 * &lt;erroresValidacion&gt;: un &lt;error&gt; por campo, para que el sistema externo sepa qué corregir.
 */
public class FaultConDetalleResolver extends SoapFaultAnnotationExceptionResolver {

    @Override
    protected void customizeFault(Object endpoint, Exception ex, SoapFault fault) {
        if (!(ex instanceof SolicitudSoapInvalidaException invalida) || invalida.getErrores().isEmpty()) {
            return;
        }
        StringBuilder xml = new StringBuilder("<rn:erroresValidacion xmlns:rn=\"" + SoapConfig.NAMESPACE + "\">");
        for (Map.Entry<String, String> e : invalida.getErrores().entrySet()) {
            xml.append("<rn:error><rn:campo>").append(escapar(e.getKey())).append("</rn:campo>")
                    .append("<rn:mensaje>").append(escapar(e.getValue())).append("</rn:mensaje></rn:error>");
        }
        xml.append("</rn:erroresValidacion>");

        SoapFaultDetail detalle = fault.addFaultDetail();
        try {
            TransformerFactory.newInstance().newTransformer()
                    .transform(new StreamSource(new StringReader(xml.toString())), detalle.getResult());
        } catch (TransformerException e) {
            throw new IllegalStateException("No se pudo escribir el detalle del SOAP Fault", e);
        }
    }

    private static String escapar(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
