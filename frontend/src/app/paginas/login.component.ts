import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ErrorCampoComponent } from '../compartido/error-campo.component';
import { AuthService } from '../core/auth.service';
import { mensajeError } from '../core/errores';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, ErrorCampoComponent, RouterLink],
  template: `
    <div class="pantalla">
      <div class="brillo b1"></div><div class="brillo b2"></div>
      <section class="panel">
        <form [formGroup]="form" (ngSubmit)="entrar()" novalidate class="tarjeta">
          <span class="logo">
            <svg viewBox="0 0 24 24"><path d="M5 5h5a3 3 0 0 1 3 3v11a2 2 0 0 0-2-2H5zM19 5h-2a2 2 0 0 0-2 2v12a2 2 0 0 1 2-2h2z" /></svg>
          </span>
          <h1>Bienvenido de nuevo</h1>
          <p class="secundario">Ingresa con tu cuenta del personal de la Biblioteca.</p>

          @if (motivo() === 'expirada') {
            <div class="aviso aviso-error">Tu sesión expiró. Vuelve a ingresar.</div>
          } @else if (motivo() === 'inactividad') {
            <div class="aviso aviso-error" role="alert">Tu sesión se cerró por inactividad. Vuelve a ingresar.</div>
          }
          @if (error()) {
            <div class="aviso aviso-error" role="alert">{{ error() }}</div>
          }

          <div class="campo">
            <label for="username">Usuario</label>
            <input id="username" formControlName="username" autocomplete="username"
                   [class.invalido]="form.controls.username.invalid && form.controls.username.touched">
            <app-error-campo [control]="form.controls.username" nombre="El usuario" />
          </div>
          <div class="campo">
            <label for="password">Contraseña</label>
            <input id="password" type="password" formControlName="password" autocomplete="current-password"
                   [class.invalido]="form.controls.password.invalid && form.controls.password.touched">
            <app-error-campo [control]="form.controls.password" nombre="La contraseña" />
          </div>

          <button class="btn" type="submit" [disabled]="form.invalid || enviando()">
            {{ enviando() ? 'Ingresando…' : 'Ingresar' }}
          </button>
          <p class="cambio">¿No tienes cuenta? <a routerLink="/registro">Crear cuenta</a></p>
        </form>
      </section>
    </div>
  `,
  styles: `
    .pantalla { min-height: 100vh; display: grid; place-items: center; position: relative; overflow: hidden; padding: 2rem; }
    .brillo { position: absolute; border-radius: 50%; filter: blur(80px); opacity: .45; pointer-events: none; }
    .b1 { width: 420px; height: 420px; background: var(--acento); top: -120px; right: 10%; }
    .b2 { width: 360px; height: 360px; background: var(--indigo); bottom: -140px; left: 8%; opacity: .3; }
    .panel { position: relative; z-index: 1; width: min(400px, 100%); }
    form {
      padding: 2.2rem 2rem; display: flex; flex-direction: column; gap: 1rem;
      background: rgba(28, 28, 39, .82); backdrop-filter: blur(10px); box-shadow: var(--sombra);
    }
    .logo { width: 46px; height: 46px; border-radius: 13px; display: grid; place-items: center; background: linear-gradient(135deg, var(--acento), var(--indigo)); box-shadow: 0 8px 22px rgba(139, 92, 246, .4); }
    .logo svg { width: 26px; height: 26px; fill: #fff; }
    form > p.secundario { margin: -.6rem 0 .3rem; }
    .cambio { text-align: center; margin: 0; color: var(--texto-2); font-size: .9rem; }
    .cambio a { color: var(--acento-2); font-weight: 600; text-decoration: none; }
    .cambio a:hover { text-decoration: underline; }
    .btn { margin-top: .4rem; padding: .75rem; }
  `,
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  /** ?motivo=expirada cuando el interceptor cerró la sesión por un 401; ?motivo=inactividad tras 20 s sin actividad. */
  readonly motivo = input<string>();

  readonly enviando = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = inject(FormBuilder).nonNullable.group({
    username: ['', [Validators.required, Validators.maxLength(40)]],
    password: ['', [Validators.required, Validators.maxLength(100)]],
  });

  entrar(): void {
    if (this.form.invalid) return;
    this.enviando.set(true);
    this.error.set(null);
    const { username, password } = this.form.getRawValue();
    this.auth.iniciarSesion(username.trim(), password).subscribe({
      next: () => this.router.navigate(['/libros']),
      error: (e: HttpErrorResponse) => {
        this.enviando.set(false);
        this.error.set(e.status === 401 ? 'Usuario o contraseña incorrectos.' : mensajeError(e));
      },
    });
  }
}
