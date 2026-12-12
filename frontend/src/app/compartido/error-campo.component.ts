import { Component, input } from '@angular/core';
import { AbstractControl } from '@angular/forms';

/** Muestra el primer error de un control, con un mensaje claro, solo cuando el usuario ya lo tocó. */
@Component({
  selector: 'app-error-campo',
  template: `
    @if (control()?.invalid && (control()?.touched || control()?.dirty)) {
      <span class="error-campo" role="alert">{{ mensaje() }}</span>
    }
  `,
})
export class ErrorCampoComponent {
  readonly control = input<AbstractControl | null>(null);
  /** Nombre del campo para los mensajes genéricos ("El título es obligatorio"). */
  readonly nombre = input('Este campo');

  mensaje(): string {
    const e = this.control()?.errors;
    if (!e) return '';
    if (e['servidor']) return e['servidor'];
    if (e['required']) return `${this.nombre()} es obligatorio.`;
    if (e['minlength']) return `${this.nombre()} necesita al menos ${e['minlength'].requiredLength} caracteres.`;
    if (e['maxlength']) return `${this.nombre()} admite como máximo ${e['maxlength'].requiredLength} caracteres.`;
    if (e['min']) return `El valor mínimo es ${e['min'].min}.`;
    if (e['max']) return `El valor máximo es ${e['max'].max}.`;
    if (e['email']) return 'El correo no tiene un formato válido.';
    if (e['pattern']) return e['patternMensaje'] ?? `${this.nombre()} no tiene el formato esperado.`;
    // Validadores propios: el valor del error ya es el mensaje.
    const propio = Object.values(e).find(v => typeof v === 'string');
    return (propio as string) ?? `${this.nombre()} no es válido.`;
  }
}
