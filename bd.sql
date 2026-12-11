-- =====================================================================
-- Sistema de Biblioteca · esquema y semilla
-- Corre desde cero sobre una base vacía llamada "biblioteca":
--   createdb -U postgres biblioteca
--   psql -U postgres -d biblioteca -f bd.sql
-- Se puede volver a ejecutar: borra las tablas y las crea de nuevo.
-- =====================================================================

DROP TABLE IF EXISTS prestamo_detalle CASCADE;
DROP TABLE IF EXISTS prestamo CASCADE;
DROP TABLE IF EXISTS libro CASCADE;
DROP TABLE IF EXISTS autor CASCADE;
DROP TABLE IF EXISTS lector CASCADE;
DROP TABLE IF EXISTS usuario CASCADE;

-- ---------------------------------------------------------------------
-- autor: catálogo de autores. Se usa en el select del formulario de libros
-- y en el listado (nombre del autor junto a cada libro).
-- ---------------------------------------------------------------------
CREATE TABLE autor (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre        VARCHAR(120) NOT NULL,
    nacionalidad  VARCHAR(60)  NOT NULL,
    creado_en     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_autor_nombre UNIQUE (nombre),
    CONSTRAINT ck_autor_nombre CHECK (length(trim(nombre)) >= 2)
);

-- ---------------------------------------------------------------------
-- libro: entidad principal (CRUD completo).
-- origen indica quién lo registró: la propia biblioteca o la Red Nacional
-- de Bibliotecas (sistema externo, por SOAP).
-- ---------------------------------------------------------------------
CREATE TABLE libro (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    isbn                    VARCHAR(13)   NOT NULL,
    titulo                  VARCHAR(200)  NOT NULL,
    autor_id                BIGINT        NOT NULL REFERENCES autor (id),
    anio_publicacion        SMALLINT      NOT NULL,
    genero                  VARCHAR(20)   NOT NULL,
    precio_reposicion       NUMERIC(10,2) NOT NULL,
    ejemplares_total        INTEGER       NOT NULL,
    ejemplares_disponibles  INTEGER       NOT NULL,
    origen                  VARCHAR(15)   NOT NULL DEFAULT 'BIBLIOTECA',
    creado_en               TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_libro_isbn       UNIQUE (isbn),
    CONSTRAINT ck_libro_isbn       CHECK (isbn ~ '^97[89][0-9]{10}$'),
    CONSTRAINT ck_libro_titulo     CHECK (length(trim(titulo)) >= 2),
    CONSTRAINT ck_libro_anio       CHECK (anio_publicacion BETWEEN 1450 AND 2100),
    CONSTRAINT ck_libro_genero     CHECK (genero IN ('NOVELA', 'CUENTO', 'POESIA', 'ENSAYO',
                                                     'HISTORIA', 'CIENCIA', 'INFANTIL', 'TECNOLOGIA')),
    CONSTRAINT ck_libro_precio     CHECK (precio_reposicion >= 0),
    CONSTRAINT ck_libro_total      CHECK (ejemplares_total BETWEEN 0 AND 1000),
    CONSTRAINT ck_libro_disponible CHECK (ejemplares_disponibles BETWEEN 0 AND ejemplares_total),
    CONSTRAINT ck_libro_origen     CHECK (origen IN ('BIBLIOTECA', 'RED_NACIONAL'))
);

-- Búsqueda por título sin distinguir mayúsculas (filtro del listado).
CREATE INDEX ix_libro_titulo ON libro (lower(titulo));
-- Las FK no crean índice solas en PostgreSQL: acelera el JOIN con autor.
CREATE INDEX ix_libro_autor ON libro (autor_id);

-- ---------------------------------------------------------------------
-- lector: personas que se llevan libros prestados.
-- ---------------------------------------------------------------------
CREATE TABLE lector (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cedula          VARCHAR(10)  NOT NULL,
    nombre          VARCHAR(80)  NOT NULL,
    apellido        VARCHAR(80)  NOT NULL,
    correo          VARCHAR(120) NOT NULL,
    telefono        VARCHAR(10),
    fecha_registro  DATE         NOT NULL DEFAULT CURRENT_DATE,
    CONSTRAINT uq_lector_cedula   UNIQUE (cedula),
    CONSTRAINT uq_lector_correo   UNIQUE (correo),
    CONSTRAINT ck_lector_cedula   CHECK (cedula ~ '^[0-9]{10}$'),
    CONSTRAINT ck_lector_correo   CHECK (correo ~ '^[^@[:space:]]+@[^@[:space:]]+\.[^@[:space:]]+$'),
    CONSTRAINT ck_lector_telefono CHECK (telefono IS NULL OR telefono ~ '^0[0-9]{8,9}$')
);

