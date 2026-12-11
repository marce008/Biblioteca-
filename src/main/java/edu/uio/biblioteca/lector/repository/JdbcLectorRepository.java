package edu.uio.biblioteca.lector.repository;

import edu.uio.biblioteca.comun.AccesoDatosException;
import edu.uio.biblioteca.comun.RestriccionesBd;
import edu.uio.biblioteca.lector.dto.LectorResponse;
import edu.uio.biblioteca.lector.model.Lector;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcLectorRepository implements LectorRepository {

    private final DataSource dataSource;

    public JdbcLectorRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<LectorResponse> listar(String texto) {
        String sql = """
                SELECT le.id, le.cedula, le.nombre, le.apellido, le.correo, le.telefono, le.fecha_registro,
                       COUNT(p.id) FILTER (WHERE p.estado = 'ACTIVO') AS activos
                FROM lector le LEFT JOIN prestamo p ON p.lector_id = le.id
                WHERE CAST(? AS TEXT) IS NULL
                   OR lower(le.nombre || ' ' || le.apellido) LIKE '%' || lower(?) || '%'
                   OR le.cedula LIKE '%' || ? || '%'
                GROUP BY le.id
                ORDER BY le.apellido, le.nombre""";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, texto);
            ps.setString(2, texto);
            ps.setString(3, texto);
            try (ResultSet rs = ps.executeQuery()) {
                List<LectorResponse> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(LectorResponse.de(mapear(rs), rs.getInt("activos")));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo listar los lectores", e);
        }
    }

    @Override
    public Optional<Lector> buscarPorId(long id) {
        String sql = "SELECT id, cedula, nombre, apellido, correo, telefono, fecha_registro FROM lector WHERE id = ?";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo buscar el lector", e);
        }
    }

    @Override
    public boolean existeCedula(String cedula) {
        return existe("SELECT EXISTS (SELECT 1 FROM lector WHERE cedula = ?)", cedula);
    }

    @Override
    public boolean existeCorreo(String correo) {
        return existe("SELECT EXISTS (SELECT 1 FROM lector WHERE lower(correo) = lower(?))", correo);
    }

    @Override
    public Lector insertar(Lector l) {
        String sql = """
                INSERT INTO lector (cedula, nombre, apellido, correo, telefono)
                VALUES (?, ?, ?, ?, ?) RETURNING id, fecha_registro""";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, l.cedula());
            ps.setString(2, l.nombre());
            ps.setString(3, l.apellido());
            ps.setString(4, l.correo());
            ps.setString(5, l.telefono());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Lector(rs.getLong(1), l.cedula(), l.nombre(), l.apellido(), l.correo(), l.telefono(),
                        rs.getDate(2).toLocalDate());
            }
        } catch (SQLException e) {
            RuntimeException negocio = RestriccionesBd.traducir(e);
            throw negocio != null ? negocio : new AccesoDatosException("No se pudo guardar el lector", e);
        }
    }

    private boolean existe(String sql, String valor) {
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, valor);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo verificar el lector", e);
        }
    }

    private Lector mapear(ResultSet rs) throws SQLException {
        return new Lector(rs.getLong("id"), rs.getString("cedula"), rs.getString("nombre"), rs.getString("apellido"),
                rs.getString("correo"), rs.getString("telefono"), rs.getDate("fecha_registro").toLocalDate());
    }
}
