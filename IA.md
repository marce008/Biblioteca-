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

4. > no tengo el apartado de de registrar usurio ademas quiero que canbeis el front ese no me gusta toma e cunta que tabein debe de tener la validaciond e la cedula en el paratdo de registrar

   (La IA preguntó quién puede registrar y el estudiante eligió **solo el administrador**; para el diseño eligió el **tema oscuro moderno**. Después pidió también **Crear cuenta** en la pantalla de ingreso.)

5. > tanbein debe de hacer un apartado para que se peuda subir los archivos csv con las estdatisticas de cuanto tiempo se demore en subir a la base de datos tomando en cuenta que debe de slir notificafiones cuando exita un error en la carga de datos

6. > recusar que la craga de los archivos cdv deben de ser para cada tabla de la base de datos

## 4. Qué generó la IA y qué modificó el estudiante

**Generado por la IA** (y revisado en pruebas):

- Todo el código inicial de backend, front y simulador; `bd.sql`; README; colección de Insomnia.
- Ejemplo concreto: la IA generó `JdbcPrestamoRepository.registrar`, que abre la transacción con `setAutoCommit(false)`, descuenta los ejemplares con `UPDATE … WHERE ejemplares_disponibles >= ?` y hace `rollback()` si una fila no se actualiza.

**✍️ Completa el estudiante.** Describe al menos un cambio que hiciste tú sobre el código generado: qué
archivo, qué estaba antes, qué pusiste y por qué. Ejemplo de formato:

> *Archivo:* … *Antes:* … *Después:* … *Motivo:* …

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

**✍️ Completa el estudiante.** Indica qué partes hiciste o decidiste sin ayuda de la IA (por ejemplo:
pruebas manuales, elección del tema, ajustes de diseño, datos de ejemplo, la conclusión del README).
