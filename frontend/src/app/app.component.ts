import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { NotificacionesComponent } from './compartido/notificaciones';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, NotificacionesComponent],
  template: `<router-outlet /><app-notificaciones />`,
})
export class AppComponent {}
