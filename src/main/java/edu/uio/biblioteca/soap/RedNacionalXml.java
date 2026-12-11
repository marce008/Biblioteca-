package edu.uio.biblioteca.soap;

import edu.uio.biblioteca.libro.dto.LibroResponse;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import static edu.uio.biblioteca.soap.SoapConfig.NAMESPACE;

/** Convierte entre el XML del contrato (red-nacional.xsd) y los objetos Java, con DOM. */
final class RedNacionalXml {

    private RedNacionalXml() {
    }

    // ---------------------------------------------------------------- lectura

    static String texto(Element padre, String nombre) {
        Element e = hijo(padre, nombre);
        return e == null ? null : e.getTextContent();
    }

    static Element hijo(Element padre, String nombre) {
        List<Element> lista = hijos(padre, nombre);
        return lista.isEmpty() ? null : lista.get(0);
    }

    static List<Element> hijos(Element padre, String nombre) {
        List<Element> lista = new ArrayList<>();
        for (Node n = padre.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && nombre.equals(e.getLocalName())) {
                lista.add(e);
            }
        }
        return lista;
    }

    static LibroSoap leerLibro(Element e, int filaPorDefecto) {
        int fila = filaPorDefecto;
        String textoFila = texto(e, "fila");
        if (textoFila != null && !textoFila.isBlank()) {
            try {
                fila = Integer.parseInt(textoFila.trim());
            } catch (NumberFormatException ignorado) {
                // Se usa la posición en la lista.
            }
        }
        return new LibroSoap(fila, texto(e, "isbn"), texto(e, "titulo"), texto(e, "autor"),
                texto(e, "nacionalidadAutor"), texto(e, "anioPublicacion"), texto(e, "genero"),
                texto(e, "precioReposicion"), texto(e, "ejemplares"));
    }

    // ---------------------------------------------------------------- escritura

    static Element respuesta(String nombre) {
        Document doc = nuevoDocumento();
        Element raiz = doc.createElementNS(NAMESPACE, "rn:" + nombre);
        doc.appendChild(raiz);
        return raiz;
    }

    static Element agregar(Element padre, String nombre, String valor) {
        Element hijo = padre.getOwnerDocument().createElementNS(NAMESPACE, "rn:" + nombre);
        if (valor != null) {
            hijo.setTextContent(valor);
        }
        padre.appendChild(hijo);
        return hijo;
    }

    /** &lt;libro&gt; con los datos reales (tipo datosLibro del XSD). */
    static void agregarLibro(Element padre, LibroResponse l) {
        Element e = agregar(padre, "libro", null);
        agregar(e, "id", String.valueOf(l.id()));
        agregar(e, "isbn", l.isbn());
        agregar(e, "titulo", l.titulo());
        agregar(e, "autor", l.autorNombre());
        agregar(e, "anioPublicacion", String.valueOf(l.anioPublicacion()));
        agregar(e, "genero", l.genero());
        agregar(e, "precioReposicion", l.precioReposicion().setScale(2, RoundingMode.HALF_UP).toPlainString());
        agregar(e, "ejemplaresTotal", String.valueOf(l.ejemplaresTotal()));
        agregar(e, "ejemplaresDisponibles", String.valueOf(l.ejemplaresDisponibles()));
        agregar(e, "disponible", String.valueOf(l.ejemplaresDisponibles() > 0));
        agregar(e, "origen", l.origen());
        agregar(e, "fechaRegistro", l.creadoEn().withNano(0).toString());
    }

    static String decimal(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static Document nuevoDocumento() {
        try {
            DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
            fabrica.setNamespaceAware(true);
            return fabrica.newDocumentBuilder().newDocument();
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("No se pudo crear el documento XML", e);
        }
    }
}
