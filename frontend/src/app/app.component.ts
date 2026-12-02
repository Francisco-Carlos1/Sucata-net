import { Component } from '@angular/core';
import { Router, NavigationEnd } from '@angular/router';
import { AuthService, NotificationService } from './core/services';
import { filter } from 'rxjs';

@Component({
  selector: 'app-root',
  templateUrl: './app.component.html',
  styleUrls: ['./app.component.css']
})
export class AppComponent {
  showNav = false;
  activeRoute = '';
  /** Menu "Mais" do celular (Cadastro, Usuários, Sair) */
  maisAberto = false;

  constructor(
    public auth: AuthService,
    public notifications: NotificationService,
    private router: Router
  ) {
    this.router.events.pipe(
      filter(e => e instanceof NavigationEnd)
    ).subscribe((e: any) => {
      this.showNav = !e.urlAfterRedirects.includes('/login');
      this.activeRoute = e.urlAfterRedirects;
      this.maisAberto = false;
    });
  }

  isActive(path: string): boolean {
    return this.activeRoute.startsWith(path);
  }
}
