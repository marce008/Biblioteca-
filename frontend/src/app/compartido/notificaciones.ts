import { Component, Injectable, inject, signal } from '@angular/core';

interface Aviso {
  id: number;
  texto: string;
  tipo: 'ok' | 'error';
}

@Injectable({ providedIn: 'root' })
export class Notificaciones {
  private siguiente = 1;
  readonly avisos = signal<Aviso[]>([]);

  ok(texto: string): void {
    this.mostrar(texto, 'ok');
  }

  error(texto: string): void {
    this.mostrar(texto, 'error');
  }

  private mostrar(texto: string, tipo: Aviso['tipo']): void {
    const id = this.siguiente++;
    this.avisos.update(a => [...a, { id, texto, tipo }]);
    setTimeout(() => this.avisos.update(a => a.filter(x => x.id !== id)), tipo === 'error' ? 6000 : 3500);
  }
}

@Component({
  selector: 'app-notificaciones',
  template: `
    <div class="notificaciones" aria-live="polite">
      @for (a of servicio.avisos(); track a.id) {
        <div class="notificacion" [class.error]="a.tipo === 'error'">{{ a.texto }}</div>
      }
    </div>
  `,
})
export class NotificacionesComponent {
  readonly servicio = inject(Notificaciones);
}
