import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';

/** Marco de las pantallas internas: barra superior con la navegación y el usuario. */
@Component({
  selector: 'app-marco',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <header class="barra">
      <div class="interior">
        <a class="marca" routerLink="/libros">
          <span class="logo">
            <svg viewBox="0 0 24 24"><path d="M5 5h5a3 3 0 0 1 3 3v11a2 2 0 0 0-2-2H5zM19 5h-2a2 2 0 0 0-2 2v12a2 2 0 0 1 2-2h2z" /></svg>
          </span>
          Biblioteca
        </a>

        <nav>
          <a routerLink="/libros" routerLinkActive="activo">Catálogo</a>
          <a routerLink="/prestamos" routerLinkActive="activo">Préstamos</a>
          <a routerLink="/lectores" routerLinkActive="activo">Lectores</a>
          <a routerLink="/autores" routerLinkActive="activo">Autores</a>
          <a routerLink="/carga" routerLinkActive="activo">Carga CSV</a>
          @if (esAdmin()) {
            <a routerLink="/usuarios" routerLinkActive="activo">Usuarios</a>
          }
        </nav>

        <div class="usuario">
          <div class="datos">
            <strong>{{ auth.usuario()?.nombre }}</strong>
            <span class="etiqueta" [class.etq-violeta]="esAdmin()" [class.etq-gris]="!esAdmin()">
              {{ esAdmin() ? 'Administrador' : 'Bibliotecario' }}
            </span>
          </div>
          <div class="avatar">{{ inicial() }}</div>
          <button class="salir" type="button" (click)="auth.cerrarSesion()" title="Cerrar sesión" aria-label="Cerrar sesión">
            <svg viewBox="0 0 24 24"><path d="M15 4h4v16h-4M10 8l-4 4 4 4M6 12h10" /></svg>
          </button>
        </div>
      </div>
    </header>

    <main class="contenido">
      <router-outlet />
    </main>
  `,
  styles: `
    .barra {
      position: sticky; top: 0; z-index: 20;
      background: rgba(17, 17, 24, .78); backdrop-filter: blur(12px);
      border-bottom: 1px solid var(--borde);
    }
    .interior { max-width: 1240px; margin: 0 auto; padding: .75rem 1.5rem; display: flex; align-items: center; gap: 2rem; }
    .marca { display: flex; align-items: center; gap: .6rem; color: var(--texto); text-decoration: none; font-weight: 700; font-size: 1.05rem; }
    .logo { width: 34px; height: 34px; border-radius: 10px; display: grid; place-items: center; background: linear-gradient(135deg, var(--acento), var(--indigo)); box-shadow: 0 6px 16px rgba(139, 92, 246, .35); }
    .logo svg { width: 20px; height: 20px; fill: #fff; }
    nav { display: flex; gap: .25rem; flex: 1; background: var(--panel); border: 1px solid var(--borde); padding: .25rem; border-radius: 12px; width: fit-content; flex: 0 1 auto; }
    nav a { color: var(--texto-2); text-decoration: none; font-weight: 600; font-size: .88rem; padding: .45rem .9rem; border-radius: 9px; transition: background .15s, color .15s; }
    nav a:hover { color: var(--texto); background: var(--panel-2); }
    nav a.activo { color: #fff; background: linear-gradient(135deg, rgba(139, 92, 246, .9), rgba(99, 102, 241, .9)); }
    .usuario { margin-left: auto; display: flex; align-items: center; gap: .7rem; }
    .datos { display: flex; flex-direction: column; align-items: flex-end; line-height: 1.25; gap: .15rem; }
    .datos strong { font-size: .88rem; }
    .avatar { width: 36px; height: 36px; border-radius: 50%; display: grid; place-items: center; font-weight: 700; background: var(--panel-3); border: 1px solid var(--borde-2); color: var(--acento-2); }
    .salir { background: var(--panel-2); border: 1px solid var(--borde); color: var(--texto-2); cursor: pointer; width: 36px; height: 36px; border-radius: 10px; display: grid; place-items: center; }
    .salir:hover { color: var(--rojo); border-color: rgba(248, 113, 113, .4); }
    .salir svg { width: 18px; height: 18px; fill: none; stroke: currentColor; stroke-width: 1.8; stroke-linecap: round; stroke-linejoin: round; }
    .contenido { max-width: 1240px; margin: 0 auto; padding: 2rem 1.5rem 3rem; }
    @media (max-width: 900px) {
      .interior { flex-wrap: wrap; gap: .8rem; }
      nav { order: 3; width: 100%; overflow-x: auto; flex-basis: 100%; }
      .datos { display: none; }
    }
  `,
})
export class MarcoComponent {
  readonly auth = inject(AuthService);
  readonly esAdmin = computed(() => this.auth.usuario()?.rol === 'ADMIN');

  inicial(): string {
    return (this.auth.usuario()?.nombre ?? '?').charAt(0).toUpperCase();
  }
}
