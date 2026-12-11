import { alEnviar, campos, leerLibro, llamar, NS, texto } from './soap.js';
import { decodificar, escribirCsv, leerCsv } from './csv.js';

const $ = (sel) => document.querySelector(sel);
const ORDEN_LIBRO = ['isbn', 'titulo', 'autor', 'nacionalidadAutor', 'anioPublicacion', 'genero', 'precioReposicion', 'ejemplares'];

const html = (s) => String(s ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const ms = (v) => (v >= 1000 ? `${(v / 1000).toFixed(2)} s` : `${Math.round(v)} ms`);

// ------------------------------------------------------------------ avisos
function avisar(textoAviso, tipo = 'ok') {
  const el = document.createElement('div');
  el.className = `aviso ${tipo === 'error' ? 'error' : ''}`;
  el.textContent = textoAviso;
  $('#avisos').append(el);
  setTimeout(() => el.remove(), tipo === 'error' ? 7000 : 4000);
}

// ------------------------------------------------------------------ pestañas
document.querySelectorAll('.pestanas button').forEach((b) =>
  b.addEventListener('click', () => {
    document.querySelectorAll('.pestanas button').forEach((x) => x.classList.toggle('activa', x === b));
    document.querySelectorAll('.panel').forEach((p) => p.classList.toggle('activo', p.id === b.dataset.panel));
  })
);

// ------------------------------------------------------------------ estado del servicio
async function comprobarConexion() {
  const el = $('#conexion');
  try {
    const r = await fetch('/ws/biblioteca?wsdl', { cache: 'no-store' });
    const ok = r.ok && (await r.text()).includes('RedNacionalService');
    el.className = `conexion ${ok ? 'ok' : 'mal'}`;
    $('#conexion-texto').textContent = ok ? 'Biblioteca en línea' : 'Biblioteca no responde';
  } catch {
    el.className = 'conexion mal';
    $('#conexion-texto').textContent = 'Biblioteca no responde';
  }
}
comprobarConexion();
setInterval(comprobarConexion, 15000);

// ------------------------------------------------------------------ registro de mensajes
let totalMensajes = 0;
alEnviar((r) => {
  totalMensajes++;
  $('#contador-mensajes').textContent = totalMensajes;
  const d = document.createElement('details');
  d.className = 'mensaje';
  const estado = r.ok ? '<span class="estado-ok">OK</span>' : `<span class="estado-mal">Fault</span>`;
  d.innerHTML = `
    <summary><span class="op">${r.operacion}</span> ${estado} <span>HTTP ${r.estado || '—'} · ${ms(r.ms)}</span>
      <span class="hora">${new Date().toLocaleTimeString()}</span></summary>
    <div class="sobres">
      <div><h4>Petición <button class="copiar" type="button">Copiar</button></h4><pre></pre></div>
      <div><h4>Respuesta</h4><pre></pre></div>
    </div>`;
  const [pre1, pre2] = d.querySelectorAll('pre');
  pre1.textContent = r.peticion.length > 20000 ? r.peticion.slice(0, 20000) + '\n… (recortado)' : r.peticion;
  pre2.textContent = formatearXml(r.respuesta).slice(0, 20000) || '(sin respuesta)';
  d.querySelector('.copiar').addEventListener('click', () => navigator.clipboard?.writeText(r.peticion).then(() => avisar('Sobre copiado.')));
  $('#lista-mensajes').prepend(d);
  // Se guardan los últimos 30 para no llenar la memoria en cargas grandes.
  while ($('#lista-mensajes').children.length > 30) $('#lista-mensajes').lastElementChild.remove();
});

function formatearXml(xml) {
  if (!xml) return '';
  let nivel = 0;
  return xml.replace(/>\s*</g, '>\n<').split('\n').map((linea) => {
    if (/^<\/\w/.test(linea)) nivel = Math.max(0, nivel - 1);
    const salida = '  '.repeat(nivel) + linea;
    if (/^<\w[^>]*[^/]>$/.test(linea) && !/<\/.+>$/.test(linea)) nivel++;
    return salida;
  }).join('\n');
}

// ------------------------------------------------------------------ consultarLibro
$('#form-consultar').addEventListener('submit', async (e) => {
  e.preventDefault();
  const isbn = $('#isbn-consulta').value.trim();
  const caja = $('#resultado-consulta');
  caja.innerHTML = '<div class="tarjeta">Consultando…</div>';
  const r = await llamar('consultarLibro', campos({ isbn }, ['isbn']));
  if (!r.ok) {
    caja.innerHTML = tarjetaFault(r.fault);
    return;
  }
  const l = leerLibro(r.doc.getElementsByTagNameNS(NS, 'libro')[0]);
  caja.innerHTML = `
    <div class="tarjeta exito">
      <h3>${html(l.titulo)}</h3>
      <dl class="ficha">
        <dt>ISBN</dt><dd>${html(l.isbn)}</dd>
        <dt>Autor</dt><dd>${html(l.autor)}</dd>
        <dt>Año · género</dt><dd>${html(l.anioPublicacion)} · ${html(l.genero)}</dd>
        <dt>Disponibilidad</dt><dd class="${l.disponible === 'true' ? 'disponible' : 'agotado'}">
          ${l.disponible === 'true' ? 'Disponible' : 'Sin ejemplares'} — ${html(l.ejemplaresDisponibles)} de ${html(l.ejemplaresTotal)}</dd>
        <dt>Precio de reposición</dt><dd>$${html(l.precioReposicion)}</dd>
        <dt>Origen</dt><dd>${l.origen === 'RED_NACIONAL' ? 'Registrado por la Red Nacional' : 'Catálogo propio de la Biblioteca'}</dd>
        <dt>Id en la Biblioteca</dt><dd>${html(l.id)}</dd>
      </dl>
    </div>`;
});

function tarjetaFault(f) {
  const lista = Object.entries(f.errores);
  return `
    <div class="tarjeta fault">
      <h3>SOAP Fault · ${html(f.codigo)}</h3>
      <p>${html(lista.length ? 'La Biblioteca rechazó la solicitud:' : f.mensaje)}</p>
      ${lista.length ? `<ul>${lista.map(([c, m]) => `<li><code>${html(c)}</code> ${html(m)}</li>`).join('')}</ul>` : ''}
    </div>`;
}

// ------------------------------------------------------------------ registrarLibro
const formRegistro = $('#form-registrar');

function limpiarErroresRegistro() {
  formRegistro.querySelectorAll('small[data-error]').forEach((s) => (s.textContent = ''));
  formRegistro.querySelectorAll('input').forEach((i) => i.classList.remove('con-error'));
}

function isbnAleatorio() {
  // ISBN-13 válido con prefijo 978-9942 (Ecuador) y dígito de control calculado.
  const base = '9789942' + String(Math.floor(Math.random() * 1e5)).padStart(5, '0');
  let suma = 0;
  for (let i = 0; i < 12; i++) suma += Number(base[i]) * (i % 2 === 0 ? 1 : 3);
  return base + ((10 - (suma % 10)) % 10);
}

function llenar(valores) {
  limpiarErroresRegistro();
  for (const [k, v] of Object.entries(valores)) formRegistro.elements[k].value = v;
}

$('#btn-ejemplo').addEventListener('click', () =>
  llenar({ isbn: isbnAleatorio(), titulo: 'La emancipada', autor: 'Miguel Riofrío', nacionalidadAutor: 'Ecuatoriana',
    anioPublicacion: '1863', genero: 'NOVELA', precioReposicion: '9.75', ejemplares: '2' }));

$('#btn-invalido').addEventListener('click', () =>
  llenar({ isbn: '9780000000001', titulo: 'X', autor: 'R2-D2', nacionalidadAutor: '', anioPublicacion: 'mil novecientos',
    genero: 'FANTASIA', precioReposicion: '-4', ejemplares: '5000' }));

formRegistro.addEventListener('submit', async (e) => {
  e.preventDefault();
  limpiarErroresRegistro();
  const datos = Object.fromEntries(new FormData(formRegistro));
  const caja = $('#resultado-registro');
  caja.innerHTML = '<div class="tarjeta">Enviando…</div>';
  const r = await llamar('registrarLibro', `<rn:libro>${campos(datos, ORDEN_LIBRO)}</rn:libro>`);
  if (!r.ok) {
    for (const [campo, msg] of Object.entries(r.fault.errores)) {
      const s = formRegistro.querySelector(`small[data-error="${campo}"]`);
      if (s) {
        s.textContent = msg;
        formRegistro.elements[campo]?.classList.add('con-error');
      }
    }
    caja.innerHTML = tarjetaFault(r.fault);
    avisar('La Biblioteca rechazó el libro. Revisa los campos marcados.', 'error');
    return;
  }
  const l = leerLibro(r.doc.getElementsByTagNameNS(NS, 'libro')[0]);
  caja.innerHTML = `
    <div class="tarjeta exito">
      <h3>${html(texto(r.doc, 'mensaje'))}</h3>
      <p>«${html(l.titulo)}» de ${html(l.autor)} ya aparece en el catálogo de la Biblioteca con la etiqueta <b>Red Nacional</b>.</p>
    </div>`;
  avisar(`«${l.titulo}» registrado (id ${l.id}).`);
});

// ------------------------------------------------------------------ cargarLibros
let librosCsv = [];
let errores = [];

const zona = $('#soltar');
zona.addEventListener('dragover', (e) => { e.preventDefault(); zona.classList.add('encima'); });
zona.addEventListener('dragleave', () => zona.classList.remove('encima'));
zona.addEventListener('drop', (e) => {
  e.preventDefault();
  zona.classList.remove('encima');
  if (e.dataTransfer.files[0]) abrirArchivo(e.dataTransfer.files[0]);
});
$('#archivo').addEventListener('change', (e) => e.target.files[0] && abrirArchivo(e.target.files[0]));

async function abrirArchivo(archivo) {
  librosCsv = [];
  $('#btn-cargar').disabled = true;
  $('#archivo-nombre').textContent = archivo.name;
  try {
    const { libros, faltantes, separador } = leerCsv(decodificar(await archivo.arrayBuffer()));
    if (faltantes.length) throw new Error(`Faltan columnas obligatorias: ${faltantes.join(', ')}.`);
    if (!libros.length) throw new Error('El archivo no tiene filas de datos.');
    librosCsv = libros;
    $('#archivo-info').textContent = `${libros.length} filas · separador «${separador}»`;
    $('#btn-cargar').disabled = false;
  } catch (err) {
    $('#archivo-info').textContent = err.message;
    avisar(err.message, 'error');
  }
}

$('#btn-cargar').addEventListener('click', async () => {
  const tamano = Math.min(500, Math.max(1, Number($('#lote').value) || 100));
  const lotes = [];
  for (let i = 0; i < librosCsv.length; i += tamano) lotes.push(librosCsv.slice(i, i + tamano));

  errores = [];
  let correctos = 0, procesados = 0, tiempoServidor = 0;
  $('#lotes-cuerpo').innerHTML = '';
  $('#errores-cuerpo').innerHTML = '';
  ['#progreso', '#estadisticas', '#lotes'].forEach((s) => $(s).classList.remove('oculto'));
  $('#errores').classList.add('oculto');
  $('#btn-cargar').disabled = true;
  const inicio = performance.now();

  const pintar = () => {
    const total = performance.now() - inicio;
    $('#e-total').textContent = librosCsv.length;
    $('#e-ok').textContent = correctos;
    $('#e-error').textContent = errores.length;
    $('#e-tiempo').textContent = ms(total);
    $('#e-servidor').textContent = ms(tiempoServidor);
    $('#e-ritmo').textContent = total > 0 ? Math.round((procesados / total) * 1000) : 0;
    const pct = Math.round((procesados / librosCsv.length) * 100);
    $('#progreso-relleno').style.width = pct + '%';
    $('#progreso-texto').textContent = `${procesados} de ${librosCsv.length} filas (${pct} %)`;
  };
  pintar();

  for (let n = 0; n < lotes.length; n++) {
    const lote = lotes[n];
    const cuerpo = lote.map((l) => `<rn:libro><rn:fila>${l.fila}</rn:fila>${campos(l, ORDEN_LIBRO)}</rn:libro>`).join('');
    const r = await llamar('cargarLibros', cuerpo);
    let okLote = 0, malLote = 0, servidorLote = 0;

    if (r.ok) {
      servidorLote = Number(texto(r.doc, 'tiempoServidorMs')) || 0;
      const porFila = new Map(lote.map((l) => [String(l.fila), l]));
      for (const res of r.doc.getElementsByTagNameNS(NS, 'resultado')) {
        if (texto(res, 'estado') === 'OK') okLote++;
        else {
          malLote++;
          const fila = texto(res, 'fila');
          const l = porFila.get(fila) ?? {};
          errores.push({ fila, isbn: l.isbn ?? '', titulo: l.titulo ?? '', motivo: texto(res, 'mensaje') });
        }
      }
    } else {
      // Todo el lote falló (conexión o Fault del lote completo).
      malLote = lote.length;
      lote.forEach((l) => errores.push({ fila: l.fila, isbn: l.isbn, titulo: l.titulo, motivo: r.fault.mensaje }));
      avisar(`Lote ${n + 1}: ${r.fault.mensaje}`, 'error');
    }

    correctos += okLote;
    procesados += lote.length;
    tiempoServidor += servidorLote;
    $('#lotes-cuerpo').insertAdjacentHTML('beforeend',
      `<tr><td>${n + 1}</td><td>${lote.length}</td><td>${okLote}</td><td>${malLote}</td><td>${ms(r.ms)}</td><td>${ms(servidorLote)}</td></tr>`);
    pintar();
  }

  if (errores.length) {
    $('#errores').classList.remove('oculto');
    $('#errores-cuerpo').innerHTML = errores.slice(0, 500).map((e) =>
      `<tr><td>${html(e.fila)}</td><td>${html(e.isbn)}</td><td>${html(e.titulo)}</td><td>${html(e.motivo)}</td></tr>`).join('');
    avisar(`${errores.length} ${errores.length === 1 ? 'fila fue rechazada' : 'filas fueron rechazadas'}. Revisa la tabla de errores.`, 'error');
  }
  avisar(`Carga terminada: ${correctos} de ${librosCsv.length} libros registrados en ${ms(performance.now() - inicio)}.`);
  $('#btn-cargar').disabled = false;
});

$('#btn-descargar-errores').addEventListener('click', () => {
  const csv = escribirCsv([['linea', 'isbn', 'titulo', 'motivo'], ...errores.map((e) => [e.fila, e.isbn, e.titulo, e.motivo])]);
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }));
  a.download = 'errores-carga.csv';
  a.click();
  URL.revokeObjectURL(a.href);
});
