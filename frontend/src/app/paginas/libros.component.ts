import { HttpErrorResponse } from '@angular/common/http';
import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { debounceTime, distinctUntilChanged } from 'rxjs';
import { ErrorCampoComponent } from '../compartido/error-campo.component';
import { Notificaciones } from '../compartido/notificaciones';
import { AutorService, LibroService, PrestamoService } from '../core/api.service';
import { aplicarErroresServidor, mensajeError } from '../core/errores';
import { Autor, GENEROS, Libro, LibroRequest, nombreGenero } from '../core/modelos';
import { isbn13, normalizarIsbn } from '../core/validadores';

@Component({
  selector: 'app-libros',
  imports: [ReactiveFormsModule, ErrorCampoComponent, CurrencyPipe],
  template: `
    <header class="cabecera-pagina">
      <div>
        <h1>Catálogo</h1>
        <p>Toda la colección de la biblioteca. Los libros con la etiqueta <span class="etiqueta etq-azul">Red Nacional</span> llegaron por SOAP.</p>
      </div>
      <button class="btn" type="button" (click)="abrirNuevo()">+ Nuevo libro</button>
    </header>

    <section class="cifras">
      <div class="cifra" style="--c: var(--acento)"><strong>{{ total() }}</strong><span>títulos en el catálogo</span></div>
      <div class="cifra" style="--c: var(--verde)"><strong>{{ resumen().disponibles }}</strong><span>ejemplares disponibles</span></div>
      <div class="cifra" style="--c: var(--azul)"><strong>{{ resumen().activos }}</strong><span>préstamos activos</span></div>
      <div class="cifra" style="--c: var(--rojo)"><strong>{{ resumen().vencidos }}</strong><span>préstamos vencidos</span></div>
    </section>

    <div class="barra-filtros filtros">
      <input type="search" [formControl]="busqueda" placeholder="Buscar por título, ISBN o autor…" aria-label="Buscar">
      <select [formControl]="filtroGenero" aria-label="Filtrar por género">
        <option value="">Todos los géneros</option>
        @for (g of generos; track g.valor) { <option [value]="g.valor">{{ g.nombre }}</option> }
      </select>
    </div>

    <section class="estante">
      @for (l of libros(); track l.id) {
        <article class="libro tarjeta">
          <div class="portada" [style.background]="portada(l.genero)">
            <span class="genero">{{ nombreGenero(l.genero) }}</span>
            <strong>{{ l.titulo }}</strong>
            <small>{{ l.autorNombre }}</small>
          </div>
          <div class="cuerpo">
            <div class="fila">
              <span class="mono secundario">{{ l.isbn }}</span>
              @if (l.origen === 'RED_NACIONAL') { <span class="etiqueta etq-azul">Red Nacional</span> }
            </div>
            <div class="fila secundario">
              <span>{{ l.anioPublicacion }}</span>
              <span>Reposición {{ l.precioReposicion | currency:'USD':'symbol':'1.2-2' }}</span>
            </div>
            <div class="stock">
              <div class="barra-stock"><div [style.width.%]="l.ejemplaresTotal ? (l.ejemplaresDisponibles / l.ejemplaresTotal) * 100 : 0"
                   [class.agotado]="l.ejemplaresDisponibles === 0"></div></div>
              <span [class.texto-rojo]="l.ejemplaresDisponibles === 0">{{ l.ejemplaresDisponibles }} de {{ l.ejemplaresTotal }} disponibles</span>
            </div>
            <div class="acciones">
              <button class="btn btn-linea btn-chico" type="button" (click)="abrirEdicion(l)">Editar</button>
              <button class="btn btn-peligro btn-chico" type="button" (click)="confirmarBorrado.set(l)">Eliminar</button>
            </div>
          </div>
        </article>
      } @empty {
        <div class="vacio tarjeta">{{ cargando() ? 'Cargando…' : 'No hay libros que coincidan con la búsqueda.' }}</div>
      }
    </section>

    <footer class="paginacion">
      <span>Página {{ pagina() + 1 }} de {{ paginas() }} · {{ total() }} {{ total() === 1 ? 'libro' : 'libros' }}</span>
      <div>
        <button class="btn btn-linea btn-chico" type="button" [disabled]="pagina() === 0" (click)="irA(pagina() - 1)">← Anterior</button>
        <button class="btn btn-linea btn-chico" type="button" [disabled]="pagina() + 1 >= paginas()" (click)="irA(pagina() + 1)">Siguiente →</button>
      </div>
    </footer>

    <!-- ============ Formulario crear / editar ============ -->
    @if (dialogo()) {
      <div class="velo" (click)="cerrar()">
        <form class="dialogo" [formGroup]="form" (ngSubmit)="guardar()" (click)="$event.stopPropagation()" novalidate>
          <div class="dialogo-cabecera">
            <div>
              <h2>{{ editando() ? 'Editar libro' : 'Nuevo libro' }}</h2>
              <p class="secundario">Los campos con * son obligatorios.</p>
            </div>
            <button class="cerrar" type="button" (click)="cerrar()" aria-label="Cerrar">×</button>
          </div>

          <div class="dialogo-cuerpo">
            @if (errorGeneral()) { <div class="aviso aviso-error" role="alert">{{ errorGeneral() }}</div> }

            <div class="rejilla">
              <div class="campo">
                <label for="isbn">ISBN-13 *</label>
                <input id="isbn" formControlName="isbn" placeholder="978-9978-67-001-9" [class.invalido]="invalido('isbn')">
                <app-error-campo [control]="form.controls.isbn" nombre="El ISBN" />
              </div>
              <div class="campo">
                <label for="autorId">Autor *</label>
                <select id="autorId" formControlName="autorId" [class.invalido]="invalido('autorId')">
                  <option [ngValue]="null" disabled>Elige un autor…</option>
                  @for (a of autores(); track a.id) { <option [ngValue]="a.id">{{ a.nombre }}</option> }
                </select>
                <app-error-campo [control]="form.controls.autorId" nombre="El autor" />
              </div>
              <div class="campo ancho">
                <label for="titulo">Título *</label>
                <input id="titulo" formControlName="titulo" [class.invalido]="invalido('titulo')">
                <app-error-campo [control]="form.controls.titulo" nombre="El título" />
              </div>
              <div class="campo">
                <label for="genero">Género *</label>
                <select id="genero" formControlName="genero" [class.invalido]="invalido('genero')">
                  <option value="" disabled>Elige un género…</option>
                  @for (g of generos; track g.valor) { <option [value]="g.valor">{{ g.nombre }}</option> }
                </select>
                <app-error-campo [control]="form.controls.genero" nombre="El género" />
              </div>
              <div class="campo">
                <label for="anio">Año de publicación *</label>
                <input id="anio" type="number" formControlName="anioPublicacion" [class.invalido]="invalido('anioPublicacion')">
                <app-error-campo [control]="form.controls.anioPublicacion" nombre="El año" />
              </div>
              <div class="campo">
                <label for="precio">Precio de reposición (USD) *</label>
                <input id="precio" type="number" step="0.01" formControlName="precioReposicion" [class.invalido]="invalido('precioReposicion')">
                <app-error-campo [control]="form.controls.precioReposicion" nombre="El precio" />
              </div>
              <div class="campo">
                <label for="ejemplares">Ejemplares *</label>
                <input id="ejemplares" type="number" formControlName="ejemplaresTotal" [class.invalido]="invalido('ejemplaresTotal')">
                <app-error-campo [control]="form.controls.ejemplaresTotal" nombre="Los ejemplares" />
                @if (editando(); as l) {
                  <span class="ayuda">Prestados ahora: {{ l.ejemplaresTotal - l.ejemplaresDisponibles }}</span>
                }
              </div>
            </div>
          </div>

          <div class="dialogo-pie">
            <button class="btn btn-linea" type="button" (click)="cerrar()">Cancelar</button>
            <button class="btn" type="submit" [disabled]="form.invalid || guardando()">
              {{ guardando() ? 'Guardando…' : 'Guardar' }}
            </button>
          </div>
        </form>
      </div>
    }

    <!-- ============ Confirmar borrado ============ -->
    @if (confirmarBorrado(); as l) {
      <div class="velo" (click)="confirmarBorrado.set(null)">
        <div class="dialogo" style="width:min(440px,100%)" (click)="$event.stopPropagation()">
          <div class="dialogo-cabecera"><h2>¿Eliminar «{{ l.titulo }}»?</h2></div>
          <div class="dialogo-cuerpo"><p>Esta acción no se puede deshacer. Un libro con préstamos registrados no se puede eliminar.</p></div>
          <div class="dialogo-pie">
            <button class="btn btn-linea" type="button" (click)="confirmarBorrado.set(null)">Cancelar</button>
            <button class="btn btn-peligro" type="button" (click)="eliminar(l)">Eliminar</button>
          </div>
        </div>
      </div>
    }
  `,
  styles: `
    .filtros { margin-bottom: 1.1rem; }
    .estante { display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 1rem; }
    .estante > .vacio { grid-column: 1 / -1; }
    .libro { overflow: hidden; display: flex; flex-direction: column; transition: transform .15s, border-color .15s; }
    .libro:hover { transform: translateY(-3px); border-color: var(--borde-2); }
    .portada { height: 150px; padding: 1rem 1.1rem; display: flex; flex-direction: column; justify-content: flex-end; gap: .2rem; position: relative; }
    .portada::before { content: ''; position: absolute; left: 14px; top: 0; bottom: 0; width: 3px; background: rgba(255, 255, 255, .18); }
    .portada .genero { position: absolute; top: .8rem; right: .9rem; font-size: .68rem; font-weight: 700; text-transform: uppercase; letter-spacing: .08em; background: rgba(0, 0, 0, .25); color: #fff; padding: .15rem .5rem; border-radius: 999px; }
    .portada strong { color: #fff; font-size: 1.05rem; line-height: 1.25; text-shadow: 0 1px 8px rgba(0, 0, 0, .3); display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
    .portada small { color: rgba(255, 255, 255, .82); font-size: .82rem; }
    .cuerpo { padding: .9rem 1.1rem 1rem; display: flex; flex-direction: column; gap: .55rem; flex: 1; }
    .fila { display: flex; justify-content: space-between; align-items: center; gap: .5rem; }
    .stock { display: flex; flex-direction: column; gap: .3rem; font-size: .8rem; color: var(--texto-2); }
    .barra-stock { height: 6px; background: var(--panel-3); border-radius: 999px; overflow: hidden; }
    .barra-stock div { height: 100%; background: linear-gradient(90deg, var(--verde), #10b981); border-radius: 999px; }
    .barra-stock div.agotado { background: var(--rojo); }
    .texto-rojo { color: var(--rojo); }
    .acciones { margin-top: auto; padding-top: .3rem; justify-content: flex-start; }
  `,
})
export class LibrosComponent implements OnInit {
  private readonly libroService = inject(LibroService);
  private readonly autorService = inject(AutorService);
  private readonly avisos = inject(Notificaciones);
  private readonly prestamoService = inject(PrestamoService);