-- ---------------------------------------------------------------------
-- prestamo y prestamo_detalle: un préstamo lleva uno o varios libros.
-- Se crean en una sola transacción que también descuenta los ejemplares.
-- ---------------------------------------------------------------------
CREATE TABLE prestamo (
    id                         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    lector_id                  BIGINT        NOT NULL REFERENCES lector (id),
    fecha_prestamo             DATE          NOT NULL DEFAULT CURRENT_DATE,
    fecha_devolucion_prevista  DATE          NOT NULL,
    fecha_devolucion_real      DATE,
    estado                     VARCHAR(10)   NOT NULL DEFAULT 'ACTIVO',
    multa                      NUMERIC(10,2) NOT NULL DEFAULT 0,
    CONSTRAINT ck_prestamo_estado CHECK (estado IN ('ACTIVO', 'DEVUELTO')),
    CONSTRAINT ck_prestamo_plazo  CHECK (fecha_devolucion_prevista > fecha_prestamo
                                         AND fecha_devolucion_prevista <= fecha_prestamo + 30),
    CONSTRAINT ck_prestamo_real   CHECK (fecha_devolucion_real IS NULL OR fecha_devolucion_real >= fecha_prestamo),
    CONSTRAINT ck_prestamo_cierre CHECK ((estado = 'ACTIVO' AND fecha_devolucion_real IS NULL)
                                      OR (estado = 'DEVUELTO' AND fecha_devolucion_real IS NOT NULL)),
    CONSTRAINT ck_prestamo_multa  CHECK (multa >= 0)
);

CREATE INDEX ix_prestamo_lector ON prestamo (lector_id);

CREATE TABLE prestamo_detalle (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    prestamo_id  BIGINT  NOT NULL REFERENCES prestamo (id) ON DELETE CASCADE,
    libro_id     BIGINT  NOT NULL REFERENCES libro (id),
    cantidad     INTEGER NOT NULL,
    CONSTRAINT uq_detalle_libro    UNIQUE (prestamo_id, libro_id),
    CONSTRAINT ck_detalle_cantidad CHECK (cantidad BETWEEN 1 AND 5)
);

CREATE INDEX ix_detalle_libro ON prestamo_detalle (libro_id);

-- ---------------------------------------------------------------------
-- usuario: personal que entra al sistema (inicio de sesión con JWT).
-- El administrador NO va aquí: la aplicación lo crea al arrancar con las
-- variables de entorno ADMIN_USUARIO y ADMIN_CLAVE, así su clave nunca
-- queda en Git. Las cuentas de la semilla no tienen clave (password_hash
-- NULL y activo = false): sirven de ejemplo hasta que se les asigne una.
-- ---------------------------------------------------------------------
CREATE TABLE usuario (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cedula         VARCHAR(10)  NOT NULL,
    username       VARCHAR(50)  NOT NULL,
    nombre         VARCHAR(120) NOT NULL,
    password_hash  VARCHAR(200),
    rol            VARCHAR(15)  NOT NULL DEFAULT 'BIBLIOTECARIO',
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_usuario_cedula   UNIQUE (cedula),
    CONSTRAINT ck_usuario_cedula   CHECK (cedula ~ '^[0-9]{10}$'),
    CONSTRAINT uq_usuario_username UNIQUE (username),
    CONSTRAINT ck_usuario_username CHECK (username ~ '^[a-z0-9._-]{3,50}$'),
    CONSTRAINT ck_usuario_rol      CHECK (rol IN ('ADMIN', 'BIBLIOTECARIO')),
    CONSTRAINT ck_usuario_activo   CHECK (NOT activo OR password_hash IS NOT NULL)
);

-- =====================================================================
-- Semilla (5 registros o más por tabla)
-- =====================================================================
INSERT INTO autor (nombre, nacionalidad) VALUES
    ('Gabriel García Márquez', 'Colombiana'),
    ('Jorge Icaza',            'Ecuatoriana'),
    ('Isabel Allende',         'Chilena'),
    ('Julio Cortázar',         'Argentina'),
    ('Gabriela Mistral',       'Chilena'),
    ('Juan Montalvo',          'Ecuatoriana'),
    ('Yuval Noah Harari',      'Israelí');

