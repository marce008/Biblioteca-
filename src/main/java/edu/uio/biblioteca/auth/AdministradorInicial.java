package edu.uio.biblioteca.auth;

import edu.uio.biblioteca.auth.service.AuthService;
import edu.uio.biblioteca.comun.RestriccionesBd;
import edu.uio.biblioteca.validacion.CedulaValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Al arrancar, crea el administrador con ADMIN_USUARIO y ADMIN_CLAVE si aún no existe.
 * Así la clave del administrador vive solo en variables de entorno, nunca en bd.sql ni en Git.
 */
@Component
public class AdministradorInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);

    private final AuthService authService;
    private final String usuario;
    private final String clave;
    private final String cedula;

    public AdministradorInicial(AuthService authService,
                                @Value("${biblioteca.admin.usuario}") String usuario,
                                @Value("${biblioteca.admin.clave}") String clave,
                                @Value("${biblioteca.admin.cedula}") String cedula) {
        this.authService = authService;
        this.usuario = usuario;
        this.clave = clave;
        this.cedula = cedula;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (clave == null || clave.length() < 8) {
            log.warn("ADMIN_CLAVE no está definida (o tiene menos de 8 caracteres): no se creó el administrador.");
            return;
        }
        if (!CedulaValidator.esValida(cedula)) {
            log.warn("ADMIN_CEDULA no es una cédula válida: no se creó el administrador.");
            return;
        }
        try {
            authService.asegurarAdministrador(usuario, clave, cedula);
            log.info("Administrador '{}' listo.", usuario);
        } catch (RuntimeException e) {
            if (RestriccionesBd.faltaEsquema(e)) {
                log.error("La base de datos no tiene las tablas del sistema: ejecuta bd.sql y reinicia el backend.");
            } else {
                log.error("No se pudo crear el administrador inicial.", e);
            }
        }
    }
}
