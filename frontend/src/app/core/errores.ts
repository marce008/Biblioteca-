import { HttpErrorResponse } from '@angular/common/http';
import { AbstractControl, FormGroup } from '@angular/forms';
import { ApiError } from './modelos';

/**
 * Pinta los errores del backend (400 de Bean Validation, 409 de duplicados) debajo de su campo.
 * Acepta rutas de FormArray como "detalles[1].cantidad".
 * Devuelve el mensaje general para mostrarlo arriba si algún error no tiene campo en el formulario.
 */
export function aplicarErroresServidor(form: FormGroup, err: HttpErrorResponse): string | null {
  const api = err.error as Partial<ApiError> | null;
  if (err.status === 0) return 'No hay conexión con el servidor. ¿Está encendido el backend en el puerto 8080?';
  if (!api || typeof api !== 'object') return `Error ${err.status} del servidor.`;

  const sueltos: string[] = [];
  for (const [campo, mensaje] of Object.entries(api.errores ?? {})) {
    const control = buscar(form, campo);
    if (control) {
      control.setErrors({ ...(control.errors ?? {}), servidor: mensaje });
      control.markAsTouched();
    } else {
      sueltos.push(mensaje);
    }
  }
  const tieneCampos = Object.keys(api.errores ?? {}).length > sueltos.length;
  if (sueltos.length) return sueltos.join(' ');
  return tieneCampos ? null : (api.mensaje ?? `Error ${err.status}.`);
}

function buscar(form: FormGroup, ruta: string): AbstractControl | null {
  const partes = ruta.replace(/\[(\d+)\]/g, '.$1').split('.').filter(Boolean);
  return form.get(partes.map(p => (/^\d+$/.test(p) ? Number(p) : p)));
}

/** Mensaje legible para errores que no van a un formulario (eliminar, devolver, cargar listas). */
export function mensajeError(err: HttpErrorResponse): string {
  if (err.status === 0) return 'No hay conexión con el servidor.';
  const api = err.error as Partial<ApiError> | null;
  return api?.mensaje ?? `Error ${err.status}.`;
}
