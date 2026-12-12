import { Routes } from '@angular/router';
import { adminGuard, authGuard, invitadoGuard } from './core/auth.guard';
import { LoginComponent } from './paginas/login.component';
import { MarcoComponent } from './paginas/marco.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, canActivate: [invitadoGuard], title: 'Ingresar · Biblioteca' },
  { path: 'registro', canActivate: [invitadoGuard], loadComponent: () => import('./paginas/registro.component').then(m => m.RegistroComponent), title: 'Crear cuenta · Biblioteca' },
  {
    path: '',
    component: MarcoComponent,
    canActivate: [authGuard],
    children: [
      { path: 'libros', loadComponent: () => import('./paginas/libros.component').then(m => m.LibrosComponent), title: 'Catálogo · Biblioteca' },
      { path: 'prestamos', loadComponent: () => import('./paginas/prestamos.component').then(m => m.PrestamosComponent), title: 'Préstamos · Biblioteca' },
      { path: 'lectores', loadComponent: () => import('./paginas/lectores.component').then(m => m.LectoresComponent), title: 'Lectores · Biblioteca' },
      { path: 'autores', loadComponent: () => import('./paginas/autores.component').then(m => m.AutoresComponent), title: 'Autores · Biblioteca' },
      { path: 'carga', loadComponent: () => import('./paginas/carga.component').then(m => m.CargaComponent), title: 'Carga CSV · Biblioteca' },
      { path: 'usuarios', canActivate: [adminGuard], loadComponent: () => import('./paginas/usuarios.component').then(m => m.UsuariosComponent), title: 'Usuarios · Biblioteca' },
      { path: '', pathMatch: 'full', redirectTo: 'libros' },
    ],
  },
  { path: '**', redirectTo: '' },
];
