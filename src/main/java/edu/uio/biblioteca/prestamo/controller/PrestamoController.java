package edu.uio.biblioteca.prestamo.controller;

import edu.uio.biblioteca.prestamo.dto.PrestamoRequest;
import edu.uio.biblioteca.prestamo.dto.PrestamoResponse;
import edu.uio.biblioteca.prestamo.service.PrestamoService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/prestamos")
public class PrestamoController {

    private final PrestamoService prestamoService;

    public PrestamoController(PrestamoService prestamoService) {
        this.prestamoService = prestamoService;
    }

    @GetMapping
    public List<PrestamoResponse> listar(@RequestParam(required = false) String estado) {
        return prestamoService.listar(estado);
    }

    @GetMapping("/{id}")
    public PrestamoResponse buscar(@PathVariable long id) {
        return prestamoService.buscarPorId(id);
    }

    /** Operación transaccional: todo o nada. 201 + Location; 400 datos; 409 sin ejemplares o tope de préstamos. */
    @PostMapping
    public ResponseEntity<PrestamoResponse> registrar(@Valid @RequestBody PrestamoRequest datos) {
        PrestamoResponse creado = prestamoService.registrar(datos);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri()).body(creado);
    }

    /** Devuelve los libros (repone ejemplares y calcula la multa). No es idempotente: la segunda vez da 409. */
    @PostMapping("/{id}/devolucion")
    public PrestamoResponse devolver(@PathVariable long id) {
        return prestamoService.registrarDevolucion(id);
    }
}
