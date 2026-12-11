package edu.uio.biblioteca.lector.service;

import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.RecursoNoEncontradoException;
import edu.uio.biblioteca.lector.dto.LectorRequest;
import edu.uio.biblioteca.lector.dto.LectorResponse;
import edu.uio.biblioteca.lector.model.Lector;
import edu.uio.biblioteca.lector.repository.LectorRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class LectorServiceImpl implements LectorService {

    private final LectorRepository lectores;

    public LectorServiceImpl(LectorRepository lectores) {
        this.lectores = lectores;
    }

    @Override
    public List<LectorResponse> listar(String texto) {
        return lectores.listar(texto == null || texto.isBlank() ? null : texto.trim());
    }

    @Override
    public LectorResponse buscarPorId(long id) {
        return lectores.buscarPorId(id).map(l -> LectorResponse.de(l, 0))
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un lector con id " + id + "."));
    }

    @Override
    public LectorResponse crear(LectorRequest datos) {
        String cedula = datos.cedula().trim();
        String correo = datos.correo().trim().toLowerCase(Locale.ROOT);
        if (lectores.existeCedula(cedula)) {
            throw new ConflictoException("cedula", "Ya existe un lector con esa cédula.");
        }
        if (lectores.existeCorreo(correo)) {
            throw new ConflictoException("correo", "Ya existe un lector con ese correo.");
        }
        String telefono = datos.telefono() == null || datos.telefono().isBlank() ? null : datos.telefono().trim();
        Lector guardado = lectores.insertar(new Lector(null, cedula, datos.nombre().trim(), datos.apellido().trim(),
                correo, telefono, null));
        return LectorResponse.de(guardado, 0);
    }
}
