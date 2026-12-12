# Biblioteca · gestión de catálogo y préstamos

Proyecto personal de Lenguaje de Programación 2. Una biblioteca administra su **catálogo de libros**
(con sus autores), **inscribe lectores** y registra **préstamos** con devolución y multa. Una institución
externa, la **Red Nacional de Bibliotecas**, consulta y registra libros mediante un **servicio SOAP**.

| Pieza | Tecnología | Puerto | Carpeta |
|---|---|---|---|
| Backend (REST + SOAP) | Spring Boot 4, Java 25, JDBC | 8080 | `src/` |
| Front principal | Angular 19 (formularios reactivos) | 4200 | `frontend/` |
| Simulador del sistema externo | HTML + JS + Node (sin dependencias) | 4300 | `simulador-red-nacional/` |
| Base de datos | PostgreSQL 15+ | 5432 | `bd.sql` |

```
Angular (4200) ──REST /api/v1 + JWT──┐
                                     ├──► Controller / Endpoint ──► Service ──► Repository (JDBC) ──► PostgreSQL
Simulador (4300) ──SOAP /ws/biblioteca┘        (mismo Service y mismas reglas para los dos)
```

---

## 1. Requisitos

- JDK 25 o superior (el proyecto compila para Java 25).
- Node.js 18 o superior y npm.
- PostgreSQL 15 o superior.
- Opcional: Insomnia o SoapUI para probar a mano.

## 2. Base de datos

```powershell
psql -U postgres -c "CREATE DATABASE biblioteca"
```

```powershell
psql -U postgres -d biblioteca -f bd.sql
```

`bd.sql` se puede correr las veces que haga falta: borra las tablas y las vuelve a crear con datos de
ejemplo (7 autores, 8 libros, 5 lectores, 6 préstamos, 6 detalles y 5 usuarios). El modelo
entidad–relación está en [`docs/modelo-er.svg`](docs/modelo-er.svg).

| Tabla | Para qué |
|---|---|
| `autor` | Autores (tabla relacionada del catálogo). |
| `libro` | Entidad principal. FK a `autor`, ISBN único, columna `origen` (`BIBLIOTECA` o `RED_NACIONAL`). |
| `lector` | Personas inscritas. Cédula y correo únicos. |
| `prestamo` / `prestamo_detalle` | Cabecera y detalle de cada préstamo (hasta 5 libros). |
| `usuario` | Personal que entra al sistema (el administrador se crea al arrancar). |

> Si al ingresar aparece «La base de datos no tiene las tablas del sistema», falta ejecutar `bd.sql` en la base que usa el backend. Después reinicia el backend para que se cree el administrador.

## 3. Backend

Los secretos **no están en el código**: se leen de variables de entorno. Copia `.env.example` a `.env`
(está en `.gitignore`) y completa los valores, o defínelos en IntelliJ
(*Run › Edit Configurations › Environment variables*).

| Variable | Obligatoria | Ejemplo |
|---|---|---|
| `DB_URL` | no | `jdbc:postgresql://localhost:5432/biblioteca` |
| `DB_USUARIO` | no | `postgres` |
| `DB_CLAVE` | **sí** | la clave de tu PostgreSQL |
| `JWT_CLAVE` | **sí** | 32 caracteres o más, al azar |
| `JWT_MINUTOS` | no | `120` |
| `SESION_INACTIVIDAD_SEGUNDOS` | no | `20` (la sesión se cierra tras estos segundos sin actividad) |
| `SESION_MARGEN_SEGUNDOS` | no | `10` (tolerancia del servidor por la latencia de red) |
| `BCRYPT_COSTO` | no | `12` (entre 10 y 16; cada punto duplica el tiempo de cifrado) |
| `ADMIN_USUARIO` | no | `admin` |
| `ADMIN_CLAVE` | **sí** (primera vez) | 8 caracteres o más |
| `ADMIN_CEDULA` | no | `1722334453` (debe ser una cédula ecuatoriana válida) |

Al arrancar, si no existe, se crea el usuario `ADMIN_USUARIO` con la contraseña `ADMIN_CLAVE`
(guardada como hash BCrypt, nunca en texto plano) y la cédula `ADMIN_CEDULA`. Si la cédula no es válida, el
administrador no se crea y el registro lo indica.

```powershell
.\mvnw.cmd spring-boot:run
```

Pruebas unitarias (validadores, reglas del Service con repositorios en memoria, Bean Validation y multas):

```powershell
.\mvnw.cmd test
```

### Seguridad: contraseñas y sesiones

