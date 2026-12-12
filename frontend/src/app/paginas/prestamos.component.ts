import { HttpErrorResponse } from '@angular/common/http';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { ErrorCampoComponent } from '../compartido/error-campo.component';
import { Notificaciones } from '../compartido/notificaciones';
import { LectorService, LibroService, PrestamoService } from '../core/api.service';
import { aplicarErroresServidor, mensajeError } from '../core/errores';
import { Lector, Libro, Prestamo } from '../core/modelos';
import { fechaEntreMananaY, hoyMas, librosSinRepetir } from '../core/validadores';

const PLAZO_MAXIMO = 30;
const MAX_LIBROS = 5;

@Component({
  selector: 'app-prestamos',
  imports: [ReactiveFormsModule, ErrorCampoComponent, DatePipe, CurrencyPipe],
  template: `
    <header class="cabecera-pagina">
      <div>
        <h1>Préstamos</h1>
        <p>Cada préstamo se guarda completo o no se guarda: si un libro no alcanza, no se descuenta ninguno.</p>
      </div>
      <button class="btn" type="button" (click)="abrirNuevo()">+ Nuevo préstamo</button>
    </header>

    <section class="tarjeta">
      <div class="barra-filtros">
        <select [formControl]="filtroEstado" aria-label="Filtrar por estado">
          <option value="">Todos</option>
          <option value="ACTIVO">Activos</option>
          <option value="DEVUELTO">Devueltos</option>
        </select>
      </div>
      <div class="tabla-contenedor">
        <table>
          <thead>
            <tr><th>#</th><th>Lector</th><th>Libros</th><th>Prestado</th><th>Devolver hasta</th><th>Estado</th><th class="num">Multa</th><th></th></tr>
          </thead>
          <tbody>
            @for (p of prestamos(); track p.id) {
              <tr>
                <td class="secundario">{{ p.id }}</td>
                <td><strong>{{ p.lectorNombre }}</strong><div class="secundario mono">{{ p.lectorCedula }}</div></td>
                <td>
                  @for (d of p.detalles; track d.libroId) {
                    <div>{{ d.titulo }} @if (d.cantidad > 1) { <span class="secundario">×{{ d.cantidad }}</span> }</div>
                  }
                </td>
                <td>{{ p.fechaPrestamo | date:'dd/MM/yyyy' }}</td>
                <td>{{ p.fechaDevolucionPrevista | date:'dd/MM/yyyy' }}</td>
                <td>
                  @if (p.estado === 'DEVUELTO') { <span class="etiqueta etq-gris">Devuelto {{ p.fechaDevolucionReal | date:'dd/MM' }}</span> }
                  @else if (p.vencido) { <span class="etiqueta etq-rojo">Vencido</span> }
                  @else { <span class="etiqueta etq-verde">Activo</span> }
                </td>
                <td class="num">{{ p.multa > 0 ? (p.multa | currency:'USD':'symbol':'1.2-2') : '—' }}</td>
                <td>
                  @if (p.estado === 'ACTIVO') {
                    <div class="acciones"><button class="btn btn-linea btn-chico" type="button" (click)="devolver(p)" [disabled]="devolviendo() === p.id">Registrar devolución</button></div>
                  }
                </td>
              </tr>
            } @empty {
              <tr><td colspan="8" class="vacio">No hay préstamos con ese estado.</td></tr>
            }
          </tbody>
        </table>
      </div>
    </section>

    @if (dialogo()) {
      <div class="velo" (click)="cerrar()">
        <form class="dialogo" [formGroup]="form" (ngSubmit)="guardar()" (click)="$event.stopPropagation()" novalidate>
          <div class="dialogo-cabecera">
            <div>
              <h2>Nuevo préstamo</h2>
              <p class="secundario">Hasta {{ maxLibros }} libros distintos y {{ plazo }} días de plazo. Multa de $0,50 por día de retraso.</p>
            </div>
            <button class="cerrar" type="button" (click)="cerrar()" aria-label="Cerrar">×</button>
          </div>

          <div class="dialogo-cuerpo">
            @if (errorGeneral()) { <div class="aviso aviso-error" role="alert">{{ errorGeneral() }}</div> }

            <div class="rejilla">
              <div class="campo">
                <label for="lector">Lector *</label>
                <select id="lector" formControlName="lectorId" [class.invalido]="form.controls.lectorId.invalid && form.controls.lectorId.touched">
                  <option [ngValue]="null" disabled>Elige un lector…</option>
                  @for (l of lectores(); track l.id) {
                    <option [ngValue]="l.id">{{ l.apellido }}, {{ l.nombre }} · {{ l.cedula }}{{ l.prestamosActivos ? ' (' + l.prestamosActivos + ' activos)' : '' }}</option>
                  }
                </select>
                <app-error-campo [control]="form.controls.lectorId" nombre="El lector" />
              </div>
              <div class="campo">
                <label for="fecha">Devolver hasta *</label>
                <input id="fecha" type="date" formControlName="fechaDevolucionPrevista" [min]="manana" [max]="limite"
                       [class.invalido]="form.controls.fechaDevolucionPrevista.invalid && form.controls.fechaDevolucionPrevista.touched">
                <app-error-campo [control]="form.controls.fechaDevolucionPrevista" nombre="La fecha" />
              </div>
            </div>

            <fieldset formArrayName="detalles">
              <legend>Libros</legend>
              @for (fila of detalles.controls; track fila; let i = $index) {
                <div class="fila-detalle" [formGroupName]="i">
                  <div class="campo">
                    <select formControlName="libroId" [attr.aria-label]="'Libro ' + (i + 1)"
                            [class.invalido]="fila.controls.libroId.invalid && fila.controls.libroId.touched">
                      <option [ngValue]="null" disabled>Elige un libro…</option>
                      @for (b of libros(); track b.id) {
                        <option [ngValue]="b.id" [disabled]="b.ejemplaresDisponibles === 0">{{ b.titulo }} — {{ b.ejemplaresDisponibles }} disp.</option>
                      }
                    </select>
                    <app-error-campo [control]="fila.controls.libroId" nombre="El libro" />
                  </div>
                  <div class="campo">
                    <input type="number" formControlName="cantidad" min="1" max="5" [attr.aria-label]="'Cantidad ' + (i + 1)"
                           [class.invalido]="fila.controls.cantidad.invalid && (fila.controls.cantidad.touched || fila.controls.cantidad.dirty)">
                    <app-error-campo [control]="fila.controls.cantidad" nombre="La cantidad" />
                  </div>
                  <button class="btn btn-peligro btn-icono" type="button" (click)="quitarFila(i)" [disabled]="detalles.length === 1" aria-label="Quitar libro">✕</button>
                </div>
              }
              @if (detalles.errors?.['repetido']; as msg) { <span class="error-campo">{{ msg }}</span> }
              <button class="btn btn-linea btn-chico agregar" type="button" (click)="agregarFila()" [disabled]="detalles.length >= maxLibros">+ Agregar otro libro</button>
            </fieldset>
          </div>

          <div class="dialogo-pie">
            <button class="btn btn-linea" type="button" (click)="cerrar()">Cancelar</button>
            <button class="btn" type="submit" [disabled]="form.invalid || guardando()">{{ guardando() ? 'Guardando…' : 'Guardar préstamo' }}</button>
          </div>
        </form>
      </div>
    }
  `,
  styles: `
    fieldset { border: 1px solid var(--borde); border-radius: 10px; padding: .8rem 1rem 1rem; margin: 0; display: flex; flex-direction: column; gap: .6rem; }
    legend { font-weight: 600; font-size: .88rem; color: var(--texto-2); padding: 0 .3rem; }
    .fila-detalle { display: grid; grid-template-columns: 1fr 90px auto; gap: .6rem; align-items: start; }
    .agregar { align-self: flex-start; }
  `,
})
export class PrestamosComponent implements OnInit {
  private readonly prestamoService = inject(PrestamoService);
  private readonly lectorService = inject(LectorService);
  private readonly libroService = inject(LibroService);
  private readonly avisos = inject(Notificaciones);
  private readonly fb = inject(FormBuilder);

