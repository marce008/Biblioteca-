import { HttpClient } from '@angular/common/http';
import { DOCUMENT } from '@angular/common';
import { Injectable, NgZone, effect, inject, untracked } from '@angular/core';
import { AuthService } from './auth.service';

/** Interacciones que cuentan como actividad del usuario. */
export const EVENTOS_ACTIVIDAD = ['mousemove', 'mousedown', 'click', 'keydown', 'scroll', 'wheel', 'touchstart'] as const;
/** Cada cuánto, como máximo, se avisa al backend que la sesión sigue en uso. */
const AVISO_SERVIDOR_MS = 5000;

/**
 * Cierra la sesión tras {@link AuthService.inactividadSegundos} (20 s) sin interacción del usuario.
 *
 * - Mientras hay sesión escucha mouse, clics, teclado, desplazamiento y toques; cada uno reinicia el contador.
 * - Si el contador llega a cero: cierra la sesión (también en el backend) y vuelve al login con el aviso.
 * - Las pestañas en segundo plano pueden retrasar los temporizadores; por eso, antes de reiniciar el contador y
 *   al volver a la pestaña, se compara con la hora de la última actividad y se cierra si ya pasó el límite.
 * - Avisa al backend (POST /auth/actividad) como máximo cada 5 s mientras hay interacción, para que el servidor
 *   también rechace el token si la sesión queda inactiva.
 *
 * Los eventos se escuchan fuera de la zona de Angular: mover el mouse no dispara detección de cambios.
 */
@Injectable({ providedIn: 'root' })
export class InactividadService {
  private readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);
  private readonly zona = inject(NgZone);
  private readonly documento = inject(DOCUMENT);

  private temporizador: ReturnType<typeof setTimeout> | null = null;
  private ultimoAviso = 0;
  private activo = false;

  private readonly alInteractuar = () => this.registrarActividad();
  private readonly alCambiarVisibilidad = () => {
    if (this.documento.visibilityState === 'visible') {
      this.comprobarVencimiento();
    }
  };

  constructor() {
    // Se enciende al iniciar sesión y se apaga al cerrarla, sin que cada pantalla tenga que hacer nada.
    effect(() => {
      const conSesion = this.auth.autenticado();
      untracked(() => (conSesion ? this.iniciar() : this.detener()));
    });
  }

  private iniciar(): void {
    if (this.activo) {
      return;
    }
    this.activo = true;
    this.ultimoAviso = Date.now();
    this.zona.runOutsideAngular(() => {
      for (const evento of EVENTOS_ACTIVIDAD) {
        // capture: el evento "scroll" no burbujea; así también cuenta el desplazamiento dentro de tablas y paneles.
        this.documento.addEventListener(evento, this.alInteractuar, { capture: true, passive: true });
      }
      this.documento.addEventListener('visibilitychange', this.alCambiarVisibilidad);
    });
    // Si se recargó la página se respeta la última actividad guardada; si no, empieza ahora.
    if (!this.comprobarVencimiento()) {
      this.programar(this.restante());
    }
  }

  private detener(): void {
    if (!this.activo) {
      return;
    }
    this.activo = false;
    for (const evento of EVENTOS_ACTIVIDAD) {
      this.documento.removeEventListener(evento, this.alInteractuar, { capture: true });
    }
    this.documento.removeEventListener('visibilitychange', this.alCambiarVisibilidad);
    this.limpiar();
  }

  private registrarActividad(): void {
    if (!this.activo || this.comprobarVencimiento()) {
      return; // ya venció: esta interacción llegó tarde y no revive la sesión
    }
    const ahora = Date.now();
    this.auth.marcarActividad(ahora);
    this.programar(this.limiteMs());
    if (ahora - this.ultimoAviso >= AVISO_SERVIDOR_MS) {
      this.ultimoAviso = ahora;
      this.http.post('/api/v1/auth/actividad', null).subscribe({ error: () => undefined });
    }
  }

  /** Cierra la sesión si ya pasaron los segundos de inactividad. Devuelve true si la cerró. */
  private comprobarVencimiento(): boolean {
    if (this.restante() > 0) {
      return false;
    }
    this.vencer();
    return true;
  }

  private programar(ms: number): void {
    this.limpiar();
    this.temporizador = setTimeout(() => this.vencer(), ms);
  }

  private vencer(): void {
    this.limpiar();
    // De vuelta en la zona de Angular: cambia la sesión y navega al login.
    this.zona.run(() => this.auth.cerrarSesion('inactividad'));
  }

  private limpiar(): void {
    if (this.temporizador !== null) {
      clearTimeout(this.temporizador);
      this.temporizador = null;
    }
  }

  private limiteMs(): number {
    return this.auth.inactividadSegundos * 1000;
  }

  private restante(): number {
    const ultima = this.auth.ultimaActividad() || Date.now();
    return this.limiteMs() - (Date.now() - ultima);
  }
}
