/** Lectura de CSV (RFC 4180): comillas, separador , ; o tabulación, y número de línea de cada fila. */

export interface Columna {
  campo: string;
  obligatoria: boolean;
  /** Nombres aceptados en el encabezado (sin tildes, minúsculas, sin espacios ni guiones). */
  alias: string[];
}

export const COLUMNAS_LIBRO: Columna[] = [
  { campo: 'isbn', obligatoria: true, alias: ['isbn', 'isbn13'] },
  { campo: 'titulo', obligatoria: true, alias: ['titulo', 'title'] },
  { campo: 'autor', obligatoria: true, alias: ['autor', 'author'] },
  { campo: 'nacionalidadAutor', obligatoria: false, alias: ['nacionalidadautor', 'nacionalidad', 'pais'] },
  { campo: 'anioPublicacion', obligatoria: true, alias: ['aniopublicacion', 'anio', 'ano', 'year'] },
  { campo: 'genero', obligatoria: true, alias: ['genero', 'categoria'] },
  { campo: 'precioReposicion', obligatoria: true, alias: ['precioreposicion', 'precio', 'valor'] },
  { campo: 'ejemplares', obligatoria: true, alias: ['ejemplares', 'ejemplarestotal', 'cantidad', 'copias'] },
];

export const COLUMNAS_LECTOR: Columna[] = [
  { campo: 'cedula', obligatoria: true, alias: ['cedula', 'ci', 'identificacion'] },
  { campo: 'nombre', obligatoria: true, alias: ['nombre', 'nombres'] },
  { campo: 'apellido', obligatoria: true, alias: ['apellido', 'apellidos'] },
  { campo: 'correo', obligatoria: true, alias: ['correo', 'email', 'mail'] },
  { campo: 'telefono', obligatoria: false, alias: ['telefono', 'celular', 'movil'] },
];

export const COLUMNAS_AUTOR: Columna[] = [
  { campo: 'nombre', obligatoria: true, alias: ['nombre', 'autor', 'nombreautor'] },
  { campo: 'nacionalidad', obligatoria: true, alias: ['nacionalidad', 'pais'] },
];

/** Cada fila es una línea de prestamo_detalle; las filas con el mismo código forman un préstamo. */
export const COLUMNAS_PRESTAMO: Columna[] = [
  { campo: 'codigo', obligatoria: true, alias: ['codigo', 'prestamo', 'grupo'] },
  { campo: 'cedulaLector', obligatoria: true, alias: ['cedulalector', 'cedula', 'lector'] },
  { campo: 'fechaDevolucion', obligatoria: true, alias: ['fechadevolucion', 'fechadevolucionprevista', 'devolucion', 'fecha'] },
  { campo: 'isbn', obligatoria: true, alias: ['isbn', 'libro'] },
  { campo: 'cantidad', obligatoria: true, alias: ['cantidad', 'ejemplares'] },
];

export const COLUMNAS_USUARIO: Columna[] = [
  { campo: 'cedula', obligatoria: true, alias: ['cedula', 'ci'] },
  { campo: 'nombre', obligatoria: true, alias: ['nombre', 'nombrecompleto'] },
  { campo: 'username', obligatoria: true, alias: ['username', 'usuario'] },
  { campo: 'password', obligatoria: true, alias: ['password', 'contrasena', 'clave'] },
  { campo: 'rol', obligatoria: false, alias: ['rol'] },
];

export type FilaCsv = { fila: number } & Record<string, string | number>;

export interface CsvLeido {
  filas: FilaCsv[];
  faltantes: string[];
  separador: string;
}

/** UTF-8 y, si no lo es, Windows-1252 (lo que suele guardar Excel en español). */
export function decodificar(buffer: ArrayBuffer): string {
  try {
    return new TextDecoder('utf-8', { fatal: true }).decode(buffer);
  } catch {
    return new TextDecoder('windows-1252').decode(buffer);
  }
}

const normalizar = (t: string) => t.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().replace(/[^a-z0-9]/g, '');

function detectarSeparador(texto: string): string {
  const conteo: Record<string, number> = { ',': 0, ';': 0, '\t': 0 };
  let comillas = false;
  for (const c of texto) {
    if (c === '"') comillas = !comillas;
    else if (!comillas && c === '\n') break;
    else if (!comillas && c in conteo) conteo[c]++;
  }
  const [mejor, veces] = Object.entries(conteo).sort((a, b) => b[1] - a[1])[0];
  return veces > 0 ? mejor : ',';
}

export function leerCsv(textoOriginal: string, columnas: Columna[]): CsvLeido {
  const t = textoOriginal.replace(/^﻿/, '');
  const sep = detectarSeparador(t);
  const registros: { linea: number; valores: string[] }[] = [];
  let campo = '';
  let fila: string[] = [];
  let comillas = false;
  let linea = 1;
  let inicio = 1;

  const cerrar = () => {
    fila.push(campo);
    if (fila.some(v => v.trim() !== '')) registros.push({ linea: inicio, valores: fila });
    fila = [];
    campo = '';
  };

  for (let i = 0; i < t.length; i++) {
    const c = t[i];
    if (comillas) {
      if (c === '"') {
        if (t[i + 1] === '"') { campo += '"'; i++; } else comillas = false;
      } else {
        if (c === '\n') linea++;
        campo += c;
      }
    } else if (c === '"' && campo === '') comillas = true;
    else if (c === sep) { fila.push(campo); campo = ''; }
    else if (c === '\n') { cerrar(); linea++; inicio = linea; }
    else if (c !== '\r') campo += c;
  }
  if (comillas) throw new Error(`Hay comillas sin cerrar a partir de la línea ${inicio}.`);
  if (campo !== '' || fila.length) cerrar();

  const [encabezado, ...resto] = registros;
  if (!encabezado) throw new Error('El archivo está vacío.');
  const nombres = encabezado.valores.map(v => normalizar(v.trim()));
  const posiciones: Record<string, number> = {};
  const faltantes: string[] = [];
  for (const col of columnas) {
    posiciones[col.campo] = nombres.findIndex(n => col.alias.includes(n));
    if (posiciones[col.campo] === -1 && col.obligatoria) faltantes.push(col.campo);
  }
  const filas = resto.map(f => {
    const r: FilaCsv = { fila: f.linea };
    for (const col of columnas) {
      const p = posiciones[col.campo];
      r[col.campo] = p >= 0 ? (f.valores[p] ?? '').trim() : '';
    }
    return r;
  });
  return { filas, faltantes, separador: sep === '\t' ? 'tabulación' : sep };
}

export function escribirCsv(filas: (string | number)[][]): string {
  const celda = (v: string | number) => (/[",;\r\n]/.test(String(v)) ? `"${String(v).replace(/"/g, '""')}"` : String(v));
  return '﻿' + filas.map(f => f.map(celda).join(',')).join('\r\n') + '\r\n';
}
