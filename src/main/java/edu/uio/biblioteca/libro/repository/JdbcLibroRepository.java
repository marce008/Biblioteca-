package edu.uio.biblioteca.libro.repository;

import edu.uio.biblioteca.comun.AccesoDatosException;
import edu.uio.biblioteca.comun.RestriccionesBd;
import edu.uio.biblioteca.libro.model.Libro;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a la tabla libro con JDBC y PreparedStatement.
 * PreparedStatement envía los valores aparte del SQL, así un texto como "' OR 1=1 --" nunca se ejecuta (evita inyección SQL).
 */
@Repository
public class JdbcLibroRepository implements LibroRepository {

    private static final String SELECT = """
            SELECT l.id, l.isbn, l.titulo, l.autor_id, a.nombre AS autor_nombre, l.anio_publicacion, l.genero,
                   l.precio_reposicion, l.ejemplares_total, l.ejemplares_disponibles, l.origen, l.creado_en
            FROM libro l JOIN autor a ON a.id = l.autor_id
            """;

    // Filtro opcional: si el parámetro es NULL, la condición no filtra nada.
    private static final String FILTRO = """
            WHERE (CAST(? AS TEXT) IS NULL
                   OR lower(l.titulo) LIKE '%' || lower(?) || '%'
                   OR l.isbn LIKE '%' || ? || '%'
                   OR lower(a.nombre) LIKE '%' || lower(?) || '%')
              AND (CAST(? AS TEXT) IS NULL OR l.genero = ?)
            """;

    private final DataSource dataSource;

    public JdbcLibroRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Libro> buscar(String texto, String genero, int desde, int cantidad) {
        String sql = SELECT + FILTRO + " ORDER BY l.titulo, l.id LIMIT ? OFFSET ?";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            int i = ponerFiltro(ps, texto, genero);
            ps.setInt(i++, cantidad);
            ps.setInt(i, desde);
            try (ResultSet rs = ps.executeQuery()) {
                List<Libro> libros = new ArrayList<>();
                while (rs.next()) {
                    libros.add(mapear(rs));
                }
                return libros;
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo listar los libros", e);
        }
    }

    @Override
    public long contar(String texto, String genero) {
        String sql = "SELECT COUNT(*) FROM libro l JOIN autor a ON a.id = l.autor_id " + FILTRO;
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ponerFiltro(ps, texto, genero);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo contar los libros", e);
        }
    }

    @Override
    public Optional<Libro> buscarPorId(long id) {
        return buscarUno(SELECT + " WHERE l.id = ?", id);
    }

    @Override
    public Optional<Libro> buscarPorIsbn(String isbn) {
        return buscarUno(SELECT + " WHERE l.isbn = ?", isbn);
    }

    @Override
    public boolean existeIsbn(String isbn, Long excluirId) {
        String sql = "SELECT EXISTS (SELECT 1 FROM libro WHERE isbn = ? AND (CAST(? AS BIGINT) IS NULL OR id <> ?))";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, isbn);
            ps.setObject(2, excluirId);
            ps.setObject(3, excluirId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo verificar el ISBN", e);
        }
    }

    @Override
    public Libro insertar(Libro l) {
        String sql = """
                INSERT INTO libro (isbn, titulo, autor_id, anio_publicacion, genero, precio_reposicion,
                                   ejemplares_total, ejemplares_disponibles, origen)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id""";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, l.isbn());
            ps.setString(2, l.titulo());
            ps.setLong(3, l.autorId());
            ps.setInt(4, l.anioPublicacion());
            ps.setString(5, l.genero());
            ps.setBigDecimal(6, l.precioReposicion());
            ps.setInt(7, l.ejemplaresTotal());
            ps.setInt(8, l.ejemplaresDisponibles());
            ps.setString(9, l.origen().name());
            long id;
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                id = rs.getLong(1);
            }
            return buscarPorId(id).orElseThrow();
        } catch (SQLException e) {
            throw traducir(e, "No se pudo guardar el libro");
        }
    }

    @Override
    public void actualizar(Libro l) {
        String sql = """
                UPDATE libro SET isbn = ?, titulo = ?, autor_id = ?, anio_publicacion = ?, genero = ?,
                                 precio_reposicion = ?, ejemplares_total = ?, ejemplares_disponibles = ?
                WHERE id = ?""";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, l.isbn());
            ps.setString(2, l.titulo());
            ps.setLong(3, l.autorId());
            ps.setInt(4, l.anioPublicacion());
            ps.setString(5, l.genero());
            ps.setBigDecimal(6, l.precioReposicion());
            ps.setInt(7, l.ejemplaresTotal());
            ps.setInt(8, l.ejemplaresDisponibles());
            ps.setLong(9, l.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw traducir(e, "No se pudo actualizar el libro " + l.id());
        }
    }

    @Override
    public boolean eliminar(long id) {
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement("DELETE FROM libro WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw traducir(e, "No se pudo eliminar el libro " + id);
        }
    }

    @Override
    public boolean tienePrestamos(long id) {
        String sql = "SELECT EXISTS (SELECT 1 FROM prestamo_detalle WHERE libro_id = ?)";
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo revisar los préstamos del libro", e);
        }
    }

    private int ponerFiltro(PreparedStatement ps, String texto, String genero) throws SQLException {
        ps.setString(1, texto);
        ps.setString(2, texto);
        ps.setString(3, texto);
        ps.setString(4, texto);
        ps.setString(5, genero);
        ps.setString(6, genero);
        return 7;
    }

    private Optional<Libro> buscarUno(String sql, Object parametro) {
        try (Connection cn = dataSource.getConnection();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, parametro);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo buscar el libro", e);
        }
    }

    private RuntimeException traducir(SQLException e, String mensaje) {
        RuntimeException negocio = RestriccionesBd.traducir(e);
        return negocio != null ? negocio : new AccesoDatosException(mensaje, e);
    }

    static Libro mapear(ResultSet rs) throws SQLException {
        return new Libro(
                rs.getLong("id"),
                rs.getString("isbn"),
                rs.getString("titulo"),
                rs.getLong("autor_id"),
                rs.getString("autor_nombre"),
                rs.getInt("anio_publicacion"),
                rs.getString("genero"),
                rs.getBigDecimal("precio_reposicion"),
                rs.getInt("ejemplares_total"),
                rs.getInt("ejemplares_disponibles"),
                Libro.Origen.valueOf(rs.getString("origen")),
                rs.getTimestamp("creado_en").toLocalDateTime());
    }
}
