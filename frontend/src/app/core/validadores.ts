import { AbstractControl, FormArray, ValidationErrors, ValidatorFn } from '@angular/forms';

/**
 * Primera barrera de validación (en el navegador). Repite las reglas del backend para avisar
 * antes de enviar; el backend las vuelve a comprobar igual.
 */

export function normalizarIsbn(valor: string): string {
  return (valor ?? '').replace(/[\s-]/g, '');
}

/** ISBN-13: empieza por 978/979 y el último dígito cuadra con los pesos 1 y 3 alternados. */
export const isbn13: ValidatorFn = (c: AbstractControl): ValidationErrors | null => {
  const v = normalizarIsbn(c.value);
  if (!v) return null; // de "obligatorio" se encarga Validators.required
  if (!/^\d{13}$/.test(v)) return { isbn: 'El ISBN debe tener 13 dígitos (se aceptan guiones).' };
  if (!/^97[89]/.test(v)) return { isbn: 'El ISBN-13 empieza por 978 o 979.' };
  let suma = 0;
  for (let i = 0; i < 12; i++) suma += Number(v[i]) * (i % 2 === 0 ? 1 : 3);
  const control = (10 - (suma % 10)) % 10;
  return control === Number(v[12]) ? null : { isbn: 'El ISBN no es válido (dígito de control incorrecto).' };
};

/** Cédula ecuatoriana: provincia 01–24, tercer dígito < 6 y dígito verificador por módulo 10. */
export const cedula: ValidatorFn = (c: AbstractControl): ValidationErrors | null => {
  const v = (c.value ?? '').trim();
  if (!v) return null;
  if (!/^\d{10}$/.test(v)) return { cedula: 'La cédula tiene 10 dígitos.' };
  const provincia = Number(v.slice(0, 2));
  if (provincia < 1 || provincia > 24) return { cedula: 'Los dos primeros dígitos (provincia) deben ir de 01 a 24.' };
  if (Number(v[2]) >= 6) return { cedula: 'El tercer dígito debe ser menor que 6.' };
  let suma = 0;
  for (let i = 0; i < 9; i++) {
    let d = Number(v[i]) * (i % 2 === 0 ? 2 : 1);
    if (d > 9) d -= 9;
    suma += d;
  }
  const verificador = (10 - (suma % 10)) % 10;
  return verificador === Number(v[9]) ? null : { cedula: 'La cédula no es válida (dígito verificador incorrecto).' };
};

const PROVINCIAS = ['Azuay', 'Bolívar', 'Cañar', 'Carchi', 'Cotopaxi', 'Chimborazo', 'El Oro', 'Esmeraldas',
  'Guayas', 'Imbabura', 'Loja', 'Los Ríos', 'Manabí', 'Morona Santiago', 'Napo', 'Pastaza', 'Pichincha',
  'Tungurahua', 'Zamora Chinchipe', 'Galápagos', 'Sucumbíos', 'Orellana', 'Santo Domingo de los Tsáchilas',
  'Santa Elena'];

/** Provincia de una cédula válida (dos primeros dígitos), para mostrarla como confirmación. */
export function provinciaDeCedula(valor: string): string {
  return PROVINCIAS[Number((valor ?? '').slice(0, 2)) - 1] ?? '';
}

/** Contraseña: al menos una letra y un número (igual que el backend). */
export const claveSegura: ValidatorFn = (c: AbstractControl): ValidationErrors | null => {
  const v: string = c.value ?? '';
  if (!v) return null;
  return /[A-Za-z]/.test(v) && /\d/.test(v) ? null : { clave: 'La contraseña debe tener al menos una letra y un número.' };
};

/** En un FormGroup: la confirmación debe coincidir con la contraseña. */
export const clavesIguales: ValidatorFn = (g: AbstractControl): ValidationErrors | null => {
  const clave = g.get('password')?.value;
  const conf = g.get('confirmacion')?.value;
  return !conf || clave === conf ? null : { distinta: 'Las contraseñas no coinciden.' };
};

/** Fecha (yyyy-MM-dd) entre mañana y hoy + dias. */
export function fechaEntreMananaY(dias: number): ValidatorFn {
  return (c: AbstractControl): ValidationErrors | null => {
    if (!c.value) return null;
    const f = new Date(c.value + 'T00:00:00');
    const hoy = new Date(); hoy.setHours(0, 0, 0, 0);
    const limite = new Date(hoy); limite.setDate(limite.getDate() + dias);
    if (f <= hoy) return { fecha: 'La devolución debe ser posterior a hoy.' };
    if (f > limite) return { fecha: `El plazo máximo es de ${dias} días.` };
    return null;
  };
}

/** En un FormArray de detalles, no se puede repetir el mismo libro. */
export const librosSinRepetir: ValidatorFn = (c: AbstractControl): ValidationErrors | null => {
  const filas = (c as FormArray).controls;
  const vistos = new Set<number>();
  for (const fila of filas) {
    const id = Number(fila.get('libroId')?.value);
    if (!id) continue;
    if (vistos.has(id)) return { repetido: 'Un mismo libro aparece dos veces: usa la cantidad.' };
    vistos.add(id);
  }
  return null;
};

export function hoyMas(dias: number): string {
  const d = new Date();
  d.setDate(d.getDate() + dias);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
