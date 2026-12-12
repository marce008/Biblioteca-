import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { Sesion } from './modelos';

const CLAVE = 'biblioteca.sesion';
/** Momento (ms) de la última interacción del usuario; sirve para no revivir una sesión inactiva al recargar. */
const CLAVE_ACTIVIDAD = 'biblioteca.actividad';
/** Valor por defecto si el backend no informa los segundos de inactividad. */
export const INACTIVIDAD_SEGUNDOS = 20;

export type MotivoCierre = 'expirada' | 'inactividad';

/** Guarda el JWT en sessionStorage (se borra al cerrar la pestaña). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly sesion = signal<Sesion | null>(this.leer());

  readonly usuario = computed(() => this.sesion());
  readonly autenticado = computed(() => this.sesion() !== null);

  get token(): string | null {
    return this.sesion()?.token ?? null;
  }

  /** Segundos sin interacción tras los que se cierra la sesión. */
  get inactividadSegundos(): number {
    return this.sesion()?.inactividadSegundos || INACTIVIDAD_SEGUNDOS;
  }

  iniciarSesion(username: string, password: string): Observable<Sesion> {
    return this.http.post<Sesion>('/api/v1/auth/login', { username, password }).pipe(
      tap(s => {
        sessionStorage.setItem(CLAVE, JSON.stringify(s));
        this.marcarActividad();
        this.sesion.set(s);
      })
    );
  }

  /**
   * Cierra la sesión: avisa al backend para que el token deje de valer (aunque alguien lo haya copiado),
   * borra las credenciales guardadas y vuelve al login. Con un motivo, el login muestra el aviso.
   */
  cerrarSesion(motivo?: MotivoCierre): void {
    const token = this.token;
    if (token && motivo !== 'expirada') {
      // Si el servidor ya la dio por cerrada responde 401; no importa, el resultado es el mismo.
      this.http.post('/api/v1/auth/logout', null, { headers: { Authorization: `Bearer ${token}` } })
        .subscribe({ error: () => undefined });
    }
    sessionStorage.removeItem(CLAVE);
    sessionStorage.removeItem(CLAVE_ACTIVIDAD);
    this.sesion.set(null);
    this.router.navigate(['/login'], motivo ? { queryParams: { motivo } } : {});
  }

  /** Lo llama el vigilante de inactividad en cada interacción (y el login al entrar). */
  marcarActividad(momento = Date.now()): void {
    sessionStorage.setItem(CLAVE_ACTIVIDAD, String(momento));
  }

  ultimaActividad(): number {
    return Number(sessionStorage.getItem(CLAVE_ACTIVIDAD)) || 0;
  }

  private leer(): Sesion | null {
    try {
      const s = JSON.parse(sessionStorage.getItem(CLAVE) ?? 'null') as Sesion | null;
      if (!s || new Date(s.expira).getTime() <= Date.now()) {
        return null;
      }
      // Al recargar la página: si ya pasó el tiempo de inactividad, la sesión no se recupera.
      const limite = (s.inactividadSegundos || INACTIVIDAD_SEGUNDOS) * 1000;
      if (Date.now() - this.ultimaActividad() >= limite) {
        sessionStorage.removeItem(CLAVE);
        sessionStorage.removeItem(CLAVE_ACTIVIDAD);
        return null;
      }
      return s;
    } catch {
      return null;
    }
  }
}
