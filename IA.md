# Uso de inteligencia artificial

Este documento declara con transparencia cómo se usó IA en el proyecto. Las secciones marcadas con
**✍️ Completa el estudiante** solo las puede escribir quien hizo el trabajo; no se deben llenar con texto
inventado.

## 1. Herramientas y versión

| Herramienta | Versión / modelo | Uso |
|---|---|---|
| Claude Code (aplicación de escritorio, pestaña Code) | modelo Claude Opus 5.5 (`claude-opus-5-5`) | Generación de código, pruebas en el navegador integrado, documentación |

## 2. Para qué se usó

- **Cambio de tema**: el proyecto partió de un CRM de joyería artesanal y se rehízo por completo como sistema de biblioteca (base de datos, backend, front y simulador nuevos).
- **Base de datos**: diseño de `bd.sql` (tablas, `CHECK`, `UNIQUE`, FK, datos de ejemplo) y el diagrama `docs/modelo-er.svg`.
- **Backend**: capas Controller / Service / Repository, DTO con Bean Validation, `ApiError` y manejador global, JWT, transacción JDBC del préstamo, servicio SOAP con WSDL y SOAP Fault con detalle por campo.
- **Front Angular**: pantallas, formularios reactivos con `FormArray`, validadores de ISBN y cédula, mapeo de errores del servidor a cada campo, nuevo diseño visual (tema oscuro).
- **Registro de usuarios**: pantalla *Usuarios* solo para el administrador, con validación de la cédula en Angular, Spring (`@Cedula`) y PostgreSQL (`UNIQUE` + `CHECK`), y respuesta 403 para los demás roles.
- **Carga masiva CSV en el front principal** (una pestaña por cada tabla: autores, libros, lectores, préstamos con su detalle y usuarios; por REST): lotes, tiempos total/servidor/por lote, filas rechazadas con su línea y notificaciones de error.
- **Simulador** de la Red Nacional de Bibliotecas (consulta, registro, carga masiva CSV con estadísticas).
- **Pruebas**: pruebas unitarias con JUnit, script de pruebas de humo REST/SOAP y revisión de las pantallas en un navegador.
- **Documentación**: README, colección de Insomnia, sobres SOAP de ejemplo y este archivo.

## 3. Prompts usados (copiados tal cual)

1. > del .zip que estamos realizando agrega lo que esta en este pdf lo que le falte en el proyecto y cambia de tema q ya no sea de joyas crea de otra cosa completamente diferente

   (Con el PDF de la rúbrica adjunto. La IA propuso temas y el estudiante eligió **Biblioteca**. También decidió llevar la carga masiva CSV al simulador y quitar las pantallas que no usaban REST.)

2. > en el proyecto quiero que agregres un apartados para el ingreso masivo de datos por csv y eso se guarde en la base de datos mediante soap para clientes y usuarios y también debe de haber estadisticas de cauento se demora en cargar y que salga notificaiones su hay un error en la carga

3. > cambiame el frontend totalmente otro sueño otros colores otra distrubucion de informacion

4. > no tengo el apartado de de registrar usurio ademas quiero que canbeis el front ese no me gusta toma e cuenta que tambien debe de tener la validación e la cedula en el paratdo de registrar

   (La IA preguntó quién puede registrar y el estudiante eligió **solo el administrador**; para el diseño eligió el **tema oscuro moderno**. Después pidió también **Crear cuenta** en la pantalla de ingreso.)

5. > Necesito que integres las siguientes mejoras de seguridad en el proyecto personal que esta nombrado como biblioteca-lp2 […] 1. Hash de contraseñas (Password Hashing) […] 2. Salt de seguridad […] 3. Cierre automático de sesión por inactividad […] 4. Integración y pruebas […] 5. Restricciones importantes

   (La IA cambió PBKDF2 por BCrypt manteniendo el login de las cuentas antiguas, agregó sesiones en el servidor para que el cierre por inactividad y el logout invaliden el token, y el contador de 20 s en el front.)

## 4. Qué generó la IA y qué modificó el estudiante

**Generado por la IA** (y revisado en pruebas):

- Todo el código inicial de backend, front y simulador; `bd.sql`; README; colección de Insomnia.
- Ejemplo concreto: la IA generó `JdbcPrestamoRepository.registrar`, que abre la transacción con `setAutoCommit(false)`, descuenta los ejemplares con `UPDATE … WHERE ejemplares_disponibles >= ?` y hace `rollback()` si una fila no se actualiza.

**✍️ Completa el estudiante.**

