package edu.uio.biblioteca.libro.controller;

import edu.uio.biblioteca.comun.Pagina;
import edu.uio.biblioteca.libro.dto.LibroRequest;
import edu.uio.biblioteca.libro.dto.LibroResponse;
import edu.uio.biblioteca.libro.model.Libro;
import edu.uio.biblioteca.libro.service.LibroService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

/**
 * Controller delgado: recibe la petición, delega en el Service y arma la respuesta HTTP.
 * No tiene reglas de negocio ni SQL.
 */
@RestController
@RequestMapping("/api/v1/libros")
public class LibroController {

    private final LibroService libroService;

    public LibroController(LibroService libroService) {
        this.libroService = libroService;
    }

    /** 200 + la página pedida; el total va en la cabecera X-Total-Count. */
    @GetMapping
    public ResponseEntity<List<LibroResponse>> listar(@RequestParam(required = false) String q,
                                                      @RequestParam(required = false) String genero,
                                                      @RequestParam(defaultValue = "0") int pagina,
                                                      @RequestParam(defaultValue = "10") int tamano) {
        Pagina<LibroResponse> p = libroService.listar(q, genero, pagina, tamano);
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(p.total())).body(p.contenido());
    }

    /** 200 o 404. */
    @GetMapping("/{id}")
    public LibroResponse buscar(@PathVariable long id) {
        return libroService.buscarPorId(id);
    }

    /** 201 + cabecera Location con la URL del libro creado; 400 datos inválidos; 409 ISBN repetido. */
    @PostMapping
    public ResponseEntity<LibroResponse> crear(@Valid @RequestBody LibroRequest datos) {
        LibroResponse creado = libroService.crear(datos, Libro.Origen.BIBLIOTECA);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri()).body(creado);
    }

    /** 200 con el libro editado; 400, 404 o 409. PUT es idempotente: repetirlo deja el mismo estado. */
    @PutMapping("/{id}")
    public LibroResponse actualizar(@PathVariable long id, @Valid @RequestBody LibroRequest datos) {
        return libroService.actualizar(id, datos);
    }

    /** 204 sin cuerpo; 404 si no existe; 409 si tiene préstamos. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable long id) {
        libroService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
