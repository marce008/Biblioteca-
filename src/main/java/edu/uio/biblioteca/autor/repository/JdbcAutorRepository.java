package edu.uio.biblioteca.autor.repository;

import edu.uio.biblioteca.autor.dto.AutorResponse;
import edu.uio.biblioteca.autor.model.Autor;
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
public class JdbcAutorRepository implements AutorRepository {

    private final DataSource dataSource;

    public JdbcAutorRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<AutorResponse> listarConTotales() {
        String sql = """
                SELECT a.id, a.nombre, a.nacionalidad, COUNT(l.id) AS total_libros
                FROM autor a LEFT JOIN libro l ON l.autor_id = a.id
                GROUP BY a.id, a.nombre, a.nacionalidad
                ORDER BY a.nombre""";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<AutorResponse> lista = new ArrayList<>();
            while (rs.next()) {
                lista.add(new AutorResponse(rs.getLong("id"), rs.getString("nombre"),
                        rs.getString("nacionalidad"), rs.getInt("total_libros")));
            }
            return lista;
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo listar los autores", e);
        }
    }

    @Override
    public Optional<Autor> buscarPorId(long id) {
        return buscarUno("SELECT id, nombre, nacionalidad FROM autor WHERE id = ?", ps -> ps.setLong(1, id));
    }

    @Override
    public Optional<Autor> buscarPorNombre(String nombre) {
        return buscarUno("SELECT id, nombre, nacionalidad FROM autor WHERE lower(nombre) = lower(?)",
                ps -> ps.setString(1, nombre.trim()));
    }

    @Override
    public Autor guardar(Autor a) {
        String sql = "INSERT INTO autor (nombre, nacionalidad) VALUES (?, ?) RETURNING id";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, a.nombre());
            ps.setString(2, a.nacionalidad());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Autor(rs.getLong(1), a.nombre(), a.nacionalidad());
            }
        } catch (SQLException e) {
            RuntimeException negocio = RestriccionesBd.traducir(e);
            throw negocio != null ? negocio : new AccesoDatosException("No se pudo guardar el autor", e);
        }
    }

    private interface Parametros {
        void aplicar(PreparedStatement ps) throws SQLException;
    }

    private Optional<Autor> buscarUno(String sql, Parametros parametros) {
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            parametros.aplicar(ps);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(new Autor(rs.getLong("id"), rs.getString("nombre"), rs.getString("nacionalidad")))
                        : Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo buscar el autor", e);
        }
    }
}