- **Hash de contraseñas con BCrypt** (`spring-security-crypto`, solo el módulo de cifrado; la autenticación sigue
  siendo el JWT propio). El registro, la pantalla *Usuarios*, la carga CSV de usuarios y el administrador inicial
  usan el mismo `PasswordHasher`. Se guarda `$2a$12$<sal><hash>` (60 caracteres) en `usuario.password_hash`;
  la contraseña nunca se guarda ni se registra en texto plano. El login la compara con `BCryptPasswordEncoder.matches`.
- **Sal**: BCrypt genera una sal aleatoria de 16 bytes (`SecureRandom`) para **cada** contraseña y la guarda dentro
  del propio hash; dos usuarios con la misma contraseña tienen hashes y sales distintos. No hay sal manual ni columna aparte.
- **Contraseñas de 8 a 72 caracteres**: BCrypt ignora lo que pasa de 72 bytes, así que se rechaza en vez de recortarla.
- **Compatibilidad con la base actual**: **no cambia el esquema** (`password_hash VARCHAR(200)` ya admite el hash).
  Las cuentas creadas antes con PBKDF2 (`pbkdf2_sha256$…`) siguen entrando y, al iniciar sesión, su hash se
  reemplaza por uno BCrypt (`UsuarioRepository.actualizarClave`), sin pedir que cambien la contraseña.
- **Cierre de sesión por inactividad (20 s)**: cada login abre una sesión en el servidor (`SesionesActivas`) y su
  identificador va en el JWT (`jti`). El front cierra la sesión a los 20 s exactos sin mouse, clics, teclado,
  desplazamiento ni toques; cada interacción reinicia el contador y, como máximo cada 5 s, avisa al servidor
  (`POST /auth/actividad`). El servidor rechaza con **401** (cabecera `X-Sesion: inactiva`) un token sin actividad
  por 20 s + 10 s de margen, y con `X-Sesion: cerrada` uno cuya sesión se cerró con `POST /auth/logout`: el
  token deja de valer aunque alguien lo haya copiado. Las sesiones viven en memoria: reiniciar el backend las cierra todas.

### API REST (`/api/v1`, con JWT)

Primero `POST /api/v1/auth/login` con `{"username","password"}`. La respuesta trae `token`, que se envía
en las demás peticiones como `Authorization: Bearer <token>`.

| Método y ruta | Respuesta |
|---|---|
| `GET /api/v1/libros?q=&genero=&pagina=0&tamano=10` | 200, lista; total en la cabecera `X-Total-Count` |
| `GET /api/v1/libros/{id}` | 200 o 404 |
| `POST /api/v1/libros` | 201 + `Location`; 400 datos inválidos; 409 ISBN repetido |
| `PUT /api/v1/libros/{id}` | 200; 400; 404; 409 |
| `DELETE /api/v1/libros/{id}` | 204; 404; 409 si tiene préstamos |
| `GET/POST /api/v1/autores` | lista con total de libros / 201; 409 si el nombre ya existe |
| `GET/POST /api/v1/lectores`, `GET /api/v1/lectores/{id}` | 201; 400 cédula inválida; 409 cédula o correo repetidos |
| `GET /api/v1/prestamos?estado=ACTIVO`, `GET /api/v1/prestamos/{id}` | 200 / 404 |
| `POST /api/v1/prestamos` | 201; 400; **409 y rollback** si un libro no tiene ejemplares |
| `POST /api/v1/prestamos/{id}/devolucion` | 200 (repone ejemplares, calcula multa); 409 si ya se devolvió |
| `POST /api/v1/auth/registro` (público) | 201: crea una cuenta **BIBLIOTECARIO** (ignora cualquier rol); 400 cédula inválida o clave débil; 409 cédula o usuario repetidos |
| `POST /api/v1/auth/actividad` | 204: la sesión sigue en uso (reinicia el contador de inactividad en el servidor); 401 si ya se cerró |
| `POST /api/v1/auth/logout` | 204: invalida el token en el servidor; después ese token responde 401 |
| `POST /api/v1/carga/{autores,libros,lectores,prestamos,usuarios}` | Un endpoint por tabla. 200 con el resultado de cada fila (línea, correcto, id o motivo) y `tiempoServidorMs`; 400 si el lote está vacío o pasa de 500 filas; 403 en `usuarios` si no eres ADMIN |
| `GET /api/v1/usuarios` | 200 (solo ADMIN); **403** para un bibliotecario |
| `POST /api/v1/usuarios` | 201 + `Location`; 400 cédula inválida, contraseña débil o rol desconocido; 409 cédula o usuario repetidos; 403 |
| `PATCH /api/v1/usuarios/{id}/activo` | 200; 409 si el admin se desactiva a sí mismo o la cuenta no tiene clave; 403 |

