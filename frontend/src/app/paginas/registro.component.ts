import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { ErrorCampoComponent } from '../compartido/error-campo.component';
import { AuthService } from '../core/auth.service';
import { aplicarErroresServidor } from '../core/errores';
import { Usuario } from '../core/modelos';
import { cedula, claveSegura, clavesIguales, provinciaDeCedula } from '../core/validadores';

/** Crear cuenta desde la pantalla de ingreso. La cuenta nace como BIBLIOTECARIO (el backend no acepta rol aquí). */
@Component({
  selector: 'app-registro',
  imports: [ReactiveFormsModule, ErrorCampoComponent, RouterLink],
  template: `
    <div class="pantalla">
      <div class="brillo b1"></div><div class="brillo b2"></div>
      <section class="panel">
        <form [formGroup]="form" (ngSubmit)="registrar()" novalidate class="tarjeta">
          <span class="logo">
            <svg viewBox="0 0 24 24"><path d="M5 5h5a3 3 0 0 1 3 3v11a2 2 0 0 0-2-2H5zM19 5h-2a2 2 0 0 0-2 2v12a2 2 0 0 1 2-2h2z" /></svg>
          </span>
          <h1>Crear cuenta</h1>
          <p class="secundario">Regístrate como bibliotecario. La cédula se valida con su dígito verificador.</p>

          @if (error()) { <div class="aviso aviso-error" role="alert">{{ error() }}</div> }

          <div class="campo">
            <label for="cedula">Cédula *</label>
            <input id="cedula" formControlName="cedula" inputmode="numeric" maxlength="10" placeholder="10 dígitos"
                   autocomplete="off" (input)="soloDigitos()"
                   [class.invalido]="mal('cedula')" [class.valido]="cedulaOk()">
            <app-error-campo [control]="form.controls.cedula" nombre="La cédula" />
            @if (cedulaOk()) {
              <span class="ayuda ok">✓ Cédula válida · {{ provincia() }}</span>
            }
          </div>

          <div class="campo">
            <label for="nombre">Nombre completo *</label>
            <input id="nombre" formControlName="nombre" autocomplete="name" [class.invalido]="mal('nombre')">
            <app-error-campo [control]="form.controls.nombre" nombre="El nombre" />
          </div>

          <div class="campo">
            <label for="username">Usuario *</label>
            <input id="username" formControlName="username" autocomplete="username" [class.invalido]="mal('username')">
            <app-error-campo [control]="form.controls.username" nombre="El usuario" />
          </div>

          <div class="rejilla">
            <div class="campo">
              <label for="password">Contraseña *</label>
              <input id="password" type="password" formControlName="password" autocomplete="new-password" [class.invalido]="mal('password')">
              <app-error-campo [control]="form.controls.password" nombre="La contraseña" />
            </div>
            <div class="campo">
              <label for="confirmacion">Repite la contraseña *</label>
              <input id="confirmacion" type="password" formControlName="confirmacion" autocomplete="new-password"
                     [class.invalido]="mal('confirmacion') || distinta()">
              <app-error-campo [control]="form.controls.confirmacion" nombre="La confirmación" />
              @if (distinta()) { <span class="error-campo">Las contraseñas no coinciden.</span> }
            </div>
          </div>
          <span class="ayuda">Mínimo 8 caracteres, con al menos una letra y un número.</span>

          <button class="btn" type="submit" [disabled]="form.invalid || enviando()">
            {{ enviando() ? 'Creando cuenta…' : 'Crear cuenta' }}
          </button>
          <p class="cambio">¿Ya tienes cuenta? <a routerLink="/login">Ingresar</a></p>
        </form>
      </section>
    </div>
  `,
  styles: `
    .pantalla { min-height: 100vh; display: grid; place-items: center; position: relative; overflow: hidden; padding: 2rem; }
    .brillo { position: absolute; border-radius: 50%; filter: blur(80px); opacity: .45; pointer-events: none; }
    .b1 { width: 420px; height: 420px; background: var(--acento); top: -120px; right: 10%; }
    .b2 { width: 360px; height: 360px; background: var(--indigo); bottom: -140px; left: 8%; opacity: .3; }
    .panel { position: relative; z-index: 1; width: min(480px, 100%); }
    form {
      padding: 2.2rem 2rem; display: flex; flex-direction: column; gap: 1rem;
      background: rgba(28, 28, 39, .82); backdrop-filter: blur(10px); box-shadow: var(--sombra);
    }
    .logo { width: 46px; height: 46px; border-radius: 13px; display: grid; place-items: center; background: linear-gradient(135deg, var(--acento), var(--indigo)); box-shadow: 0 8px 22px rgba(139, 92, 246, .4); }
    .logo svg { width: 26px; height: 26px; fill: #fff; }
    form > p.secundario { margin: -.6rem 0 .3rem; }
    .rejilla { margin: 0; }
    form > .ayuda { margin-top: -.6rem; }
    .btn { margin-top: .2rem; padding: .75rem; }
    .cambio { text-align: center; margin: 0; color: var(--texto-2); font-size: .9rem; }
    .cambio a { color: var(--acento-2); font-weight: 600; text-decoration: none; }
    .cambio a:hover { text-decoration: underline; }
  `,
})
export class RegistroComponent {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly enviando = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = inject(FormBuilder).nonNullable.group({
    cedula: ['', [Validators.required, cedula]],
    nombre: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(120), Validators.pattern(/^[\p{L} '-]+$/u)]],
    username: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{3,50}$/)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72), claveSegura]],
    confirmacion: ['', Validators.required],
  }, { validators: clavesIguales });

  mal(campo: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[campo];
    return c.invalid && (c.touched || c.dirty);
  }

  distinta(): boolean {
    return !!this.form.errors?.['distinta'] && this.form.controls.confirmacion.touched;
  }

  cedulaOk(): boolean {
    const c = this.form.controls.cedula;
    return c.valid && c.value.length === 10;
  }

  provincia(): string {
    return provinciaDeCedula(this.form.controls.cedula.value);
  }

  soloDigitos(): void {
    const c = this.form.controls.cedula;
    const limpio = c.value.replace(/\D/g, '').slice(0, 10);
    if (limpio !== c.value) c.setValue(limpio);
  }

  registrar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.enviando.set(true);
    this.error.set(null);
    this.http.post<Usuario>('/api/v1/auth/registro', {
      cedula: v.cedula, nombre: v.nombre.trim(), username: v.username.trim(), password: v.password,
    }).pipe(
      // Cuenta creada: se inicia sesión de una vez con los mismos datos.
      switchMap(u => this.auth.iniciarSesion(u.username, v.password)),
    ).subscribe({
      next: () => this.router.navigate(['/libros']),
      error: (e: HttpErrorResponse) => {
        this.enviando.set(false);
        this.error.set(aplicarErroresServidor(this.form, e));
      },
    });
  }
}
