package edu.uio.biblioteca.lector.dto;

import edu.uio.biblioteca.lector.model.Lector;

import java.time.LocalDate;

public record LectorResponse(Long id, String cedula, String nombre, String apellido, String correo, String telefono,
                             LocalDate fechaRegistro, int prestamosActivos) {

    public static LectorResponse de(Lector l, int prestamosActivos) {
        return new LectorResponse(l.id(), l.cedula(), l.nombre(), l.apellido(), l.correo(), l.telefono(),
                l.fechaRegistro(), prestamosActivos);
    }
}