Todos los errores tienen la misma forma (`ApiError`), con un mensaje por campo en `errores`:

```json
{ "estado": 400, "error": "Bad Request", "mensaje": "Revisa los datos marcados.",
  "ruta": "/api/v1/libros", "errores": { "isbn": "El ISBN no es válido (dígito de control incorrecto)." } }
```

**Operación transaccional.** Registrar un préstamo inserta la cabecera, los detalles y descuenta los
ejemplares de cada libro en una sola transacción JDBC (`setAutoCommit(false)` → `commit()`/`rollback()`)
en `JdbcPrestamoRepository`. El descuento es `UPDATE … WHERE ejemplares_disponibles >= ?`: si un libro no
alcanza, se hace `rollback()` y no queda guardado nada del préstamo. La devolución también es transaccional.

### Servicio SOAP

- WSDL: <http://localhost:8080/ws/biblioteca?wsdl> (también `/ws/biblioteca.wsdl`).
- Endpoint: `POST http://localhost:8080/ws/biblioteca` con `Content-Type: text/xml`.
- Contrato: `src/main/resources/wsdl/red-nacional.xsd` (el WSDL se genera de él).

| Operación | Qué hace |
|---|---|
| `consultarLibro(isbn)` | Devuelve los datos reales del libro y si hay ejemplares disponibles. |
| `registrarLibro(libro)` | Crea el libro con `origen = RED_NACIONAL`; aparece al instante en el front principal. |
| `cargarLibros(libro*)` | Carga masiva (hasta 500 por solicitud) con resultado por fila y tiempo del servidor. |

El endpoint convierte el XML al mismo `LibroRequest` que usa REST, lo valida con el **mismo Bean
Validation** y llama al **mismo `LibroService`**. Si algo no cumple, responde un **SOAP Fault**
(`faultcode` Client) con `<erroresValidacion>` en el `<detail>`, un error por campo. Un ISBN repetido
(UNIQUE de la base) también se rechaza con Fault.

## 4. Front principal (Angular)

```powershell
cd frontend
npm install
npm start
```

Abre <http://localhost:4200> e ingresa con `ADMIN_USUARIO` / `ADMIN_CLAVE`, o usa **Crear cuenta** en la pantalla de ingreso (cédula validada; la cuenta queda como bibliotecario). El front solo usa la API
REST (`/api/v1`); `proxy.conf.json` reenvía `/api` al puerto 8080.

- **Sesión**: se cierra sola tras **20 segundos sin actividad** (mouse, clic, teclado, desplazamiento) y vuelve al ingreso con el aviso «Tu sesión se cerró por inactividad». También se cierra en el servidor, así que las pantallas protegidas (incluso con el botón Atrás) y el token anterior dejan de funcionar. Recargar la página con la sesión activa la conserva.
- **Catálogo**: CRUD completo de libros, búsqueda, filtro por género, paginación; el autor se elige de un select (tabla relacionada).
- **Préstamos**: formulario con `FormArray` (1 a 5 libros), devolución con multa.
- **Lectores** y **Autores**: listado e inscripción.
- **Carga CSV**: una pestaña por **cada tabla de la base**: `autor`, `libro`, `lector`, `prestamo` + `prestamo_detalle` y `usuario` (esta solo para el administrador). En préstamos, cada fila es un libro prestado y las filas con el mismo `codigo` forman un préstamo que se guarda en una sola transacción (el lector va por cédula y el libro por ISBN; un lote nunca parte un préstamo). Sube el archivo (arrastrar o elegir; detecta `,` `;` o tabulación y UTF-8/Excel). Se envía por lotes configurables y muestra: barra de progreso, filas procesadas, guardadas, con errores, **tiempo total**, **tiempo en el servidor** (medido en el backend al guardar en PostgreSQL), filas por segundo y una tabla de **tiempo por lote**. Cada fila rechazada aparece con su **línea del archivo** y el motivo, y se puede descargar como CSV. Hay **notificaciones** cuando un lote trae errores, si se cae la conexión y al terminar. Archivos de ejemplo con filas buenas y malas en [`docs/csv/`](docs/csv) y descargables desde la pantalla (el de préstamos se genera con fechas a partir de hoy; el de `docs/csv` tiene fechas fijas que hay que actualizar). Orden recomendado: autores → libros → lectores → préstamos. Cargar usuarios es más lento a propósito: cada contraseña se cifra con BCrypt (unos 0,5 s por usuario con costo 12).

  **Archivos grandes (5 000, 10 000 y 100 000 filas por tabla)**: `node docs/csv/generar-csv-masivos.mjs ../csv-masivos` crea 15 CSV válidos (autores, libros, lectores, préstamos y usuarios). Cada tamaño usa rangos propios, así que se pueden cargar todos en la misma base. Los préstamos usan lectores y libros del archivo del mismo tamaño (cárgalos antes) y sus fechas salen desde hoy: vuelve a generarlos si pasan unas semanas.
