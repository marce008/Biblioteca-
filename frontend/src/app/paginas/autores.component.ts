import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ErrorCampoComponent } from '../compartido/error-campo.component';
import { Notificaciones } from '../compartido/notificaciones';
import { AutorService } from '../core/api.service';
import { aplicarErroresServidor, mensajeError } from '../core/errores';
import { Autor } from '../core/modelos';

@Component({
  selector: 'app-autores',
  imports: [ReactiveFormsModule, ErrorCampoComponent],
  template: `
    <header class="cabecera-pagina">
      <div>
        <h1>Autores</h1>
        <p>La tabla relacionada del catálogo: cada libro pertenece a un autor.</p>
      </div>
    </header>

    <form class="tarjeta nuevo" [formGroup]="form" (ngSubmit)="guardar()" novalidate>
      <div class="campo">
        <label for="nombre">Nombre del autor *</label>
        <input id="nombre" formControlName="nombre" [class.invalido]="mal('nombre')">
        <app-error-campo [control]="form.controls.nombre" nombre="El nombre" />
      </div>
      <div class="campo">
        <label for="nac">Nacionalidad *</label>
        <input id="nac" formControlName="nacionalidad" [class.invalido]="mal('nacionalidad')">
        <app-error-campo [control]="form.controls.nacionalidad" nombre="La nacionalidad" />
      </div>
      <button class="btn" type="submit" [disabled]="form.invalid || guardando()">Agregar autor</button>
      @if (errorGeneral()) { <div class="aviso aviso-error ancho" role="alert">{{ errorGeneral() }}</div> }
    </form>

    <div class="estantes">
      @for (a of autores(); track a.id) {
        <article class="tarjeta autor">
          <div class="inicial">{{ a.nombre.charAt(0) }}</div>
          <div>
            <h3>{{ a.nombre }}</h3>
            <span class="secundario">{{ a.nacionalidad }}</span>
          </div>
          <span class="etiqueta etq-violeta">{{ a.totalLibros }} {{ a.totalLibros === 1 ? 'libro' : 'libros' }}</span>
        </article>
      }
    </div>
  `,
  styles: `
    .nuevo { display: grid; grid-template-columns: 1fr 1fr auto; gap: 1rem; padding: 1.2rem; align-items: start; margin-bottom: 1.4rem; }
    .nuevo .btn { margin-top: 1.7rem; }
    .ancho { grid-column: 1 / -1; }
    .estantes { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 1rem; }
    .autor { display: flex; gap: .9rem; align-items: center; padding: 1rem; }
    .autor > div:nth-child(2) { flex: 1; min-width: 0; }
    .inicial { width: 44px; height: 44px; border-radius: 10px; background: linear-gradient(135deg, var(--acento), var(--indigo)); color: #fff; display: grid; place-items: center; font: 700 1.3rem var(--sans); flex-shrink: 0; }
    @media (max-width: 700px) { .nuevo { grid-template-columns: 1fr; } .nuevo .btn { margin-top: 0; } }
  `,
})
export class AutoresComponent implements OnInit {
  private readonly autorService = inject(AutorService);
  private readonly avisos = inject(Notificaciones);

  readonly autores = signal<Autor[]>([]);
  readonly guardando = signal(false);
  readonly errorGeneral = signal<string | null>(null);

  readonly form = inject(FormBuilder).nonNullable.group({
    nombre: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120), Validators.pattern(/^[\p{L} .'-]+$/u)]],
    nacionalidad: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(60), Validators.pattern(/^[\p{L} ]+$/u)]],
  });

  ngOnInit(): void {
    this.cargar();
  }

  mal(campo: 'nombre' | 'nacionalidad'): boolean {
    const c = this.form.controls[campo];
    return c.invalid && (c.touched || c.dirty);
  }

  cargar(): void {
    this.autorService.listar().subscribe({
      next: a => this.autores.set(a),
      error: (e: HttpErrorResponse) => this.avisos.error(mensajeError(e)),
    });
  }

  guardar(): void {
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    this.guardando.set(true);
    this.errorGeneral.set(null);
    this.autorService.crear({ nombre: v.nombre.trim(), nacionalidad: v.nacionalidad.trim() }).subscribe({
      next: a => {
        this.guardando.set(false);
        this.form.reset();
        this.avisos.ok(`${a.nombre} se agregó a los autores.`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) => {
        this.guardando.set(false);
        this.errorGeneral.set(aplicarErroresServidor(this.form, e));
      },
    });
  }
}
