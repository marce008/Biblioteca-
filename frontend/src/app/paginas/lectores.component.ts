import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { debounceTime } from 'rxjs';
import { ErrorCampoComponent } from '../compartido/error-campo.component';
import { Notificaciones } from '../compartido/notificaciones';
import { LectorService } from '../core/api.service';
import { aplicarErroresServidor, mensajeError } from '../core/errores';
import { Lector } from '../core/modelos';
import { cedula } from '../core/validadores';

const SOLO_LETRAS = /^[\p{L} '-]+$/u;

@Component({
  selector: 'app-lectores',
  imports: [ReactiveFormsModule, ErrorCampoComponent, DatePipe],
  template: `
    <header class="cabecera-pagina">
      <div>
        <h1>Lectores</h1>
        <p>Personas inscritas que pueden llevar libros a casa (máximo 3 préstamos activos cada una).</p>
      </div>
    </header>

    <div class="dos-columnas">
      <section class="tarjeta">
        <div class="barra-filtros">
          <input type="search" [formControl]="busqueda" placeholder="Buscar por nombre o cédula…" aria-label="Buscar lector">
        </div>
        <div class="tabla-contenedor">
          <table>
            <thead><tr><th>Lector</th><th>Contacto</th><th>Inscrito</th><th class="num">Activos</th></tr></thead>
            <tbody>
              @for (l of lectores(); track l.id) {
                <tr>
                  <td><strong>{{ l.apellido }}, {{ l.nombre }}</strong><div class="secundario mono">{{ l.cedula }}</div></td>
                  <td>{{ l.correo }}<div class="secundario">{{ l.telefono ?? 'Sin teléfono' }}</div></td>
                  <td>{{ l.fechaRegistro | date:'dd/MM/yyyy' }}</td>
                  <td class="num"><span class="etiqueta" [class.etq-violeta]="l.prestamosActivos > 0" [class.etq-gris]="!l.prestamosActivos">{{ l.prestamosActivos }}</span></td>
                </tr>
              } @empty {
                <tr><td colspan="4" class="vacio">No hay lectores que coincidan.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <form class="tarjeta formulario" [formGroup]="form" (ngSubmit)="guardar()" novalidate>
        <h2>Inscribir lector</h2>
        @if (errorGeneral()) { <div class="aviso aviso-error" role="alert">{{ errorGeneral() }}</div> }
        <div class="campo">
          <label for="cedula">Cédula *</label>
          <input id="cedula" formControlName="cedula" inputmode="numeric" maxlength="10" [class.invalido]="mal('cedula')">
          <app-error-campo [control]="form.controls.cedula" nombre="La cédula" />
        </div>
        <div class="campo">
          <label for="nombre">Nombres *</label>
          <input id="nombre" formControlName="nombre" [class.invalido]="mal('nombre')">
          <app-error-campo [control]="form.controls.nombre" nombre="El nombre" />
        </div>
        <div class="campo">
          <label for="apellido">Apellidos *</label>
          <input id="apellido" formControlName="apellido" [class.invalido]="mal('apellido')">
          <app-error-campo [control]="form.controls.apellido" nombre="El apellido" />
        </div>
        <div class="campo">
          <label for="correo">Correo *</label>
          <input id="correo" type="email" formControlName="correo" [class.invalido]="mal('correo')">
          <app-error-campo [control]="form.controls.correo" nombre="El correo" />
        </div>
        <div class="campo">
          <label for="telefono">Teléfono <span class="opcional">(opcional)</span></label>
          <input id="telefono" formControlName="telefono" inputmode="tel" placeholder="0991234567" [class.invalido]="mal('telefono')">
          <app-error-campo [control]="form.controls.telefono" nombre="El teléfono" />
        </div>
        <button class="btn" type="submit" [disabled]="form.invalid || guardando()">{{ guardando() ? 'Guardando…' : 'Guardar' }}</button>
      </form>
    </div>
  `,
  styles: `
    .dos-columnas { display: grid; grid-template-columns: 1fr 320px; gap: 1.2rem; align-items: start; }
    .formulario { padding: 1.3rem; display: flex; flex-direction: column; gap: .9rem; }
    @media (max-width: 1180px) { .dos-columnas { grid-template-columns: 1fr; } }
  `,
})
export class LectoresComponent implements OnInit {
  private readonly lectorService = inject(LectorService);
  private readonly avisos = inject(Notificaciones);

  readonly lectores = signal<Lector[]>([]);
  readonly guardando = signal(false);
  readonly errorGeneral = signal<string | null>(null);
  readonly busqueda = new FormControl('', { nonNullable: true });

  readonly form = inject(FormBuilder).nonNullable.group({
    cedula: ['', [Validators.required, cedula]],
    nombre: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80), Validators.pattern(SOLO_LETRAS)]],
    apellido: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80), Validators.pattern(SOLO_LETRAS)]],
    correo: ['', [Validators.required, Validators.email, Validators.maxLength(120)]],
    telefono: ['', Validators.pattern(/^0\d{8,9}$/)],
  });

  ngOnInit(): void {
    this.cargar();
    this.busqueda.valueChanges.pipe(debounceTime(300)).subscribe(() => this.cargar());
  }

  mal(campo: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[campo];
    return c.invalid && (c.touched || c.dirty);
  }

  cargar(): void {
    this.lectorService.listar(this.busqueda.value).subscribe({
      next: l => this.lectores.set(l),
      error: (e: HttpErrorResponse) => this.avisos.error(mensajeError(e)),
    });
  }

  guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.guardando.set(true);
    this.errorGeneral.set(null);
    this.lectorService.crear({
      cedula: v.cedula.trim(), nombre: v.nombre.trim(), apellido: v.apellido.trim(),
      correo: v.correo.trim(), telefono: v.telefono.trim() || null,
    }).subscribe({
      next: l => {
        this.guardando.set(false);
        this.form.reset();
        this.avisos.ok(`${l.nombre} ${l.apellido} quedó inscrito.`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) => {
        this.guardando.set(false);
        this.errorGeneral.set(aplicarErroresServidor(this.form, e));
      },
    });
  }
}
