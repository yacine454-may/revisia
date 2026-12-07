import { Component, computed, effect, inject } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Api, errorMessage } from './core/api';
import { AuthService } from './core/auth';
import { TeacherNotifications } from './core/notifications';

const LINKS = {
  TEACHER: [
    { path: '/teacher/courses', icon: 'menu_book', label: 'Mes cours' },
    { path: '/teacher/quizzes', icon: 'quiz', label: 'Mes quiz' },
    { path: '/teacher/dashboard', icon: 'insights', label: 'Tableau de bord' },
  ],
  STUDENT: [
    { path: '/student/quizzes', icon: 'school', label: 'Quiz' },
    { path: '/student/results', icon: 'emoji_events', label: 'Mes résultats' },
  ],
};

/** [FRONTEND] Coquille de l'application : barre latérale (menu selon le rôle) + page courante. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatIconModule, MatMenuModule],
  template: `
    @if (auth.user(); as user) {
      <div class="shell">
        <aside class="sidebar">
          <a routerLink="/" class="brand"><span class="logo"><mat-icon>auto_awesome</mat-icon></span>RévisIA</a>
          <span class="chip primary role">{{ auth.isTeacher() ? 'Espace enseignant' : 'Espace étudiant' }}</span>
          <nav>
            @for (link of links(); track link.path) {
              <a [routerLink]="link.path" routerLinkActive="active"><mat-icon>{{ link.icon }}</mat-icon><span>{{ link.label }}</span></a>
            }
          </nav>
          <button class="user" [matMenuTriggerFor]="menu" aria-label="Menu du compte">
            @if (user.avatarUrl) { <img [src]="user.avatarUrl" alt="" /> }
            <span class="who"><strong>{{ user.name }}</strong><small>{{ user.email }}</small></span>
            <mat-icon>unfold_more</mat-icon>
          </button>
          <mat-menu #menu="matMenu">
            <label mat-menu-item>
              <mat-icon>photo_camera</mat-icon> Changer d'avatar
              <input type="file" accept="image/png,image/jpeg,image/webp" hidden (change)="changeAvatar($event)" />
            </label>
            <button mat-menu-item (click)="auth.logout()"><mat-icon>logout</mat-icon> Se déconnecter</button>
          </mat-menu>
        </aside>
        <main class="content"><router-outlet /></main>
      </div>
    } @else {
      <router-outlet />
    }
  `,
  styles: `
    .shell { display: grid; grid-template-columns: 260px 1fr; min-height: 100vh; }
    .sidebar { position: sticky; top: 0; height: 100vh; display: flex; flex-direction: column; gap: 6px; padding: 22px 14px;
               background: var(--mat-sys-surface-container-lowest); border-right: 1px solid var(--mat-sys-outline-variant); }
    .brand { display: flex; align-items: center; gap: 10px; padding: 0 8px 14px; color: inherit; text-decoration: none;
             font: var(--mat-sys-title-large); font-weight: 800; }
    .logo { display: grid; place-items: center; width: 38px; height: 38px; border-radius: 12px; background: var(--gradient); color: #fff; }
    .role { align-self: flex-start; margin: 0 8px 16px; }
    nav { flex: 1; display: flex; flex-direction: column; gap: 4px; }
    nav a { display: flex; align-items: center; gap: 12px; padding: 11px 14px; border-radius: 12px; text-decoration: none;
            color: var(--mat-sys-on-surface-variant); font: var(--mat-sys-label-large); }
    nav a:hover { background: var(--mat-sys-surface-container); }
    nav a.active { background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .user { display: flex; align-items: center; gap: 10px; padding: 10px; border: 0; border-radius: 14px; cursor: pointer;
            background: var(--mat-sys-surface-container); color: inherit; font: inherit; text-align: left; }
    .user img { width: 38px; height: 38px; border-radius: 50%; }
    .who { flex: 1; min-width: 0; display: flex; flex-direction: column; font: var(--mat-sys-body-medium); }
    .who small { color: var(--mat-sys-on-surface-variant); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .content { min-width: 0; width: 100%; max-width: 1200px; padding: 36px clamp(16px, 4vw, 48px) 64px; }

    /* Téléphone / petite fenêtre : la barre latérale devient une barre en haut */
    @media (max-width: 860px) {
      .shell { grid-template-columns: 1fr; grid-template-rows: auto 1fr; }
      .sidebar { z-index: 10; height: auto; flex-direction: row; align-items: center; padding: 8px 12px;
                 border-right: 0; border-bottom: 1px solid var(--mat-sys-outline-variant); }
      .brand { padding: 0; font-size: 0; }
      .role, .who, .user > mat-icon, nav a span { display: none; }
      nav { flex-direction: row; justify-content: center; }
      .user { padding: 2px; background: none; }
      .content { padding-top: 24px; }
    }
  `,
})
export class App {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);
  private readonly notifications = inject(TeacherNotifications);

  protected readonly links = computed(() => (this.auth.isTeacher() ? LINKS.TEACHER : LINKS.STUDENT));

  constructor() {
    // Les enseignants reçoivent les notifications de fin de génération tant qu'ils sont connectés.
    effect(() => (this.auth.isTeacher() ? this.notifications.start() : this.notifications.stop()));
  }

  protected changeAvatar(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) return;
    this.api.uploadAvatar(file).subscribe({
      next: (user) => this.auth.updateUser(user),
      error: (e) => this.snackBar.open(errorMessage(e), 'OK', { duration: 5000 }),
    });
  }
}