-- Los ISBN son de 13 dígitos con dígito de control válido.
INSERT INTO libro (isbn, titulo, autor_id, anio_publicacion, genero, precio_reposicion,
                   ejemplares_total, ejemplares_disponibles, origen) VALUES
    ('9780307474728', 'Cien años de soledad',        1, 1967, 'NOVELA',   18.50, 5, 4, 'BIBLIOTECA'),
    ('9789978670019', 'Huasipungo',                  2, 1934, 'NOVELA',   12.00, 3, 2, 'BIBLIOTECA'),
    ('9780525433422', 'La casa de los espíritus',    3, 1982, 'NOVELA',   16.90, 4, 4, 'BIBLIOTECA'),
    ('9788437604572', 'Rayuela',                     4, 1963, 'NOVELA',   15.75, 2, 1, 'BIBLIOTECA'),
    ('9789561123410', 'Desolación',                  5, 1922, 'POESIA',    9.80, 3, 3, 'BIBLIOTECA'),
    ('9789978770016', 'Siete tratados',              6, 1882, 'ENSAYO',   11.40, 2, 2, 'RED_NACIONAL'),
    ('9780062316097', 'Sapiens: de animales a dioses', 7, 2011, 'HISTORIA', 22.00, 6, 6, 'RED_NACIONAL'),
    ('9788497592208', 'Bestiario',                   4, 1951, 'CUENTO',   10.25, 2, 2, 'BIBLIOTECA');

-- Cédulas ecuatorianas válidas (módulo 10).
INSERT INTO lector (cedula, nombre, apellido, correo, telefono, fecha_registro) VALUES
    ('1710034065', 'María',  'Quishpe',  'maria.quishpe@correo.ec',  '0991112233', DATE '2026-09-01'),
    ('0931811087', 'Jorge',  'Villacís', 'jorge.villacis@correo.ec', NULL,         DATE '2026-09-15'),
    ('1713175071', 'Lucía',  'Andrade',  'lucia.andrade@correo.ec',  '0987654321', DATE '2026-10-02'),
    ('0150000214', 'Pablo',  'Cevallos', 'pablo.cevallos@correo.ec', '022555123',  DATE '2026-10-20'),
    ('1712345675', 'Andrés', 'Guamán',   'andres.guaman@correo.ec',  '0995550000', DATE '2026-11-05');

-- Préstamos: los libros prestados (ACTIVO) ya están descontados en ejemplares_disponibles.
INSERT INTO prestamo (lector_id, fecha_prestamo, fecha_devolucion_prevista, fecha_devolucion_real, estado, multa) VALUES
    (1, DATE '2026-11-02', DATE '2026-11-16', DATE '2026-11-15', 'DEVUELTO', 0.00),
    (2, DATE '2026-11-10', DATE '2026-11-24', DATE '2026-11-27', 'DEVUELTO', 1.50),
    (3, DATE '2026-11-20', DATE '2026-12-04', DATE '2026-12-03', 'DEVUELTO', 0.00),
    (1, DATE '2026-12-01', DATE '2026-12-15', NULL,              'ACTIVO',   0.00),
    (4, DATE '2026-12-03', DATE '2026-12-17', NULL,              'ACTIVO',   0.00),
    (5, DATE '2026-12-05', DATE '2026-12-19', NULL,              'ACTIVO',   0.00);

INSERT INTO prestamo_detalle (prestamo_id, libro_id, cantidad) VALUES
    (1, 3, 1),
    (2, 5, 1),
    (3, 7, 1),
    (4, 1, 1),
    (5, 2, 1),
    (6, 4, 1);

INSERT INTO usuario (cedula, username, nombre, password_hash, rol, activo) VALUES
    ('1704567898', 'cmora',     'Carla Mora',       NULL, 'BIBLIOTECARIO', FALSE),
    ('0912345675', 'dparedes',  'Diego Paredes',    NULL, 'BIBLIOTECARIO', FALSE),
    ('0109876540', 'elopez',    'Elena López',      NULL, 'BIBLIOTECARIO', FALSE),
    ('1807654320', 'fsalazar',  'Fernando Salazar', NULL, 'BIBLIOTECARIO', FALSE),
    ('0605432103', 'gtorres',   'Gabriela Torres',  NULL, 'BIBLIOTECARIO', FALSE);