  readonly plazo = PLAZO_MAXIMO;
  readonly maxLibros = MAX_LIBROS;
  readonly manana = hoyMas(1);
  readonly limite = hoyMas(PLAZO_MAXIMO);

  readonly prestamos = signal<Prestamo[]>([]);
  readonly lectores = signal<Lector[]>([]);
  readonly libros = signal<Libro[]>([]);
  readonly dialogo = signal(false);
  readonly guardando = signal(false);
  readonly devolviendo = signal<number | null>(null);
  readonly errorGeneral = signal<string | null>(null);

  readonly filtroEstado = new FormControl('ACTIVO', { nonNullable: true });

  readonly form = this.fb.group({
    lectorId: [null as number | null, Validators.required],
    fechaDevolucionPrevista: [hoyMas(14), [Validators.required, fechaEntreMananaY(PLAZO_MAXIMO)]],
    detalles: this.fb.array([this.nuevaFila()], [Validators.required, Validators.maxLength(MAX_LIBROS), librosSinRepetir]),
  });

  get detalles() {
    return this.form.controls.detalles;
  }

  ngOnInit(): void {
    this.cargar();
    this.filtroEstado.valueChanges.subscribe(() => this.cargar());
  }

  private nuevaFila() {
    return this.fb.group({
      libroId: [null as number | null, Validators.required],
      cantidad: [1 as number | null, [Validators.required, Validators.min(1), Validators.max(5)]],
    });
  }

