package edu.uio.biblioteca.soap;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Entrada inválida desde el sistema externo. Se convierte en un SOAP Fault de tipo Client
 * (la culpa es de quien llama) con un detalle por campo.
 */
@SoapFault(faultCode = FaultCode.CLIENT)
public class SolicitudSoapInvalidaException extends RuntimeException {

    private final Map<String, String> errores;

    public SolicitudSoapInvalidaException(String mensaje, Map<String, String> errores) {
        super(mensaje);
        this.errores = errores == null ? Map.of() : new LinkedHashMap<>(errores);
    }

    public SolicitudSoapInvalidaException(String mensaje) {
        this(mensaje, null);
    }

    public Map<String, String> getErrores() {
        return errores;
    }
}