  readonly generos = GENEROS;
  readonly nombreGenero = nombreGenero;
  readonly tamano = 8;

  readonly libros = signal<Libro[]>([]);
  readonly autores = signal<Autor[]>([]);
  readonly total = signal(0);
  readonly pagina = signal(0);
  readonly cargando = signal(true);
  readonly resumen = signal({ disponibles: 0, activos: 0, vencidos: 0 });

  readonly dialogo = signal(false);
  readonly editando = signal<Libro | null>(null);
  readonly guardando = signal(false);
  readonly errorGeneral = signal<string | null>(null);
  readonly confirmarBorrado = signal<Libro | null>(null);

  readonly busqueda = new FormControl('', { nonNullable: true });
  readonly filtroGenero = new FormControl('', { nonNullable: true });

  private readonly anioActual = new Date().getFullYear();

  readonly form = inject(FormBuilder).group({
    isbn: ['', [Validators.required, isbn13]],
    titulo: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(200)]],
    autorId: [null as number | null, Validators.required],
    anioPublicacion: [null as number | null, [Validators.required, Validators.min(1450), Validators.max(this.anioActual)]],
    genero: ['', Validators.required],
    precioReposicion: [null as number | null, [Validators.required, Validators.min(0), Validators.max(9999.99)]],
    ejemplaresTotal: [1 as number | null, [Validators.required, Validators.min(0), Validators.max(1000)]],
  });

  ngOnInit(): void {
    this.cargar();
    this.cargarResumen();
    this.autorService.listar().subscribe({ next: a => this.autores.set(a) });
    this.busqueda.valueChanges.pipe(debounceTime(300), distinctUntilChanged()).subscribe(() => this.irA(0));
    this.filtroGenero.valueChanges.subscribe(() => this.irA(0));
  }

  /** Cifras de arriba: ejemplares disponibles (hasta 100 títulos) y préstamos activos o vencidos. */
  cargarResumen(): void {
    this.libroService.todos().subscribe({
      next: l => this.resumen.update(r => ({ ...r, disponibles: l.reduce((s, x) => s + x.ejemplaresDisponibles, 0) })),
    });
    this.prestamoService.listar('ACTIVO').subscribe({
      next: p => this.resumen.update(r => ({ ...r, activos: p.length, vencidos: p.filter(x => x.vencido).length })),
    });
  }

  /** Color de la "portada" según el género. */
  portada(genero: string): string {
    const colores: Record<string, [string, string]> = {
      NOVELA: ['#7c3aed', '#4f46e5'], CUENTO: ['#db2777', '#9333ea'], POESIA: ['#e11d48', '#be185d'],
      ENSAYO: ['#0891b2', '#2563eb'], HISTORIA: ['#b45309', '#9a3412'], CIENCIA: ['#059669', '#0d9488'],
      INFANTIL: ['#f59e0b', '#ea580c'], TECNOLOGIA: ['#2563eb', '#4338ca'],
    };
    const [a, b] = colores[genero] ?? ['#475569', '#334155'];
    return `linear-gradient(135deg, ${a}, ${b})`;
  }

  paginas(): number {
    return Math.max(1, Math.ceil(this.total() / this.tamano));
  }

  irA(p: number): void {
    this.pagina.set(p);
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.libroService.listar(this.busqueda.value, this.filtroGenero.value, this.pagina(), this.tamano).subscribe({
      next: r => {
        this.libros.set(r.contenido);
        this.total.set(r.total);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.avisos.error(mensajeError(e));
      },
    });
  }

  invalido(campo: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[campo];
    return c.invalid && (c.touched || c.dirty);
  }

  abrirNuevo(): void {
    this.editando.set(null);
    this.form.reset({ isbn: '', titulo: '', autorId: null, anioPublicacion: null, genero: '', precioReposicion: null, ejemplaresTotal: 1 });
    this.errorGeneral.set(null);
    this.dialogo.set(true);
  }

  abrirEdicion(l: Libro): void {
    this.editando.set(l);
    this.form.reset({
      isbn: l.isbn, titulo: l.titulo, autorId: l.autorId, anioPublicacion: l.anioPublicacion,
      genero: l.genero, precioReposicion: l.precioReposicion, ejemplaresTotal: l.ejemplaresTotal,
    });
    this.errorGeneral.set(null);
    this.dialogo.set(true);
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
    const datos: LibroRequest = {
      isbn: normalizarIsbn(v.isbn ?? ''),
      titulo: (v.titulo ?? '').trim(),
      autorId: v.autorId!,
      anioPublicacion: v.anioPublicacion!,
      genero: v.genero ?? '',
      precioReposicion: v.precioReposicion!,
      ejemplaresTotal: v.ejemplaresTotal!,
    };
    const actual = this.editando();
    const peticion = actual ? this.libroService.actualizar(actual.id, datos) : this.libroService.crear(datos);
    this.guardando.set(true);
    this.errorGeneral.set(null);
    peticion.subscribe({
      next: l => {
        this.guardando.set(false);
        this.dialogo.set(false);
        this.avisos.ok(actual ? `Se guardaron los cambios de «${l.titulo}».` : `«${l.titulo}» se agregó al catálogo.`);
        this.cargar();
        this.cargarResumen();
      },
      error: (e: HttpErrorResponse) => {
        this.guardando.set(false);
        this.errorGeneral.set(aplicarErroresServidor(this.form, e));
      },
    });
  }

  eliminar(l: Libro): void {
    this.libroService.eliminar(l.id).subscribe({
      next: () => {
        this.confirmarBorrado.set(null);
        this.avisos.ok(`«${l.titulo}» se eliminó.`);
        if (this.libros().length === 1 && this.pagina() > 0) this.pagina.update(p => p - 1);
        this.cargar();
        this.cargarResumen();
      },
      error: (e: HttpErrorResponse) => {
        this.confirmarBorrado.set(null);
        this.avisos.error(mensajeError(e));
      },
    });
  }
}