  cargar(): void {
    this.prestamoService.listar(this.filtroEstado.value).subscribe({
      next: p => this.prestamos.set(p),
      error: (e: HttpErrorResponse) => this.avisos.error(mensajeError(e)),
    });
  }

  agregarFila(): void {
    if (this.detalles.length < MAX_LIBROS) this.detalles.push(this.nuevaFila());
  }

  quitarFila(i: number): void {
    if (this.detalles.length > 1) this.detalles.removeAt(i);
  }

  abrirNuevo(): void {
    // Primero el reset (dejaría en null las filas existentes) y después las filas nuevas con cantidad 1.
    this.form.reset({ lectorId: null, fechaDevolucionPrevista: hoyMas(14) });
    this.detalles.clear();
    this.detalles.push(this.nuevaFila());
    this.errorGeneral.set(null);
    // Los selects muestran los datos del momento (ejemplares disponibles al día).
    forkJoin({ lectores: this.lectorService.listar(), libros: this.libroService.todos() }).subscribe({
      next: r => {
        this.lectores.set(r.lectores);
        this.libros.set(r.libros);
        this.dialogo.set(true);
      },
      error: (e: HttpErrorResponse) => this.avisos.error(mensajeError(e)),
    });
  }

  cerrar(): void {
    if (!this.guardando()) this.dialogo.set(false);
  }

  guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.guardando.set(true);
    this.errorGeneral.set(null);
    this.prestamoService.registrar({
      lectorId: v.lectorId!,
      fechaDevolucionPrevista: v.fechaDevolucionPrevista!,
      detalles: v.detalles.map(d => ({ libroId: d.libroId!, cantidad: d.cantidad! })),
    }).subscribe({
      next: p => {
        this.guardando.set(false);
        this.dialogo.set(false);
        this.avisos.ok(`Préstamo #${p.id} registrado para ${p.lectorNombre}.`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) => {
        this.guardando.set(false);
        this.errorGeneral.set(aplicarErroresServidor(this.form, e));
      },
    });
  }

  devolver(p: Prestamo): void {
    this.devolviendo.set(p.id);
    this.prestamoService.devolver(p.id).subscribe({
      next: r => {
        this.devolviendo.set(null);
        this.avisos.ok(r.multa > 0 ? `Devuelto con retraso: multa de $${Number(r.multa).toFixed(2)}.` : 'Devolución registrada a tiempo.');
        this.cargar();
      },
      error: (e: HttpErrorResponse) => {
        this.devolviendo.set(null);
        this.avisos.error(mensajeError(e));
      },
    });
  }
}
