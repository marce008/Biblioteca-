// Simulador de la Red Nacional de Bibliotecas (sistema externo).
// Sirve la página estática y reenvía /ws/* al backend de la Biblioteca, para que el navegador
// hable con SOAP sin problemas de CORS. Sin dependencias: solo Node 18+.
//
//   node server.mjs                    → http://localhost:4300
//   PORT=4400 BACKEND=http://host:8080 node server.mjs

import { createServer, request as httpRequest } from 'node:http';
import { readFile } from 'node:fs/promises';
import { extname, join, normalize, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const PUERTO = Number(process.env.PORT ?? 4300);
const BACKEND = new URL(process.env.BACKEND ?? 'http://localhost:8080');
const PUBLICO = join(dirname(fileURLToPath(import.meta.url)), 'public');

const TIPOS = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.csv': 'text/csv; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.xml': 'text/xml; charset=utf-8',
};

function reenviarAlBackend(req, res) {
  const destino = httpRequest(
    {
      hostname: BACKEND.hostname,
      port: BACKEND.port || 80,
      path: req.url,
      method: req.method,
      headers: { ...req.headers, host: BACKEND.host },
    },
    (respuesta) => {
      res.writeHead(respuesta.statusCode ?? 502, respuesta.headers);
      respuesta.pipe(res);
    }
  );
  destino.on('error', () => {
    res.writeHead(502, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end(`No se pudo conectar con la Biblioteca en ${BACKEND.origin}. ¿Está encendido el backend?`);
  });
  req.pipe(destino);
}

async function servirArchivo(req, res) {
  const ruta = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  const relativa = normalize(ruta === '/' ? '/index.html' : ruta).replace(/^([/\\])+/, '');
  const archivo = join(PUBLICO, relativa);
  if (!archivo.startsWith(PUBLICO)) {
    res.writeHead(403).end();
    return;
  }
  try {
    const contenido = await readFile(archivo);
    res.writeHead(200, { 'Content-Type': TIPOS[extname(archivo)] ?? 'application/octet-stream', 'Cache-Control': 'no-cache' });
    res.end(contenido);
  } catch {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' }).end('No encontrado');
  }
}

createServer((req, res) => {
  if (req.url.startsWith('/ws')) return reenviarAlBackend(req, res);
  return servirArchivo(req, res);
}).listen(PUERTO, () => {
  console.log(`Red Nacional de Bibliotecas (simulador) en http://localhost:${PUERTO}`);
  console.log(`SOAP → ${BACKEND.origin}/ws/biblioteca`);
});
