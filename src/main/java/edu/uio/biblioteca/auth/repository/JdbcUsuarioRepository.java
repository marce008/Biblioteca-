package edu.uio.biblioteca.auth.repository;

import edu.uio.biblioteca.auth.model.Usuario;
import edu.uio.biblioteca.comun.AccesoDatosException;
import edu.uio.biblioteca.comun.RestriccionesBd;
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
public class JdbcUsuarioRepository implements UsuarioRepository {

    private static final String COLUMNAS = "id, cedula, username, nombre, password_hash, rol, activo, creado_en";

    private final DataSource dataSource;

    public JdbcUsuarioRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<Usuario> buscarPorUsername(String username) {
        return uno("SELECT " + COLUMNAS + " FROM usuario WHERE username = ?", username);
    }

    @Override
    public Optional<Usuario> buscarPorId(long id) {
        return uno("SELECT " + COLUMNAS + " FROM usuario WHERE id = ?", id);
    }

    @Override
    public List<Usuario> listar() {
        String sql = "SELECT " + COLUMNAS + " FROM usuario ORDER BY rol, nombre";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Usuario> lista = new ArrayList<>();
            while (rs.next()) {
                lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo listar los usuarios", e);
        }
    }

    @Override
    public boolean existeUsername(String username) {
        return existe("SELECT EXISTS (SELECT 1 FROM usuario WHERE username = ?)", username);
    }

    @Override
    public boolean existeCedula(String cedula) {
        return existe("SELECT EXISTS (SELECT 1 FROM usuario WHERE cedula = ?)", cedula);
    }

    @Override
    public Usuario guardar(Usuario u) {
        String sql = """
                INSERT INTO usuario (cedula, username, nombre, password_hash, rol, activo)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id, creado_en""";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, u.cedula());
            ps.setString(2, u.username());
            ps.setString(3, u.nombre());
            ps.setString(4, u.passwordHash());
            ps.setString(5, u.rol());
            ps.setBoolean(6, u.activo());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Usuario(rs.getLong(1), u.cedula(), u.username(), u.nombre(), u.passwordHash(), u.rol(),
                        u.activo(), rs.getTimestamp(2).toLocalDateTime());
            }
        } catch (SQLException e) {
            RuntimeException negocio = RestriccionesBd.traducir(e);
            throw negocio != null ? negocio : new AccesoDatosException("No se pudo guardar el usuario", e);
        }
    }

    @Override
    public void cambiarActivo(long id, boolean activo) {
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement("UPDATE usuario SET activo = ? WHERE id = ?")) {
            ps.setBoolean(1, activo);
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            RuntimeException negocio = RestriccionesBd.traducir(e);
            throw negocio != null ? negocio : new AccesoDatosException("No se pudo actualizar el usuario", e);
        }
    }

    @Override
    public void actualizarClave(long id, String passwordHash) {
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement("UPDATE usuario SET password_hash = ? WHERE id = ?")) {
            ps.setString(1, passwordHash);
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo actualizar la contraseña", e);
        }
    }

    private Optional<Usuario> uno(String sql, Object valor) {
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, valor);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo buscar el usuario", e);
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
            throw new AccesoDatosException("No se pudo verificar el usuario", e);
        }
    }

    private static Usuario mapear(ResultSet rs) throws SQLException {
        return new Usuario(rs.getLong("id"), rs.getString("cedula"), rs.getString("username"), rs.getString("nombre"),
                rs.getString("password_hash"), rs.getString("rol"), rs.getBoolean("activo"),
                rs.getTimestamp("creado_en").toLocalDateTime());
    }
}
