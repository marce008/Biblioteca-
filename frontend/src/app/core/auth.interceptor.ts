import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Rutas que no llevan el token del usuario ni cierran la sesión con un 401. */
const SIN_SESION = ['/auth/login', '/auth/registro', '/auth/logout'];

/**
 * Agrega "Authorization: Bearer <token>" a cada llamada al API y cierra la sesión si el token ya no vale.
 * El backend indica en la cabecera X-Sesion si la sesión se cerró por inactividad, para mostrar ese aviso.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.token;
  const sinSesion = SIN_SESION.some(ruta => req.url.endsWith(ruta));
  const conToken = token && !sinSesion && !req.headers.has('Authorization')
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(conToken).pipe(
    catchError((err: HttpErrorResponse) => {
      if (err.status === 401 && !sinSesion && auth.autenticado()) {
        auth.cerrarSesion(err.headers?.get('X-Sesion') === 'inactiva' ? 'inactividad' : 'expirada');
      }
      return throwError(() => err);
    })
  );
};
