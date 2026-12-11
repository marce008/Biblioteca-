package edu.uio.biblioteca.autor.service;

import edu.uio.biblioteca.autor.dto.AutorRequest;
import edu.uio.biblioteca.autor.dto.AutorResponse;
import edu.uio.biblioteca.autor.model.Autor;
import edu.uio.biblioteca.autor.repository.AutorRepository;
import edu.uio.biblioteca.comun.ConflictoException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AutorServiceImpl implements AutorService {

    private final AutorRepository autores;

    public AutorServiceImpl(AutorRepository autores) {
        this.autores = autores;
    }

    @Override
    public List<AutorResponse> listar() {
        return autores.listarConTotales();
    }

    @Override
    public AutorResponse crear(AutorRequest datos) {
        String nombre = limpiar(datos.nombre());
        if (autores.buscarPorNombre(nombre).isPresent()) {
            throw new ConflictoException("nombre", "Ya existe un autor con ese nombre.");
        }
        Autor guardado = autores.guardar(new Autor(null, nombre, limpiar(datos.nacionalidad())));
        return new AutorResponse(guardado.id(), guardado.nombre(), guardado.nacionalidad(), 0);
    }

    @Override
    public Autor obtenerOCrear(AutorRequest datos) {
        String nombre = limpiar(datos.nombre());
        return autores.buscarPorNombre(nombre)
                .orElseGet(() -> autores.guardar(new Autor(null, nombre, limpiar(datos.nacionalidad()))));
    }

    /** Quita espacios al inicio, al final y repetidos en medio. */
    private static String limpiar(String texto) {
        return texto.trim().replaceAll("\\s+", " ");
    }
}
