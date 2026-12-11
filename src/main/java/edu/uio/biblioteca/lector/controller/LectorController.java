package edu.uio.biblioteca.lector.controller;

import edu.uio.biblioteca.lector.dto.LectorRequest;
import edu.uio.biblioteca.lector.dto.LectorResponse;
import edu.uio.biblioteca.lector.service.LectorService;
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
@RequestMapping("/api/v1/lectores")
public class LectorController {

    private final LectorService lectorService;

    public LectorController(LectorService lectorService) {
        this.lectorService = lectorService;
    }

    @GetMapping
    public List<LectorResponse> listar(@RequestParam(required = false) String q) {
        return lectorService.listar(q);
    }

    @GetMapping("/{id}")
    public LectorResponse buscar(@PathVariable long id) {
        return lectorService.buscarPorId(id);
    }

    @PostMapping
    public ResponseEntity<LectorResponse> crear(@Valid @RequestBody LectorRequest datos) {
        LectorResponse creado = lectorService.crear(datos);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri()).body(creado);
    }
}
