package edu.uio.biblioteca.soap;

import edu.uio.biblioteca.libro.dto.LibroResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.w3c.dom.Element;

import java.util.ArrayList;
import java.util.List;

import static edu.uio.biblioteca.soap.SoapConfig.NAMESPACE;

/**
 * Endpoint SOAP (equivale al controller de REST): cada método atiende una operación del WSDL.
 * Spring-WS elige el método por el elemento raíz del Body (@PayloadRoot).
 */
@Endpoint
public class RedNacionalEndpoint {

    private final RegistroRedNacional registro;
    private final int maxFilas;

    public RedNacionalEndpoint(RegistroRedNacional registro, @Value("${biblioteca.soap.max-filas:500}") int maxFilas) {
        this.registro = registro;
        this.maxFilas = maxFilas;
    }

    /** Operación consultarLibro: ISBN → datos reales del libro, o SOAP Fault si no existe o es inválido. */
    @PayloadRoot(namespace = NAMESPACE, localPart = "consultarLibroRequest")
    @ResponsePayload
    public Element consultarLibro(@RequestPayload Element solicitud) {
        LibroResponse libro = registro.consultar(RedNacionalXml.texto(solicitud, "isbn"));
        Element respuesta = RedNacionalXml.respuesta("consultarLibroResponse");
        RedNacionalXml.agregarLibro(respuesta, libro);
        return respuesta;
    }

    /** Operación registrarLibro: crea el libro (origen RED_NACIONAL), o SOAP Fault con los errores por campo. */
    @PayloadRoot(namespace = NAMESPACE, localPart = "registrarLibroRequest")
    @ResponsePayload
    public Element registrarLibro(@RequestPayload Element solicitud) {
        Element libro = RedNacionalXml.hijo(solicitud, "libro");
        if (libro == null) {
            throw new SolicitudSoapInvalidaException("Falta el elemento <libro>.");
        }
        LibroResponse creado = registro.registrar(RedNacionalXml.leerLibro(libro, 1));
        Element respuesta = RedNacionalXml.respuesta("registrarLibroResponse");
        RedNacionalXml.agregar(respuesta, "mensaje", "Libro registrado en la Biblioteca con id " + creado.id() + ".");
        RedNacionalXml.agregarLibro(respuesta, creado);
        return respuesta;
    }

    /** Operación cargarLibros: carga masiva desde un CSV, con el resultado de cada fila y el tiempo del servidor. */
    @PayloadRoot(namespace = NAMESPACE, localPart = "cargarLibrosRequest")
    @ResponsePayload
    public Element cargarLibros(@RequestPayload Element solicitud) {
        List<Element> elementos = RedNacionalXml.hijos(solicitud, "libro");
        if (elementos.isEmpty()) {
            throw new SolicitudSoapInvalidaException("La solicitud no trae ningún <libro>.");
        }
        if (elementos.size() > maxFilas) {
            throw new SolicitudSoapInvalidaException(
                    "Cada solicitud admite como máximo " + maxFilas + " libros; llegaron " + elementos.size() + ".");
        }
        List<LibroSoap> filas = new ArrayList<>(elementos.size());
        for (int i = 0; i < elementos.size(); i++) {
            filas.add(RedNacionalXml.leerLibro(elementos.get(i), i + 1));
        }
        RegistroRedNacional.ResultadoCarga resultado = registro.cargar(filas);

        Element respuesta = RedNacionalXml.respuesta("cargarLibrosResponse");
        RedNacionalXml.agregar(respuesta, "procesados", String.valueOf(resultado.resultados().size()));
        RedNacionalXml.agregar(respuesta, "correctos", String.valueOf(resultado.correctos()));
        RedNacionalXml.agregar(respuesta, "errores", String.valueOf(resultado.resultados().size() - resultado.correctos()));
        RedNacionalXml.agregar(respuesta, "tiempoServidorMs", RedNacionalXml.decimal(resultado.tiempoServidorMs()));
        for (RegistroRedNacional.ResultadoFila fila : resultado.resultados()) {
            Element item = RedNacionalXml.agregar(respuesta, "resultado", null);
            RedNacionalXml.agregar(item, "fila", String.valueOf(fila.fila()));
            RedNacionalXml.agregar(item, "estado", fila.correcto() ? "OK" : "ERROR");
            if (fila.id() != null) {
                RedNacionalXml.agregar(item, "id", String.valueOf(fila.id()));
            }
            if (fila.mensaje() != null) {
                RedNacionalXml.agregar(item, "mensaje", fila.mensaje());
            }
        }
        return respuesta;
    }
}
