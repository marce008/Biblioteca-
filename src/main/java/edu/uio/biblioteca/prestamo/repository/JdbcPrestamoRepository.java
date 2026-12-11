package edu.uio.biblioteca.prestamo.repository;

import edu.uio.biblioteca.comun.AccesoDatosException;
import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.RestriccionesBd;
import edu.uio.biblioteca.comun.ValidacionException;
import edu.uio.biblioteca.prestamo.dto.PrestamoRequest;
import edu.uio.biblioteca.prestamo.dto.PrestamoResponse;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class JdbcPrestamoRepository implements PrestamoRepository {

    private static final String SELECT = """
            SELECT p.id, p.lector_id, le.nombre || ' ' || le.apellido AS lector_nombre, le.cedula,
                   p.fecha_prestamo, p.fecha_devolucion_prevista, p.fecha_devolucion_real, p.estado, p.multa
            FROM prestamo p JOIN lector le ON le.id = p.lector_id
            """;

    private final DataSource dataSource;

    public JdbcPrestamoRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public long registrar(PrestamoRequest datos) {
        String insertarPrestamo = "INSERT INTO prestamo (lector_id, fecha_devolucion_prevista) VALUES (?, ?) RETURNING id";
        String insertarDetalle = "INSERT INTO prestamo_detalle (prestamo_id, libro_id, cantidad) VALUES (?, ?, ?)";
        // Descuento atómico: solo resta si alcanza. Si no alcanza, no actualiza ninguna fila.
        String descontar = """
                UPDATE libro SET ejemplares_disponibles = ejemplares_disponibles - ?
                WHERE id = ? AND ejemplares_disponibles >= ?""";

        try (Connection cn = dataSource.getConnection()) {
            cn.setAutoCommit(false); // A partir de aquí nada se guarda hasta el commit.
            try (PreparedStatement psPrestamo = cn.prepareStatement(insertarPrestamo);
                 PreparedStatement psDetalle = cn.prepareStatement(insertarDetalle);
                 PreparedStatement psDescontar = cn.prepareStatement(descontar)) {

                psPrestamo.setLong(1, datos.lectorId());
                psPrestamo.setDate(2, Date.valueOf(datos.fechaDevolucionPrevista()));
                long id;
                try (ResultSet rs = psPrestamo.executeQuery()) {
                    rs.next();
                    id = rs.getLong(1);
                }

                for (int i = 0; i < datos.detalles().size(); i++) {
                    PrestamoRequest.Detalle d = datos.detalles().get(i);
                    psDescontar.setInt(1, d.cantidad());
                    psDescontar.setLong(2, d.libroId());
                    psDescontar.setInt(3, d.cantidad());
                    if (psDescontar.executeUpdate() == 0) {
                        // No alcanzan los ejemplares (o el libro no existe): se deshace TODO lo anterior.
                        cn.rollback();
                        throw sinEjemplares(cn, i, d);
                    }
                    psDetalle.setLong(1, id);
                    psDetalle.setLong(2, d.libroId());
                    psDetalle.setInt(3, d.cantidad());
                    psDetalle.executeUpdate();
                }

                cn.commit(); // Préstamo, detalles y descuentos se guardan juntos.
                return id;
            } catch (SQLException | RuntimeException e) {
                cn.rollback();
                throw e;
            } finally {
                cn.setAutoCommit(true); // La conexión vuelve al pool en su estado normal.
            }
        } catch (SQLException e) {
            RuntimeException negocio = RestriccionesBd.traducir(e);
            throw negocio != null ? negocio : new AccesoDatosException("No se pudo registrar el préstamo", e);
        }
    }

    @Override
    public boolean registrarDevolucion(long id, LocalDate fecha, BigDecimal multa) {
        String cerrar = """
                UPDATE prestamo SET estado = 'DEVUELTO', fecha_devolucion_real = ?, multa = ?
                WHERE id = ? AND estado = 'ACTIVO'""";
        String reponer = """
                UPDATE libro l SET ejemplares_disponibles = l.ejemplares_disponibles + d.cantidad
                FROM prestamo_detalle d WHERE d.prestamo_id = ? AND d.libro_id = l.id""";
        try (Connection cn = dataSource.getConnection()) {
            cn.setAutoCommit(false);
            try (PreparedStatement psCerrar = cn.prepareStatement(cerrar);
                 PreparedStatement psReponer = cn.prepareStatement(reponer)) {
                psCerrar.setDate(1, Date.valueOf(fecha));
                psCerrar.setBigDecimal(2, multa);
                psCerrar.setLong(3, id);
                if (psCerrar.executeUpdate() == 0) {
                    cn.rollback();
                    return false;
                }
                psReponer.setLong(1, id);
                psReponer.executeUpdate();
                cn.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                cn.rollback();
                throw e;
            } finally {
                cn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            RuntimeException negocio = RestriccionesBd.traducir(e);
            throw negocio != null ? negocio : new AccesoDatosException("No se pudo registrar la devolución", e);
        }
    }

    @Override
    public List<PrestamoResponse> listar(String estado) {
        String sql = SELECT + " WHERE (CAST(? AS TEXT) IS NULL OR p.estado = ?) ORDER BY p.fecha_prestamo DESC, p.id DESC";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, estado);
            ps.setString(2, estado);
            Map<Long, Fila> filas = new LinkedHashMap<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.put(rs.getLong("id"), leerFila(rs));
                }
            }
            Map<Long, List<PrestamoResponse.Detalle>> detalles = detallesDe(cn, filas.keySet().stream().toList());
            return filas.values().stream().map(f -> f.armar(detalles.getOrDefault(f.id, List.of()))).toList();
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo listar los préstamos", e);
        }
    }

    @Override
    public Optional<PrestamoResponse> buscarPorId(long id) {
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(SELECT + " WHERE p.id = ?")) {
            ps.setLong(1, id);
            Fila fila;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                fila = leerFila(rs);
            }
            return Optional.of(fila.armar(detallesDe(cn, List.of(id)).getOrDefault(id, List.of())));
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo buscar el préstamo", e);
        }
    }

    @Override
    public int contarActivos(long lectorId) {
        String sql = "SELECT COUNT(*) FROM prestamo WHERE lector_id = ? AND estado = 'ACTIVO'";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setLong(1, lectorId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo contar los préstamos del lector", e);
        }
    }

    /** Arma el error de la fila i del FormArray: libro inexistente (400) o sin ejemplares (409). */
    private RuntimeException sinEjemplares(Connection cn, int i, PrestamoRequest.Detalle d) throws SQLException {
        try (PreparedStatement ps = cn.prepareStatement("SELECT titulo, ejemplares_disponibles FROM libro WHERE id = ?")) {
            ps.setLong(1, d.libroId());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new ValidacionException("detalles[" + i + "].libroId", "El libro elegido no existe.");
                }
                int quedan = rs.getInt(2);
                String cuantos = quedan == 0 ? "No quedan ejemplares" : quedan == 1 ? "Solo queda 1 ejemplar"
                        : "Solo quedan " + quedan + " ejemplares";
                return new ConflictoException("detalles[" + i + "].cantidad", cuantos + " de «" + rs.getString(1) + "».");
            }
        }
    }

    private Map<Long, List<PrestamoResponse.Detalle>> detallesDe(Connection cn, List<Long> ids) throws SQLException {
        Map<Long, List<PrestamoResponse.Detalle>> mapa = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            return mapa;
        }
        String sql = """
                SELECT d.prestamo_id, d.libro_id, l.isbn, l.titulo, d.cantidad
                FROM prestamo_detalle d JOIN libro l ON l.id = d.libro_id
                WHERE d.prestamo_id = ANY (?) ORDER BY d.id""";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setArray(1, cn.createArrayOf("bigint", ids.toArray()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    mapa.computeIfAbsent(rs.getLong("prestamo_id"), k -> new ArrayList<>())
                            .add(new PrestamoResponse.Detalle(rs.getLong("libro_id"), rs.getString("isbn"),
                                    rs.getString("titulo"), rs.getInt("cantidad")));
                }
            }
        }
        return mapa;
    }

    private record Fila(long id, long lectorId, String lectorNombre, String cedula, LocalDate prestamo,
                        LocalDate prevista, LocalDate real, String estado, BigDecimal multa) {
        PrestamoResponse armar(List<PrestamoResponse.Detalle> detalles) {
            boolean vencido = "ACTIVO".equals(estado) && prevista.isBefore(LocalDate.now());
            return new PrestamoResponse(id, lectorId, lectorNombre, cedula, prestamo, prevista, real, estado, multa,
                    vencido, detalles);
        }
    }

    private Fila leerFila(ResultSet rs) throws SQLException {
        Date real = rs.getDate("fecha_devolucion_real");
        return new Fila(rs.getLong("id"), rs.getLong("lector_id"), rs.getString("lector_nombre"), rs.getString("cedula"),
                rs.getDate("fecha_prestamo").toLocalDate(), rs.getDate("fecha_devolucion_prevista").toLocalDate(),
                real == null ? null : real.toLocalDate(), rs.getString("estado"), rs.getBigDecimal("multa"));
    }
}
