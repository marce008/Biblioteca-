package edu.uio.biblioteca.auth.controller;

import edu.uio.biblioteca.auth.dto.UsuarioRequest;
import edu.uio.biblioteca.auth.dto.UsuarioResponse;
import edu.uio.biblioteca.auth.service.UsuarioService;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

/** Registro de usuarios del personal. Solo para administradores (403 para los demás). */
@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    public List<UsuarioResponse> listar(@RequestAttribute(UsuarioAutenticado.ATRIBUTO) UsuarioAutenticado quien) {
        return usuarioService.listar(quien);
    }

    @PostMapping
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody UsuarioRequest datos,
                                                     @RequestAttribute(UsuarioAutenticado.ATRIBUTO) UsuarioAutenticado quien) {
        UsuarioResponse creado = usuarioService.registrar(datos, quien);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri()).body(creado);
    }

    public record CambioActivo(@NotNull(message = "Indica si la cuenta queda activa.") Boolean activo) {
    }

    @PatchMapping("/{id}/activo")
    public UsuarioResponse cambiarActivo(@PathVariable long id, @Valid @RequestBody CambioActivo cambio,
                                         @RequestAttribute(UsuarioAutenticado.ATRIBUTO) UsuarioAutenticado quien) {
        return usuarioService.cambiarActivo(id, cambio.activo(), quien);
    }
}
