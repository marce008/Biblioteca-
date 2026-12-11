package edu.uio.biblioteca.comun;

import java.util.List;

/** Una página de resultados y el total de registros (va en la cabecera X-Total-Count). */
public record Pagina<T>(List<T> contenido, long total) {
}
