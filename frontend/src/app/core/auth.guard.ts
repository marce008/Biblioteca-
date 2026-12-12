import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Sin sesión no se entra a las pantallas internas. */
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.autenticado() ? true : inject(Router).createUrlTree(['/login']);
};

/** Con sesión no tiene sentido volver al login. */
export const invitadoGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.autenticado() ? inject(Router).createUrlTree(['/libros']) : true;
};

/** Solo el administrador entra a Usuarios (el backend igual responde 403 a los demás). */
export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.usuario()?.rol === 'ADMIN' ? true : inject(Router).createUrlTree(['/libros']);
};