- **Usuarios** (solo aparece para el administrador; ruta protegida con `adminGuard` y 403 en el backend): registro del personal con **validación de la cédula** (módulo 10, provincia 01–24, tercer dígito < 6) mientras se escribe, contraseña de 8+ caracteres con letra y número, confirmación, rol y activar/desactivar cuentas.

Diseño: tema oscuro (fondo carbón, acento violeta/índigo), barra superior fija, cifras resumen y libros en tarjetas con portada de color por género. Los estilos globales están en `src/styles.css` (variables CSS).

Validación en tres barreras:

1. **Angular**: `FormGroup` + `Validators` + validadores propios (ISBN-13, cédula, plazo, libros repetidos, contraseña segura, confirmación). Cada campo muestra su mensaje y *Guardar* queda desactivado mientras el formulario es inválido.
2. **Spring**: `@Valid` + Bean Validation (`@Isbn13`, `@Cedula`, `@Size`, `@Digits`…). El 400 trae el error por campo y el front lo pinta debajo del campo correspondiente (`core/errores.ts`), incluso en filas del `FormArray` (`detalles[1].cantidad`).
3. **PostgreSQL**: `UNIQUE` y `CHECK`. Si una violación llega a la base, `RestriccionesBd` la traduce a 409 (REST) o a SOAP Fault.

## 5. Simulador · Red Nacional de Bibliotecas

```powershell
cd simulador-red-nacional
npm start
```

Abre <http://localhost:4300>. Es una aplicación aparte, con su propio nombre y aspecto, que solo habla
con la Biblioteca por SOAP (su `server.mjs` reenvía `/ws` al puerto 8080; con `BACKEND=http://otro:8080`
se cambia el destino).

- **Consultar libro** por ISBN.
- **Registrar libro**: muestra los errores del SOAP Fault en cada campo. Los botones *Llenar con un ejemplo* / *datos inválidos* sirven para la demostración.
- **Carga masiva CSV**: lotes configurables, barra de progreso, estadísticas (filas, correctas, errores, tiempo total y del servidor, filas por segundo), tabla de filas rechazadas con su línea del archivo, descarga de errores y notificaciones. Hay un CSV de ejemplo con filas buenas y malas.
- **Mensajes SOAP**: cada sobre enviado y recibido, para copiarlo.

## 6. Colección de pruebas

- [`docs/insomnia-biblioteca.json`](docs/insomnia-biblioteca.json): impórtala en Insomnia (*Import › From File*). En el entorno **Local** pon tu `clave` (la de `ADMIN_CLAVE`) y una `fecha_devolucion` entre mañana y 30 días. Ejecuta primero *Login*: las demás peticiones toman el token de su respuesta. Incluye casos 201, 204, 400, 401, 403, 404, 409, el registro de usuarios con cédula, el rollback del préstamo y todos los sobres SOAP (válidos, inválidos y duplicados).
- [`docs/soap/`](docs/soap): los mismos sobres SOAP como `.xml`, para SoapUI o `curl`.

## 7. Organización del código (backend)

```
edu.uio.biblioteca
├── comun/        ApiError, excepciones, ManejadorErroresGlobal (@RestControllerAdvice), RestriccionesBd
├── validacion/   @Cedula, @Isbn13 y sus validadores
├── seguridad/    JwtService, JwtFiltro, PasswordHasher (BCrypt), SesionesActivas, CORS
├── auth/         login, administrador inicial y registro de usuarios (solo ADMIN)
├── autor/  libro/  lector/  prestamo/
│     controller/ (delgado) → service/ (interfaz + Impl, inyección por constructor) → repository/ (interfaz + JDBC)
│     dto/ (Request con Bean Validation, Response) · model/
├── carga/        carga masiva CSV por REST: CargaMasivaController → CargaMasivaService (mismo Bean Validation y Services)
└── soap/         SoapConfig, RedNacionalEndpoint, RegistroRedNacional, FaultConDetalleResolver
```

## 8. Conclusión

> *Esta sección la escribe el estudiante con sus propias palabras: qué aprendió, qué fue lo más difícil
> y qué mejoraría.*
