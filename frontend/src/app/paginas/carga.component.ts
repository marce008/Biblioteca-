import { HttpErrorResponse } from '@angular/common/http';
import { DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Notificaciones } from '../compartido/notificaciones';
import { CargaService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { COLUMNAS_AUTOR, COLUMNAS_LECTOR, COLUMNAS_LIBRO, COLUMNAS_PRESTAMO, COLUMNAS_USUARIO, Columna, FilaCsv, decodificar, escribirCsv, leerCsv } from '../core/csv';
import { mensajeError } from '../core/errores';

type Tipo = 'autores' | 'libros' | 'lectores' | 'prestamos' | 'usuarios';

interface Destino {
  tipo: Tipo;
  etiqueta: string;
  /** Tabla(s) de la base donde se guarda. */
  tablas: string;
  columnas: Columna[];
  /** Columna que identifica la fila en la tabla de rechazos. */
  clave: string;
  ayuda: string;
  soloAdmin?: boolean;
}

/** Una pestaña por cada tabla de la base, en el orden en que conviene cargarlas (por las claves foráneas). */
const DESTINOS: Destino[] = [
  { tipo: 'autores', etiqueta: 'Autores', tablas: 'autor', columnas: COLUMNAS_AUTOR, clave: 'nombre',
    ayuda: 'Un autor por fila. Si el nombre ya existe, la fila se rechaza.' },
  { tipo: 'libros', etiqueta: 'Libros', tablas: 'libro', columnas: COLUMNAS_LIBRO, clave: 'isbn',
    ayuda: 'El autor se indica por nombre: si no existe, se crea con la nacionalidad de la fila.' },
  { tipo: 'lectores', etiqueta: 'Lectores', tablas: 'lector', columnas: COLUMNAS_LECTOR, clave: 'cedula',
    ayuda: 'La cédula se valida con su dígito verificador y no puede repetirse.' },
  { tipo: 'prestamos', etiqueta: 'Préstamos', tablas: 'prestamo + prestamo_detalle', columnas: COLUMNAS_PRESTAMO, clave: 'codigo',
    ayuda: 'Cada fila es un libro prestado. Las filas con el mismo código forman un préstamo y se guardan juntas (si un libro no alcanza, no se guarda ninguna). El lector va por cédula y el libro por ISBN.' },
  { tipo: 'usuarios', etiqueta: 'Usuarios', tablas: 'usuario', columnas: COLUMNAS_USUARIO, clave: 'cedula', soloAdmin: true,
    ayuda: 'Solo para el administrador. La contraseña se guarda cifrada; rol ADMIN o BIBLIOTECARIO (vacío = BIBLIOTECARIO).' },
];

interface Lote {
  numero: number;
  filas: number;
  correctas: number;
  errores: number;
  servidorMs: number;
  totalMs: number;
}

interface Rechazo {
  linea: number;
  clave: string;
  mensaje: string;
}


/**
 * Carga masiva desde CSV por REST (/api/v1/carga/...). El archivo se lee en el navegador, se envía por lotes
 * y cada lote devuelve el resultado de cada fila y el tiempo que tardó el servidor en guardarlo.
 */
@Component({
  selector: 'app-carga',
  imports: [FormsModule, DecimalPipe],
  template: `
    <header class="cabecera-pagina">
      <div>
        <h1>Carga masiva CSV</h1>
        <p>Sube un archivo y se guarda en la base de datos por lotes. Cada fila se valida igual que en los formularios.</p>
      </div>
    </header>

    <div class="pestanas" role="tablist">
      @for (d of destinos(); track d.tipo) {
        <button type="button" role="tab" [class.activa]="tipo() === d.tipo" [disabled]="cargando()" (click)="cambiarTipo(d.tipo)">{{ d.etiqueta }}</button>
      }
    </div>

    <div class="distribucion">
      <section class="tarjeta panel">
        <label class="zona" [class.encima]="arrastrando()" (dragover)="$event.preventDefault(); arrastrando.set(true)"
               (dragleave)="arrastrando.set(false)" (drop)="soltar($event)">
          <input type="file" accept=".csv,text/csv" (change)="elegir($event)" [disabled]="cargando()">
          <span class="icono">⇪</span>
          @if (archivo(); as a) {
            <strong>{{ a.nombre }}</strong>
            <span class="secundario">{{ a.kb | number:'1.0-1' }} KB · {{ filas().length }} filas · separador «{{ a.separador }}»</span>
          } @else {
            <strong>Arrastra tu archivo .csv aquí</strong>
            <span class="secundario">o haz clic para elegirlo</span>
          }
        </label>

        <p class="ayuda-tabla"><span class="etiqueta etq-violeta mono">{{ destino().tablas }}</span> {{ destino().ayuda }}</p>
        <div class="columnas">
          <span class="secundario">Columnas:</span>
          @for (c of columnas(); track c.campo) {
            <code [class.opcional]="!c.obligatoria">{{ c.campo }}</code>
          }
        </div>
        <button class="ejemplo" type="button" (click)="descargarEjemplo()">
          ↓ Descargar CSV de ejemplo de {{ destino().etiqueta.toLowerCase() }} (filas buenas y con errores)
        </button>

        <div class="campo">
          <label for="lote">Filas por lote</label>
          <select id="lote" [ngModel]="tamanoLote()" (ngModelChange)="tamanoLote.set($event)" [disabled]="cargando()">
            @for (n of [5, 25, 50, 100, 250, 500]; track n) { <option [ngValue]="n">{{ n }}</option> }
          </select>
        </div>

        <div class="botones">
          @if (!cargando()) {
            <button class="btn" type="button" [disabled]="!filas().length" (click)="iniciar()">Iniciar carga</button>
            <button class="btn btn-linea" type="button" [disabled]="!archivo()" (click)="limpiar()">Limpiar</button>
          } @else {
            <button class="btn btn-peligro" type="button" (click)="cancelar()">Detener</button>
          }
        </div>
      </section>

      <section class="resultados">
        <div class="tarjeta progreso">
          <div class="fila-progreso">
            <strong>{{ estado() }}</strong>
            <span class="secundario">{{ porcentaje() | number:'1.0-0' }}%</span>
          </div>
          <div class="barra"><div [style.width.%]="porcentaje()" [class.con-errores]="errores() > 0"></div></div>
          @if (lotes().length) {
            <span class="secundario">Lote {{ lotes().length }} de {{ totalLotes() }}</span>
          }
        </div>

        <div class="cifras seis">
          <div class="cifra" style="--c: var(--acento)"><strong>{{ procesadas() }}</strong><span>de {{ filas().length }} filas procesadas</span></div>
          <div class="cifra" style="--c: var(--verde)"><strong>{{ correctas() }}</strong><span>guardadas en la base</span></div>
          <div class="cifra" style="--c: var(--rojo)"><strong>{{ errores() }}</strong><span>con errores</span></div>
          <div class="cifra" style="--c: var(--azul)"><strong>{{ segundos(tiempoTotal()) }}</strong><span>tiempo total</span></div>
          <div class="cifra" style="--c: var(--indigo)"><strong>{{ segundos(tiempoServidor()) }}</strong><span>tiempo en el servidor</span></div>
          <div class="cifra" style="--c: var(--ambar)"><strong>{{ filasPorSegundo() | number:'1.0-1' }}</strong><span>filas por segundo</span></div>
        </div>

        @if (lotes().length) {
          <div class="tarjeta">
            <h2 class="titulo-tabla">Tiempo por lote</h2>
            <div class="tabla-contenedor">
              <table>
                <thead><tr><th>Lote</th><th class="num">Filas</th><th class="num">Correctas</th><th class="num">Errores</th><th class="num">Servidor</th><th class="num">Total (con red)</th></tr></thead>
                <tbody>
                  @for (l of lotes(); track l.numero) {
                    <tr>
                      <td>#{{ l.numero }}</td>
                      <td class="num">{{ l.filas }}</td>
                      <td class="num">{{ l.correctas }}</td>
                      <td class="num">@if (l.errores) { <span class="etiqueta etq-rojo">{{ l.errores }}</span> } @else { 0 }</td>
                      <td class="num mono">{{ l.servidorMs | number:'1.0-1' }} ms</td>
                      <td class="num mono">{{ l.totalMs | number:'1.0-1' }} ms</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        }

        @if (rechazos().length) {
          <div class="tarjeta">
            <div class="cabecera-tabla">
              <h2 class="titulo-tabla">Filas rechazadas ({{ rechazos().length }})</h2>
              <button class="btn btn-linea btn-chico" type="button" (click)="descargarErrores()">↓ Descargar errores</button>
            </div>
            <div class="tabla-contenedor">
              <table>
                <thead><tr><th class="num">Línea</th><th>{{ destino().clave }}</th><th>Motivo</th></tr></thead>
                <tbody>
                  @for (r of rechazos(); track r.linea) {
                    <tr><td class="num mono">{{ r.linea }}</td><td class="mono">{{ r.clave || '—' }}</td><td class="motivo">{{ r.mensaje }}</td></tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        }
      </section>
    </div>
  `,
  styles: `
    .pestanas { display: inline-flex; gap: .25rem; padding: .25rem; background: var(--panel); border: 1px solid var(--borde); border-radius: 999px; margin-bottom: 1.1rem; }
    .pestanas button { border: 0; background: transparent; color: var(--texto-2); font: inherit; font-weight: 600; padding: .45rem 1.1rem; border-radius: 999px; cursor: pointer; }
    .pestanas button.activa { background: linear-gradient(135deg, var(--acento), var(--indigo)); color: #fff; }
    .pestanas button:disabled { cursor: not-allowed; }
    .distribucion { display: grid; grid-template-columns: 340px 1fr; gap: 1.2rem; align-items: start; }
    @media (max-width: 1080px) { .distribucion { grid-template-columns: 1fr; } }
    .panel { padding: 1.3rem; display: flex; flex-direction: column; gap: 1rem; }
    .zona { border: 2px dashed var(--borde-2); border-radius: var(--radio); padding: 1.6rem 1rem; display: flex; flex-direction: column; align-items: center; gap: .3rem; text-align: center; cursor: pointer; transition: border-color .15s, background .15s; }
    .zona:hover, .zona.encima { border-color: var(--acento); background: var(--acento-fondo); }
    .zona input { display: none; }
    .zona .icono { font-size: 1.8rem; color: var(--acento-2); }
    .zona strong { word-break: break-all; }
    .columnas { display: flex; flex-wrap: wrap; gap: .35rem; align-items: center; font-size: .8rem; }
    .columnas code { font-family: var(--mono); background: var(--panel-3); padding: .1rem .4rem; border-radius: 6px; }
    .columnas code.opcional { opacity: .6; }
    .ayuda-tabla { margin: 0; font-size: .85rem; color: var(--texto-2); line-height: 1.5; }
    .ejemplo { color: var(--acento-2); font-size: .85rem; text-decoration: none; background: none; border: 0; padding: 0; text-align: left; cursor: pointer; font: inherit; font-size: .85rem; }
    .ejemplo:hover { text-decoration: underline; }
    .botones { display: flex; gap: .5rem; }
    .botones .btn { flex: 1; }
    .resultados { display: flex; flex-direction: column; gap: 1rem; min-width: 0; }
    .progreso { padding: 1rem 1.2rem; display: flex; flex-direction: column; gap: .5rem; }
    .fila-progreso { display: flex; justify-content: space-between; }
    .barra { height: 10px; background: var(--panel-3); border-radius: 999px; overflow: hidden; }
    .barra div { height: 100%; background: linear-gradient(90deg, var(--acento), var(--indigo)); transition: width .25s; }
    .barra div.con-errores { background: linear-gradient(90deg, var(--acento), var(--rojo)); }
    .cifras.seis { grid-template-columns: repeat(3, 1fr); margin: 0; }
    @media (max-width: 700px) { .cifras.seis { grid-template-columns: repeat(2, 1fr); } }
    .titulo-tabla { font-size: 1rem; margin: 0; padding: 1rem 1.1rem .6rem; }
    .cabecera-tabla { display: flex; justify-content: space-between; align-items: center; padding-right: 1rem; }
    .motivo { color: var(--rojo); font-size: .88rem; }
  `,
})
export class CargaComponent {
  private readonly carga = inject(CargaService);
  private readonly avisos = inject(Notificaciones);
  private readonly auth = inject(AuthService);

  readonly tipo = signal<Tipo>('autores');
  readonly archivo = signal<{ nombre: string; kb: number; separador: string } | null>(null);
  readonly filas = signal<FilaCsv[]>([]);
  readonly arrastrando = signal(false);
  readonly cargando = signal(false);
  readonly lotes = signal<Lote[]>([]);
  readonly rechazos = signal<Rechazo[]>([]);
  readonly tiempoTotal = signal(0);
  readonly estado = signal('Elige un archivo para empezar.');
  readonly tamanoLote = signal(50);
  private detener = false;

  readonly destinos = computed(() => DESTINOS.filter(d => !d.soloAdmin || this.auth.usuario()?.rol === 'ADMIN'));
  readonly destino = computed(() => DESTINOS.find(d => d.tipo === this.tipo())!);
  readonly columnas = computed(() => this.destino().columnas);
  readonly porLotes = computed(() => this.armarLotes(this.filas(), this.tamanoLote()));
  readonly totalLotes = computed(() => Math.max(1, this.porLotes().length));
  readonly correctas = computed(() => this.lotes().reduce((s, l) => s + l.correctas, 0));
  readonly errores = computed(() => this.lotes().reduce((s, l) => s + l.errores, 0));
  readonly procesadas = computed(() => this.correctas() + this.errores());
  readonly tiempoServidor = computed(() => this.lotes().reduce((s, l) => s + l.servidorMs, 0));
  readonly porcentaje = computed(() => (this.filas().length ? (this.procesadas() / this.filas().length) * 100 : 0));
  readonly filasPorSegundo = computed(() => (this.tiempoTotal() > 0 ? this.procesadas() / (this.tiempoTotal() / 1000) : 0));

  segundos(ms: number): string {
    return ms < 1000 ? `${ms.toFixed(0)} ms` : `${(ms / 1000).toFixed(2)} s`;
  }

  cambiarTipo(t: Tipo): void {
    this.tipo.set(t);
    this.limpiar();
  }

  elegir(e: Event): void {
    const input = e.target as HTMLInputElement;
    const f = input.files?.[0];
    if (f) this.leer(f);
    input.value = '';
  }

  soltar(e: DragEvent): void {
    e.preventDefault();
    this.arrastrando.set(false);
    const f = e.dataTransfer?.files?.[0];
    if (f) this.leer(f);
  }

  private async leer(f: File): Promise<void> {
    this.reiniciarResultados();
    if (!/\.csv$/i.test(f.name)) {
      this.avisos.error(`«${f.name}» no es un archivo .csv.`);
      return;
    }
    try {
      const leido = leerCsv(decodificar(await f.arrayBuffer()), this.columnas());
      if (leido.faltantes.length) {
        this.avisos.error(`Al archivo le faltan columnas: ${leido.faltantes.join(', ')}.`);
        this.estado.set('El archivo no tiene las columnas necesarias.');
        return;
      }
      if (!leido.filas.length) {
        this.avisos.error('El archivo solo tiene el encabezado: no hay filas para cargar.');
        return;
      }
      this.archivo.set({ nombre: f.name, kb: f.size / 1024, separador: leido.separador });
      this.filas.set(leido.filas);
      this.estado.set(`Listo para cargar ${leido.filas.length} filas de ${this.tipo()}.`);
    } catch (err) {
      this.avisos.error(`No se pudo leer el archivo: ${(err as Error).message}`);
    }
  }

  async iniciar(): Promise<void> {
    const todas = this.filas();
    if (!todas.length) return;
    this.reiniciarResultados();
    this.cargando.set(true);
    this.detener = false;
    const tipo = this.tipo();
    const lotes = this.porLotes();
    const inicio = performance.now();
    const reloj = setInterval(() => this.tiempoTotal.set(performance.now() - inicio), 100);
    let fallo = false;

    for (const lote of lotes) {
      if (this.detener) break;
      const numero = this.lotes().length + 1;
      this.estado.set(`Enviando lote ${numero} de ${this.totalLotes()}…`);
      const t0 = performance.now();
      try {
        const r = await firstValueFrom(this.carga.enviar(tipo, lote));
        this.lotes.update(ls => [...ls, {
          numero, filas: lote.length, correctas: r.correctas, errores: r.errores,
          servidorMs: r.tiempoServidorMs, totalMs: performance.now() - t0,
        }]);
        const malas = r.resultados.filter(x => !x.correcto);
        if (malas.length) {
          const porLinea = new Map(lote.map(f => [f.fila, f]));
          this.rechazos.update(rs => [...rs, ...malas.map(m => ({
            linea: m.fila,
            clave: String(porLinea.get(m.fila)?.[this.destino().clave] ?? ''),
            mensaje: m.mensaje ?? 'Fila rechazada.',
          }))]);
          const lineas = malas.slice(0, 4).map(m => m.fila).join(', ') + (malas.length > 4 ? '…' : '');
          this.avisos.error(`Lote ${numero}: ${malas.length} ${malas.length === 1 ? 'fila rechazada' : 'filas rechazadas'} (línea ${lineas}).`);
        }
      } catch (e) {
        fallo = true;
        this.avisos.error(`Se detuvo la carga en el lote ${numero}: ${mensajeError(e as HttpErrorResponse)}`);
        break;
      }
    }

    clearInterval(reloj);
    this.tiempoTotal.set(performance.now() - inicio);
    this.cargando.set(false);
    const resumen = `${this.correctas()} guardadas y ${this.errores()} con errores en ${this.segundos(this.tiempoTotal())}`;
    if (fallo) {
      this.estado.set(`Carga interrumpida: ${resumen}.`);
    } else if (this.detener) {
      this.estado.set(`Carga detenida: ${resumen}.`);
      this.avisos.error('Detuviste la carga. Las filas ya enviadas quedaron guardadas.');
    } else if (this.errores()) {
      this.estado.set(`Carga terminada con errores: ${resumen}.`);
      this.avisos.error(`Carga terminada: ${this.errores()} filas no se guardaron. Revisa la tabla de filas rechazadas.`);
    } else {
      this.estado.set(`Carga completa: ${resumen}.`);
      this.avisos.ok(`Carga completa: ${this.correctas()} ${tipo} guardados en ${this.segundos(this.tiempoTotal())}.`);
    }
  }

  cancelar(): void {
    this.detener = true;
    this.estado.set('Deteniendo al terminar el lote actual…');
  }

  limpiar(): void {
    this.archivo.set(null);
    this.filas.set([]);
    this.reiniciarResultados();
    this.estado.set('Elige un archivo para empezar.');
  }

  descargarErrores(): void {
    const filas: (string | number)[][] = [['linea', this.destino().clave, 'motivo']];
    this.rechazos().forEach(r => filas.push([r.linea, r.clave, r.mensaje]));
    const url = URL.createObjectURL(new Blob([escribirCsv(filas)], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `errores-${this.tipo()}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  }

  /**
   * Parte las filas en lotes. En préstamos nunca separa las filas de un mismo código: un préstamo
   * viaja completo en un lote para que el servidor lo guarde en una sola transacción.
   */
  private armarLotes(filas: FilaCsv[], tam: number): FilaCsv[][] {
    if (this.tipo() !== 'prestamos') {
      const lotes: FilaCsv[][] = [];
      for (let i = 0; i < filas.length; i += tam) lotes.push(filas.slice(i, i + tam));
      return lotes;
    }
    const grupos = new Map<string, FilaCsv[]>();
    for (const f of filas) {
      const codigo = String(f['codigo'] || `línea ${f.fila}`);
      grupos.set(codigo, [...(grupos.get(codigo) ?? []), f]);
    }
    const lotes: FilaCsv[][] = [];
    let actual: FilaCsv[] = [];
    for (const g of grupos.values()) {
      if (actual.length && actual.length + g.length > tam) {
        lotes.push(actual);
        actual = [];
      }
      actual.push(...g);
    }
    if (actual.length) lotes.push(actual);
    return lotes;
  }

  /** CSV de ejemplo de la pestaña actual. Los préstamos llevan fechas a partir de hoy para que sigan siendo válidas. */
  async descargarEjemplo(): Promise<void> {
    const tipo = this.tipo();
    let contenido: string;
    if (tipo === 'prestamos') {
      const dia = (n: number) => new Date(Date.now() + n * 86400000).toISOString().slice(0, 10);
      contenido = escribirCsv([
        ['codigo', 'cedula_lector', 'fecha_devolucion', 'isbn', 'cantidad'],
        ['P-001', '1713175071', dia(10), '9780307474728', 1],
        ['P-001', '1713175071', dia(10), '9788497592208', 1],
        ['P-002', '0931811087', dia(14), '9789561123410', 2],
        ['P-003', '1710034065', dia(7), '9780525433422', 1],
        ['P-004', '9999999999', dia(7), '9780307474728', 1],
        ['P-005', '0150000214', dia(7), '9788437604572', 2],
        ['P-006', '1712345675', dia(45), '9789978670019', 1],
        ['P-007', '0931811087', '15-01-2027', '9789561123410', 1],
        ['P-008', '1713175071', dia(5), '9780000000000', 1],
      ]);
    } else {
      contenido = await (await fetch(`assets/csv/${tipo}-ejemplo.csv`)).text();
    }
    const url = URL.createObjectURL(new Blob([contenido], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `${tipo}-ejemplo.csv`;
    a.click();
    URL.revokeObjectURL(url);
  }

  private reiniciarResultados(): void {
    this.lotes.set([]);
    this.rechazos.set([]);
    this.tiempoTotal.set(0);
  }
}
