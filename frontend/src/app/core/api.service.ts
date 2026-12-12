import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Autor, Lector, Libro, LibroRequest, Pagina, Prestamo, PrestamoRequest, ResultadoCarga, Usuario, UsuarioRequest } from './modelos';

const API = '/api/v1';

/** Todas las pantallas hablan con el backend solo por aquí: REST bajo /api/v1 con JWT. */

@Injectable({ providedIn: 'root' })
export class LibroService {
  private readonly http = inject(HttpClient);

  listar(q: string, genero: string, pagina: number, tamano: number): Observable<Pagina<Libro>> {
    let params = new HttpParams().set('pagina', pagina).set('tamano', tamano);
    if (q.trim()) params = params.set('q', q.trim());
    if (genero) params = params.set('genero', genero);
    return this.http.get<Libro[]>(`${API}/libros`, { params, observe: 'response' }).pipe(
      map(r => ({ contenido: r.body ?? [], total: Number(r.headers.get('X-Total-Count') ?? 0) }))
    );
  }

  /** Para los selects (préstamos): la primera página grande de libros. */
  todos(): Observable<Libro[]> {
    return this.listar('', '', 0, 100).pipe(map(p => p.contenido));
  }

  crear(datos: LibroRequest): Observable<Libro> {
    return this.http.post<Libro>(`${API}/libros`, datos);
  }

  actualizar(id: number, datos: LibroRequest): Observable<Libro> {
    return this.http.put<Libro>(`${API}/libros/${id}`, datos);
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/libros/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class AutorService {
  private readonly http = inject(HttpClient);

  listar(): Observable<Autor[]> {
    return this.http.get<Autor[]>(`${API}/autores`);
  }

  crear(datos: { nombre: string; nacionalidad: string }): Observable<Autor> {
    return this.http.post<Autor>(`${API}/autores`, datos);
  }
}

@Injectable({ providedIn: 'root' })
export class LectorService {
  private readonly http = inject(HttpClient);

  listar(q = ''): Observable<Lector[]> {
    const params = q.trim() ? new HttpParams().set('q', q.trim()) : undefined;
    return this.http.get<Lector[]>(`${API}/lectores`, { params });
  }

  crear(datos: Omit<Lector, 'id' | 'fechaRegistro' | 'prestamosActivos'>): Observable<Lector> {
    return this.http.post<Lector>(`${API}/lectores`, datos);
  }
}

/** Carga masiva desde CSV: cada llamada envía un lote (máximo 500 filas). */
@Injectable({ providedIn: 'root' })
export class CargaService {
  private readonly http = inject(HttpClient);

  enviar(tipo: 'autores' | 'libros' | 'lectores' | 'prestamos' | 'usuarios', filas: object[]): Observable<ResultadoCarga> {
    return this.http.post<ResultadoCarga>(`${API}/carga/${tipo}`, filas);
  }
}

/** Solo para administradores: el backend responde 403 a los demás. */
@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private readonly http = inject(HttpClient);

  listar(): Observable<Usuario[]> {
    return this.http.get<Usuario[]>(`${API}/usuarios`);
  }

  registrar(datos: UsuarioRequest): Observable<Usuario> {
    return this.http.post<Usuario>(`${API}/usuarios`, datos);
  }

  cambiarActivo(id: number, activo: boolean): Observable<Usuario> {
    return this.http.patch<Usuario>(`${API}/usuarios/${id}/activo`, { activo });
  }
}

@Injectable({ providedIn: 'root' })
export class PrestamoService {
  private readonly http = inject(HttpClient);

  listar(estado: string): Observable<Prestamo[]> {
    const params = estado ? new HttpParams().set('estado', estado) : undefined;
    return this.http.get<Prestamo[]>(`${API}/prestamos`, { params });
  }

  registrar(datos: PrestamoRequest): Observable<Prestamo> {
    return this.http.post<Prestamo>(`${API}/prestamos`, datos);
  }

  devolver(id: number): Observable<Prestamo> {
    return this.http.post<Prestamo>(`${API}/prestamos/${id}/devolucion`, null);
  }
}