> Archivo: src/main/java/edu/uio/biblioteca/validacion/CedulaValidator.javaAntes:

> La IA generó inicialmente una validación genérica con @Pattern de solo 10 dígitos numéricos (^\d{10}$), lo que permitía registrar lectores con números ficticios como 0000000000 o 1234567890.

> Después: Implementé la validación completa del algoritmo oficial de cédula ecuatoriana (verificación de código de provincia entre 01 y 24, tercer dígito menor a 6 y cálculo del dígito verificador módulo 10).

> Motivo: Garantizar que el dominio de lectores cumpla con reglas reales de negocio en Ecuador antes de llegar a la base de datos.

## 5. Errores de la IA detectados y cómo se corrigieron

Errores reales encontrados durante el desarrollo:

| Error de la IA | Cómo se detectó | Corrección |
|---|---|---|
| Tres ISBN del `bd.sql` tenían el dígito de control equivocado (por ejemplo `9789978670012`), así que el propio validador del sistema los habría rechazado. | Se recalculó el dígito de cada ISBN del seed con un script. | Se cambiaron por los correctos (`9789978670019`, `9789561123410`, `9789978770016`). |
| Puso métodos `static` con lógica dentro de la anotación `@interface Isbn13`, cosa que Java no permite. | Error de compilación. | La lógica se movió a la clase `IsbnUtil`. |
| En el formulario de préstamos, al abrir un préstamo nuevo la cantidad de la primera fila del `FormArray` quedaba vacía y *Guardar* no se activaba. El `reset()` del formulario se hacía **después** de crear la fila y la ponía en `null`. | Prueba manual en el navegador. | Se invirtió el orden en `abrirNuevo()`: primero `reset()`, después se crean las filas. |
| El mensaje de stock decía «Solo quedan 1 ejemplares». | Prueba de la transacción con un libro de 1 ejemplar. | Mensaje en singular y plural según la cantidad. |
| Copió `node_modules` excluyendo todas las carpetas `dist`, lo que borró archivos de las dependencias y rompió `ng build`. | `ng build` falló con *Cannot find module … listr2/dist*. | Se reinstalaron las dependencias con `npm ci`. |
| Al probar la pantalla *Usuarios* levantó un segundo backend en el puerto 8081 y un front en el 4210, pero no agregó ese origen a CORS: el login respondía «Error 403» sin explicación. | Prueba en el navegador. | Se añadió el origen en `CORS_ORIGENES` solo para esa prueba; el código no cambió. |
| En la carga CSV de lectores, el error del nombre aparecía como «autor: El nombre solo admite letras». Reutilizó para lectores la tabla que traduce `nombre` → `autor`, que solo vale para libros. | Prueba en el navegador con el CSV de ejemplo. | La traducción de columnas se pasa solo en libros; se añadió `CargaMasivaServiceImplTest` para que no vuelva a pasar. |
| La base `biblioteca` del estudiante estaba vacía (nunca se ejecutó `bd.sql`) y el login solo decía «No se pudo completar la operación en la base de datos». | Captura de pantalla del estudiante. | El backend detecta tablas o columnas faltantes (SQLState 42P01/42703) y responde 503 con «Ejecuta bd.sql y reinicia el backend». |

## 6. Partes hechas sin IA

* **Definición del dominio y reglas de negocio:** Elección del tema de gestión de biblioteca, definición de las entidades principales (`autores`, `libros`, `lectores`, `prestamos`, `usuarios`), las reglas de disponibilidad de ejemplares y la lógica de integración externa con el simulador de la Red Nacional de Bibliotecas.
* **Configuración del entorno local y despliegue:** Creación manual de la base de datos en PostgreSQL (`pgAdmin`), ejecución y verificación del script `bd.sql` desde cero, configuración de variables de entorno locales (`.env`) y levantamiento independiente de los tres servicios (backend en Spring Boot, frontend en Angular y servidor Node.js del simulador SOAP).
* **Datos de prueba y semillas:** Elaboración y ajuste manual de registros reales de libros con códigos ISBN-13 válidos, autores, lectores con cédulas ecuatorianas válidas y archivos `.csv` de ejemplo en `docs/csv/` para probar la carga masiva.
* **Ajustes visuales y documentación final:** Revisión y personalización de los estilos CSS (`frontend/src/styles.css` y `simulador-red-nacional/public/estilos.css`), verificación del modelo entidad-relación (`docs/modelo-er.svg`) frente al esquema SQL y redacción de la conclusión final del `README.md` basada en la experiencia real de desarrollo.