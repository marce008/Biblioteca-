// Cliente SOAP mínimo: arma el sobre (envelope), lo envía y lee la respuesta o el Fault.
export const NS = 'http://biblioteca.uio.edu/red-nacional';
const URL_SOAP = '/ws/biblioteca';

const escapar = (v) =>
  String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

/** Convierte { isbn: '...', titulo: '...' } en <rn:isbn>...</rn:isbn><rn:titulo>...</rn:titulo> */
export function campos(obj, orden) {
  return orden
    .filter((k) => obj[k] !== undefined && obj[k] !== null && obj[k] !== '')
    .map((k) => `<rn:${k}>${escapar(obj[k])}</rn:${k}>`)
    .join('');
}

export function sobre(operacion, cuerpo) {
  return (
    `<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:rn="${NS}">\n` +
    `  <soapenv:Header/>\n` +
    `  <soapenv:Body>\n` +
    `    <rn:${operacion}Request>${cuerpo}</rn:${operacion}Request>\n` +
    `  </soapenv:Body>\n` +
    `</soapenv:Envelope>`
  );
}

/** Oyentes del registro de mensajes (la pestaña "Mensajes SOAP"). */
const oyentes = [];
export const alEnviar = (fn) => oyentes.push(fn);

/**
 * Envía la operación. Devuelve { ok, doc, fault, ms, estado, peticion, respuesta }.
 * fault = { codigo, mensaje, errores: { campo: mensaje } } cuando el servidor rechaza.
 */
export async function llamar(operacion, cuerpo) {
  const peticion = sobre(operacion, cuerpo);
  const inicio = performance.now();
  let estado = 0;
  let respuesta = '';
  try {
    const r = await fetch(URL_SOAP, {
      method: 'POST',
      headers: { 'Content-Type': 'text/xml; charset=utf-8', SOAPAction: '""' },
      body: peticion,
    });
    estado = r.status;
    respuesta = await r.text();
  } catch {
    respuesta = '';
  }
  const ms = performance.now() - inicio;
  const resultado = { ok: false, doc: null, fault: null, ms, estado, peticion, respuesta, operacion };

  const doc = new DOMParser().parseFromString(respuesta, 'text/xml');
  if (!respuesta || doc.getElementsByTagName('parsererror').length) {
    resultado.fault = {
      codigo: 'Conexion',
      mensaje: estado === 502 || estado === 0
        ? 'No hay conexión con la Biblioteca (backend en el puerto 8080).'
        : `Respuesta no válida del servidor (HTTP ${estado}).`,
      errores: {},
    };
  } else {
    const fault = doc.getElementsByTagNameNS('http://schemas.xmlsoap.org/soap/envelope/', 'Fault')[0];
    if (fault) {
      const errores = {};
      for (const e of fault.getElementsByTagNameNS(NS, 'error')) {
        errores[texto(e, 'campo')] = texto(e, 'mensaje');
      }
      resultado.fault = {
        codigo: fault.getElementsByTagName('faultcode')[0]?.textContent ?? '',
        mensaje: fault.getElementsByTagName('faultstring')[0]?.textContent ?? 'Error del servidor',
        errores,
      };
    } else {
      resultado.ok = true;
      resultado.doc = doc;
    }
  }
  oyentes.forEach((fn) => fn(resultado));
  return resultado;
}

/** Texto del primer hijo <rn:nombre> de un elemento. */
export function texto(el, nombre) {
  return el?.getElementsByTagNameNS(NS, nombre)[0]?.textContent ?? '';
}

/** Lee un <rn:libro> de tipo datosLibro a objeto. */
export function leerLibro(el) {
  const c = ['id', 'isbn', 'titulo', 'autor', 'anioPublicacion', 'genero', 'precioReposicion',
    'ejemplaresTotal', 'ejemplaresDisponibles', 'disponible', 'origen', 'fechaRegistro'];
  return Object.fromEntries(c.map((k) => [k, texto(el, k)]));
}
