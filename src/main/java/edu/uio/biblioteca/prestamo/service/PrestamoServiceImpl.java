package edu.uio.biblioteca.prestamo.service;

import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.RecursoNoEncontradoException;
import edu.uio.biblioteca.comun.ValidacionException;
import edu.uio.biblioteca.lector.repository.LectorRepository;
import edu.uio.biblioteca.prestamo.dto.PrestamoRequest;
import edu.uio.biblioteca.prestamo.dto.PrestamoResponse;
import edu.uio.biblioteca.prestamo.repository.PrestamoRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class PrestamoServiceImpl implements PrestamoService {

    static final int PLAZO_MAXIMO_DIAS = 30;
    static final int PRESTAMOS_ACTIVOS_MAXIMOS = 3;
    static final BigDecimal MULTA_POR_DIA = new BigDecimal("0.50");

    private final PrestamoRepository prestamos;
    private final LectorRepository lectores;

    public PrestamoServiceImpl(PrestamoRepository prestamos, LectorRepository lectores) {
        this.prestamos = prestamos;
        this.lectores = lectores;
    }

    @Override
    public List<PrestamoResponse> listar(String estado) {
        String e = estado == null || estado.isBlank() ? null : estado.trim().toUpperCase(Locale.ROOT);
        if (e != null && !e.equals("ACTIVO") && !e.equals("DEVUELTO")) {
            throw new ValidacionException("estado", "El estado debe ser ACTIVO o DEVUELTO.");
        }
        return prestamos.listar(e);
    }

    @Override
    public PrestamoResponse buscarPorId(long id) {
        return prestamos.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un préstamo con id " + id + "."));
    }

    @Override
    public PrestamoResponse registrar(PrestamoRequest datos) {
        if (lectores.buscarPorId(datos.lectorId()).isEmpty()) {
            throw new ValidacionException("lectorId", "El lector elegido no existe.");
        }
        LocalDate limite = LocalDate.now().plusDays(PLAZO_MAXIMO_DIAS);
        if (datos.fechaDevolucionPrevista().isAfter(limite)) {
            throw new ValidacionException("fechaDevolucionPrevista",
                    "El plazo máximo es de " + PLAZO_MAXIMO_DIAS + " días (hasta el " + limite + ").");
        }
        Set<Long> vistos = new HashSet<>();
        for (int i = 0; i < datos.detalles().size(); i++) {
            if (!vistos.add(datos.detalles().get(i).libroId())) {
                throw new ValidacionException("detalles[" + i + "].libroId",
                        "Ese libro ya está en el préstamo; cambia la cantidad en su fila.");
            }
        }
        if (prestamos.contarActivos(datos.lectorId()) >= PRESTAMOS_ACTIVOS_MAXIMOS) {
            throw new ConflictoException("lectorId",
                    "El lector ya tiene " + PRESTAMOS_ACTIVOS_MAXIMOS + " préstamos activos; debe devolver uno antes.");
        }
        long id = prestamos.registrar(datos);
        return buscarPorId(id);
    }

    @Override
    public PrestamoResponse registrarDevolucion(long id) {
        PrestamoResponse actual = buscarPorId(id);
        if (!"ACTIVO".equals(actual.estado())) {
            throw new ConflictoException("El préstamo ya fue devuelto.");
        }
        LocalDate hoy = LocalDate.now();
        BigDecimal multa = calcularMulta(actual.fechaDevolucionPrevista(), hoy);
        if (!prestamos.registrarDevolucion(id, hoy, multa)) {
            throw new ConflictoException("El préstamo ya fue devuelto.");
        }
        return buscarPorId(id);
    }

    /** 0,50 por cada día de retraso; 0 si se devuelve a tiempo. */
    static BigDecimal calcularMulta(LocalDate prevista, LocalDate real) {
        long dias = ChronoUnit.DAYS.between(prevista, real);
        return dias <= 0 ? new BigDecimal("0.00") : MULTA_POR_DIA.multiply(BigDecimal.valueOf(dias)).setScale(2);
    }
}
