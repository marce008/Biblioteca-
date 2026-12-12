import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ErrorCampoComponent } from '../compartido/error-campo.component';
import { Notificaciones } from '../compartido/notificaciones';
import { UsuarioService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { aplicarErroresServidor, mensajeError } from '../core/errores';
import { Usuario } from '../core/modelos';
import { cedula, claveSegura, clavesIguales, provinciaDeCedula } from '../core/validadores';

/** Registro de usuarios del personal. Solo la ve el administrador (adminGuard + 403 en el backend). */
@Component({
  selector: 'app-usuarios',
  imports: [ReactiveFormsModule, ErrorCampoComponent, DatePipe],
  template: `
    <header class="cabecera-pagina">
      <div>
        <h1>Usuarios</h1>
        <p>Personal con acceso al sistema. Solo el administrador puede registrar cuentas nuevas.</p>
      </div>
    </header>

    <div class="distribucion">
      <form class="tarjeta formulario" [formGroup]="form" (ngSubmit)="registrar()" novalidate>
        <div>
          <h2>Registrar usuario</h2>
          <p class="secundario">La cédula se valida con el dígito verificador (módulo 10).</p>
        </div>
        @if (errorGeneral()) { <div class="aviso aviso-error" role="alert">{{ errorGeneral() }}</div> }

        <div class="campo">
          <label for="cedula">Cédula *</label>
          <input id="cedula" formControlName="cedula" inputmode="numeric" maxlength="10" placeholder="10 dígitos"
                 autocomplete="off" (input)="soloDigitos()"
                 [class.invalido]="mal('cedula')" [class.valido]="cedulaOk()">
          <app-error-campo [control]="form.controls.cedula" nombre="La cédula" />
          @if (cedulaOk()) {
            <span class="ayuda ok">✓ Cédula válida · {{ provincia() }}</span>
          } @else if (!form.controls.cedula.value) {
            <span class="ayuda">Provincia (01–24) + tercer dígito menor que 6 + dígito verificador.</span>
          }
        </div>

        <div class="campo">
          <label for="nombre">Nombre completo *</label>
          <input id="nombre" formControlName="nombre" autocomplete="off" [class.invalido]="mal('nombre')">
          <app-error-campo [control]="form.controls.nombre" nombre="El nombre" />
        </div>

        <div class="rejilla">
          <div class="campo">
            <label for="username">Usuario *</label>
            <input id="username" formControlName="username" autocomplete="off" [class.invalido]="mal('username')">
            <app-error-campo [control]="form.controls.username" nombre="El usuario" />
          </div>
          <div class="campo">
            <label for="rol">Rol *</label>
            <select id="rol" formControlName="rol">
              <option value="BIBLIOTECARIO">Bibliotecario</option>
              <option value="ADMIN">Administrador</option>
            </select>
          </div>
          <div class="campo">
            <label for="password">Contraseña *</label>
            <input id="password" type="password" formControlName="password" autocomplete="new-password" [class.invalido]="mal('password')">
            <app-error-campo [control]="form.controls.password" nombre="La contraseña" />
          </div>
          <div class="campo">
            <label for="confirmacion">Repite la contraseña *</label>
            <input id="confirmacion" type="password" formControlName="confirmacion" autocomplete="new-password"
                   [class.invalido]="mal('confirmacion') || (form.errors?.['distinta'] && form.controls.confirmacion.touched)">
            <app-error-campo [control]="form.controls.confirmacion" nombre="La confirmación" />
            @if (form.errors?.['distinta'] && form.controls.confirmacion.touched) {
              <span class="error-campo">{{ form.errors?.['distinta'] }}</span>
            }
          </div>
        </div>

        <button class="btn" type="submit" [disabled]="form.invalid || guardando()">
          {{ guardando() ? 'Registrando…' : 'Registrar usuario' }}
        </button>
      </form>

      <section class="tarjeta">
        <div class="tabla-contenedor">
          <table>
            <thead><tr><th>Usuario</th><th>Cédula</th><th>Rol</th><th>Registro</th><th>Estado</th><th></th></tr></thead>
            <tbody>
              @for (u of usuarios(); track u.id) {
                <tr>
                  <td><strong>{{ u.nombre }}</strong><div class="secundario mono">{{ u.username }}</div></td>
                  <td class="mono">{{ u.cedula }}</td>
                  <td><span class="etiqueta" [class.etq-violeta]="u.rol === 'ADMIN'" [class.etq-gris]="u.rol !== 'ADMIN'">{{ u.rol === 'ADMIN' ? 'Administrador' : 'Bibliotecario' }}</span></td>
                  <td>{{ u.creadoEn | date:'dd/MM/yyyy' }}</td>
                  <td>
                    @if (u.activo) { <span class="etiqueta etq-verde">Activo</span> }
                    @else { <span class="etiqueta etq-rojo">Inactivo</span> }
                  </td>
                  <td>
                    <div class="acciones">
                      @if (u.username !== yo()) {
                        @if (u.activo) {
                          <button class="btn btn-linea btn-chico" type="button" (click)="cambiar(u, false)">Desactivar</button>
                        } @else if (u.tieneClave) {
                          <button class="btn btn-linea btn-chico" type="button" (click)="cambiar(u, true)">Activar</button>
                        } @else {
                          <span class="secundario" title="La cuenta de ejemplo no tiene contraseña">Sin clave</span>
                        }
                      } @else {
                        <span class="secundario">Tú</span>
                      }
                    </div>
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="6" class="vacio">No hay usuarios.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </div>
  `,
  styles: `
    .distribucion { display: grid; grid-template-columns: 380px 1fr; gap: 1.2rem; align-items: start; }
    .formulario { padding: 1.4rem; display: flex; flex-direction: column; gap: 1rem; position: sticky; top: 90px; }
    .formulario p { margin: .25rem 0 0; }
    @media (max-width: 1080px) { .distribucion { grid-template-columns: 1fr; } .formulario { position: static; } }
  `,
})
export class UsuariosComponent implements OnInit {
  private readonly usuarioService = inject(UsuarioService);
  private readonly auth = inject(AuthService);
  private readonly avisos = inject(Notificaciones);

  readonly usuarios = signal<Usuario[]>([]);
  readonly guardando = signal(false);
  readonly errorGeneral = signal<string | null>(null);

  readonly form = inject(FormBuilder).nonNullable.group({
    cedula: ['', [Validators.required, cedula]],
    nombre: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(120), Validators.pattern(/^[\p{L} '-]+$/u)]],
    username: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{3,50}$/)]],
    rol: ['BIBLIOTECARIO', Validators.required],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72), claveSegura]],
    confirmacion: ['', Validators.required],
  }, { validators: clavesIguales });

  ngOnInit(): void {
    this.cargar();
  }

  yo(): string {
    return this.auth.usuario()?.username ?? '';
  }

  mal(campo: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[campo];
    return c.invalid && (c.touched || c.dirty);
  }

  cedulaOk(): boolean {
    const c = this.form.controls.cedula;
    return c.valid && c.value.length === 10;
  }

  provincia(): string {
    return provinciaDeCedula(this.form.controls.cedula.value);
  }

  /** La cédula solo admite dígitos: se quitan letras y espacios mientras se escribe. */
  soloDigitos(): void {
    const c = this.form.controls.cedula;
    const limpio = c.value.replace(/\D/g, '').slice(0, 10);
    if (limpio !== c.value) c.setValue(limpio);
  }

  cargar(): void {
    this.usuarioService.listar().subscribe({
      next: u => this.usuarios.set(u),
      error: (e: HttpErrorResponse) => this.avisos.error(mensajeError(e)),
    });
  }

  registrar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.guardando.set(true);
    this.errorGeneral.set(null);
    this.usuarioService.registrar({
      cedula: v.cedula, nombre: v.nombre.trim(), username: v.username.trim(), password: v.password, rol: v.rol,
    }).subscribe({
      next: u => {
        this.guardando.set(false);
        this.form.reset({ rol: 'BIBLIOTECARIO' });
        this.avisos.ok(`Usuario «${u.username}» registrado. Ya puede iniciar sesión.`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) => {
        this.guardando.set(false);
        this.errorGeneral.set(aplicarErroresServidor(this.form, e));
      },
    });
  }

  cambiar(u: Usuario, activo: boolean): void {
    this.usuarioService.cambiarActivo(u.id, activo).subscribe({
      next: () => {
        this.avisos.ok(`La cuenta «${u.username}» quedó ${activo ? 'activa' : 'inactiva'}.`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) => this.avisos.error(mensajeError(e)),
    });
  }
}
