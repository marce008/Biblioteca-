package edu.uio.biblioteca.soap;

/**
 * Datos de un libro tal como llegan en el XML: todo como texto, para poder decir con precisión
 * qué campo vino mal (por ejemplo, letras en anioPublicacion) en lugar de fallar al leer.
 */
public record LibroSoap(int fila, String isbn, String titulo, String autor, String nacionalidadAutor,
                        String anioPublicacion, String genero, String precioReposicion, String ejemplares) {
}
