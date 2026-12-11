// Genera CSV grandes y VÁLIDOS para probar la carga masiva: 5 000, 10 000 y 100 000 filas por cada tabla.
//
//   node docs/csv/generar-csv-masivos.mjs [carpeta-de-salida]
//
// - Cada tamaño usa rangos distintos (nombres, ISBN, cédulas, usuarios), así que se pueden cargar todos
//   los archivos en la misma base sin que choquen entre sí ni con los datos de bd.sql.
// - Orden de carga: autores → libros → lectores → préstamos (los préstamos usan lectores y libros
//   del archivo del MISMO tamaño). Usuarios es independiente.
// - Las fechas de devolución de los préstamos se calculan desde HOY (plazo máximo 30 días):
//   si pasan unas semanas, vuelve a ejecutar este script.

import { mkdirSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';

const salida = resolve(process.argv[2] ?? 'csv-masivos');
mkdirSync(salida, { recursive: true });

const TAMANOS = [5_000, 10_000, 100_000];
// Desplazamiento de cada tamaño para que los rangos no se repitan entre archivos.
const DESPLAZAMIENTO = { 5000: 0, 10000: 5_000, 100000: 15_000 };

const NOMBRES = ['Ana', 'Luis', 'María', 'José', 'Carmen', 'Jorge', 'Lucía', 'Pedro', 'Rosa', 'Andrés', 'Elena', 'Diego',
  'Sofía', 'Pablo', 'Valeria', 'Javier', 'Gabriela', 'Miguel', 'Daniela', 'Carlos', 'Paula', 'Fernando', 'Isabel',
  'Ricardo', 'Andrea', 'Tomás', 'Natalia', 'Héctor', 'Camila', 'Raúl', 'Verónica', 'Esteban', 'Mónica', 'Iván',
  'Patricia', 'Mateo', 'Adriana', 'Sebastián', 'Lorena', 'Emilio', 'Silvia', 'Gustavo', 'Teresa', 'Óscar',
  'Beatriz', 'Marcelo', 'Julia', 'Rodrigo', 'Clara', 'Felipe', 'Inés', 'Hugo', 'Paola', 'Ignacio', 'Rocío',
  'Álvaro', 'Ximena', 'Bruno', 'Alicia', 'Martín'];
const APELLIDOS = ['García', 'Rodríguez', 'Martínez', 'López', 'González', 'Pérez', 'Sánchez', 'Ramírez', 'Torres',
  'Flores', 'Rivera', 'Gómez', 'Díaz', 'Cruz', 'Morales', 'Reyes', 'Ortiz', 'Gutiérrez', 'Chávez', 'Ramos',
  'Herrera', 'Medina', 'Aguilar', 'Vargas', 'Castillo', 'Jiménez', 'Moreno', 'Romero', 'Álvarez', 'Mendoza',
  'Ruiz', 'Vásquez', 'Castro', 'Guzmán', 'Salazar', 'Andrade', 'Paredes', 'Zambrano', 'Benítez', 'Cevallos',
  'Quishpe', 'Villacís', 'Guamán', 'Mejía', 'Carrera', 'Ordóñez', 'Pazmiño', 'Loor', 'Quiroz', 'Espinoza',
  'Navarro', 'Rojas', 'Silva', 'Molina', 'Suárez', 'Delgado', 'Vega', 'Campos', 'Cabrera', 'Ponce'];
const NACIONALIDADES = ['Ecuatoriana', 'Colombiana', 'Peruana', 'Chilena', 'Argentina', 'Mexicana', 'Española',
  'Uruguaya', 'Venezolana', 'Boliviana', 'Cubana', 'Británica', 'Francesa', 'Estadounidense', 'Brasileña'];
const GENEROS = ['NOVELA', 'CUENTO', 'POESIA', 'ENSAYO', 'HISTORIA', 'CIENCIA', 'INFANTIL', 'TECNOLOGIA'];
const PALABRAS = ['Sombras', 'Río', 'Memoria', 'Viento', 'Ciudad', 'Silencio', 'Montaña', 'Fuego', 'Mar', 'Camino',
  'Luz', 'Tiempo', 'Jardín', 'Noche', 'Piedra', 'Espejo', 'Isla', 'Sueño', 'Volcán', 'Bosque'];
const UNIONES = ['de la', 'del', 'en el', 'sobre la', 'bajo el', 'y la', 'entre el', 'tras la'];

/** Nombre completo único para el índice i (60 × 60 × 60 = 216 000 combinaciones, solo letras). */
const nombreUnico = (i) =>
  `${NOMBRES[i % 60]} ${APELLIDOS[Math.floor(i / 60) % 60]} ${APELLIDOS[Math.floor(i / 3600) % 60]}`;

/** ISBN-13 válido: 978 99 + 7 dígitos + dígito de control (pesos 1 y 3). */
function isbn(i) {
  const base = '97899' + String(i).padStart(7, '0');
  const suma = [...base].reduce((s, d, k) => s + Number(d) * (k % 2 ? 3 : 1), 0);
  return base + ((10 - (suma % 10)) % 10);
}

/** Cédula ecuatoriana válida (módulo 10) de una provincia fija; tercer dígito 0. */
function cedula(provincia, i) {
  const base = String(provincia).padStart(2, '0') + '0' + String(i).padStart(6, '0');
  let suma = 0;
  for (let k = 0; k < 9; k++) {
    let d = Number(base[k]) * (k % 2 ? 1 : 2);
    if (d > 9) d -= 9;
    suma += d;
  }
  return base + ((10 - (suma % 10)) % 10);
}

const sinTildes = (t) => t.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
const dia = (n) => new Date(Date.now() + n * 86_400_000).toISOString().slice(0, 10);

function escribir(nombre, encabezado, filas) {
  const celda = (v) => (/[",;\r\n]/.test(String(v)) ? `"${String(v).replace(/"/g, '""')}"` : String(v));
  const texto = '﻿' + [encabezado, ...filas].map((f) => f.map(celda).join(',')).join('\r\n') + '\r\n';
  writeFileSync(join(salida, nombre), texto);
  console.log(`${nombre.padEnd(26)} ${String(filas.length).padStart(7)} filas  ${(Buffer.byteLength(texto) / 1024 / 1024).toFixed(2)} MB`);
}

for (const n of TAMANOS) {
  const d = DESPLAZAMIENTO[n];

  // autor
  const autores = [];
  for (let i = 0; i < n; i++) autores.push([nombreUnico(d + i), NACIONALIDADES[(d + i) % NACIONALIDADES.length]]);
  escribir(`autores-${n}.csv`, ['nombre', 'nacionalidad'], autores);

  // libro (cada libro usa un autor del archivo del mismo tamaño; ejemplares de 5 a 50)
  const libros = [];
  for (let i = 0; i < n; i++) {
    const k = d + i;
    const titulo = `${PALABRAS[k % 20]} ${UNIONES[Math.floor(k / 20) % 8]} ${PALABRAS[Math.floor(k / 160) % 20]} ${k + 1}`;
    libros.push([isbn(k), titulo, autores[i][0], autores[i][1], 1900 + (k % 125), GENEROS[k % 8],
      (5 + (k % 9500) / 100).toFixed(2), 5 + (k % 46)]);
  }
  escribir(`libros-${n}.csv`,
    ['isbn', 'titulo', 'autor', 'nacionalidad_autor', 'anio_publicacion', 'genero', 'precio_reposicion', 'ejemplares'], libros);

  // lector (provincia 03 Cañar: no choca con bd.sql ni con los ejemplos)
  const lectores = [];
  for (let i = 0; i < n; i++) {
    const k = d + i;
    const nombre = NOMBRES[k % 60];
    const apellido = `${APELLIDOS[Math.floor(k / 60) % 60]} ${APELLIDOS[Math.floor(k / 3600) % 60]}`;
    const telefono = k % 4 === 0 ? '' : '09' + String(10_000_000 + (k % 89_999_999)).slice(0, 8);
    lectores.push([cedula(3, k), nombre, apellido, `${sinTildes(nombre)}.${sinTildes(apellido).replace(/ /g, '.')}.${k}@correo.ec`, telefono]);
  }
  escribir(`lectores-${n}.csv`, ['cedula', 'nombre', 'apellido', 'correo', 'telefono'], lectores);

  // prestamo + prestamo_detalle: exactamente n filas (detalles). Cada préstamo tiene 1 a 3 libros distintos y
  // un lector distinto (máximo 3 préstamos activos por lector); cada libro se usa una vez con cantidad 1 o 2.
  const prestamos = [];
  let libro = 0;
  for (let p = 0; prestamos.length < n; p++) {
    const detalles = Math.min(1 + (p % 3), n - prestamos.length);
    const codigo = `P${n}-${String(p + 1).padStart(6, '0')}`;
    const fecha = dia(7 + (p % 22)); // entre 7 y 28 días desde hoy
    for (let j = 0; j < detalles; j++, libro++) {
      prestamos.push([codigo, lectores[p % n][0], fecha, libros[libro % n][0], 1 + ((p + j) % 2)]);
    }
  }
  escribir(`prestamos-${n}.csv`, ['codigo', 'cedula_lector', 'fecha_devolucion', 'isbn', 'cantidad'], prestamos);

  // usuario (provincia 05 Cotopaxi; usuario y cédula únicos; la contraseña se cifra al guardarse)
  const usuarios = [];
  for (let i = 0; i < n; i++) {
    const k = d + i;
    usuarios.push([cedula(5, k), nombreUnico(k), `usuario.${String(k + 1).padStart(6, '0')}`, `Clave${k % 1000}x2026`,
      k % 50 === 0 ? 'ADMIN' : 'BIBLIOTECARIO']);
  }
  escribir(`usuarios-${n}.csv`, ['cedula', 'nombre', 'username', 'password', 'rol'], usuarios);
}
console.log(`\nArchivos en ${salida}`);
