/** Contratos del API REST /api/v1 (los mismos nombres que los DTO de Spring). */

export interface ApiError {
  fecha: string;
  estado: number;
  error: string;
  mensaje: string;
  ruta: string;
  errores: Record<string, string>;
}

export interface Sesion {
  token: string;
  expira: string;
  username: string;
  nombre: string;
  rol: string;
  /** Segundos sin actividad tras los que se cierra la sesión (lo define el backend). */
  inactividadSegundos: number;
}

export interface Autor {
  id: number;
  nombre: string;
  nacionalidad: string;
  totalLibros: number;
}

export interface Libro {
  id: number;
  isbn: string;
  titulo: string;
  autorId: number;
  autorNombre: string;
  anioPublicacion: number;
  genero: string;
  precioReposicion: number;
  ejemplaresTotal: number;
  ejemplaresDisponibles: number;
  origen: 'BIBLIOTECA' | 'RED_NACIONAL';
  creadoEn: string;
}

export interface LibroRequest {
  isbn: string;
  titulo: string;
  autorId: number;
  anioPublicacion: number;
  genero: string;
  precioReposicion: number;
  ejemplaresTotal: number;
}

export interface Lector {
  id: number;
  cedula: string;
  nombre: string;
  apellido: string;
  correo: string;
  telefono: string | null;
  fechaRegistro: string;
  prestamosActivos: number;
}

export interface Prestamo {
  id: number;
  lectorId: number;
  lectorNombre: string;
  lectorCedula: string;
  fechaPrestamo: string;
  fechaDevolucionPrevista: string;
  fechaDevolucionReal: string | null;
  estado: 'ACTIVO' | 'DEVUELTO';
  multa: number;
  vencido: boolean;
  detalles: { libroId: number; isbn: string; titulo: string; cantidad: number }[];
}

export interface PrestamoRequest {
  lectorId: number;
  fechaDevolucionPrevista: string;
  detalles: { libroId: number; cantidad: number }[];
}

export interface Usuario {
  id: number;
  cedula: string;
  username: string;
  nombre: string;
  rol: 'ADMIN' | 'BIBLIOTECARIO';
  activo: boolean;
  tieneClave: boolean;
  creadoEn: string;
}

export interface UsuarioRequest {
  cedula: string;
  nombre: string;
  username: string;
  password: string;
  rol: string;
}

export interface ResultadoFila {
  fila: number;
  correcto: boolean;
  id: number | null;
  mensaje: string | null;
  errores: Record<string, string>;
}

export interface ResultadoCarga {
  recibidas: number;
  correctas: number;
  errores: number;
  tiempoServidorMs: number;
  resultados: ResultadoFila[];
}

export interface Pagina<T> {
  contenido: T[];
  total: number;
}

/** El mismo catálogo que el CHECK ck_libro_genero de bd.sql. */
export const GENEROS: { valor: string; nombre: string }[] = [
  { valor: 'NOVELA', nombre: 'Novela' },
  { valor: 'CUENTO', nombre: 'Cuento' },
  { valor: 'POESIA', nombre: 'Poesía' },
  { valor: 'ENSAYO', nombre: 'Ensayo' },
  { valor: 'HISTORIA', nombre: 'Historia' },
  { valor: 'CIENCIA', nombre: 'Ciencia' },
  { valor: 'INFANTIL', nombre: 'Infantil' },
  { valor: 'TECNOLOGIA', nombre: 'Tecnología' },
];

export function nombreGenero(valor: string): string {
  return GENEROS.find(g => g.valor === valor)?.nombre ?? valor;
}
