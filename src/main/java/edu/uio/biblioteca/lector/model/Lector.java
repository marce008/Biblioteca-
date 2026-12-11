package edu.uio.biblioteca.lector.model;

import java.time.LocalDate;

public record Lector(Long id, String cedula, String nombre, String apellido, String correo, String telefono,
                     LocalDate fechaRegistro) {
}
