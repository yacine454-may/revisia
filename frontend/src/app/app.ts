import { Component, effect, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { UserApi } from './core/api';
import { errorMessage } from './core/auth.interceptor';
import { AuthService } from './core/auth.service';
import { TeacherNotificationsService } from './core/teacher-notifications.service';

/** [FRONTEND] Coquille de l'application : barre de navigation selon le rôle + zone des pages. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatToolbarModule, MatButtonModule, MatIconModule, MatMenuModule],
  template: `
    @if (auth.user(); as user) {
      <mat-toolbar class="toolbar">
        <a routerLink="/" class="brand"><mat-icon>school</mat-icon> RévisIA</a>
        <nav>
          @if (auth.isTeacher()) {
            <a mat-button routerLink="/teacher/courses" routerLinkActive="active"><mat-icon>menu_book</mat-icon> Mes cours</a>
            <a mat-button routerLink="/teacher/quizzes" routerLinkActive="active"><mat-icon>quiz</mat-icon> Mes quiz</a>
            <a mat-button routerLink="/teacher/dashboard" routerLinkActive="active"><mat-icon>insights</mat-icon> Tableau de bord</a>
          } @else {
            <a mat-button routerLink="/student/quizzes" routerLinkActive="active"><mat-icon>quiz</mat-icon> Quiz</a>
            <a mat-button routerLink="/student/results" routerLinkActive="active"><mat-icon>grading</mat-icon> Mes résultats</a>
          }
        </nav>
        <span class="spacer"></span>
        <button mat-button [matMenuTriggerFor]="menu" class="user">
          @if (user.avatarUrl) { <img [src]="user.avatarUrl" alt="" class="avatar" /> }
          {{ user.name }}
        </button>
        <mat-menu #menu="matMenu">
          <label mat-menu-item class="menu-upload">
            <mat-icon>photo_camera</mat-icon> Changer d'avatar
            <input type="file" accept="image/png,image/jpeg,image/webp" hidden (change)="changeAvatar($event)" />
          </label>
          <button mat-menu-item (click)="auth.logout()"><mat-icon>logout</mat-icon> Se déconnecter</button>
        </mat-menu>
      </mat-toolbar>
    }
    <main [class.with-toolbar]="auth.user()">
      <router-outlet />
    </main>
  `,
  styles: `
    .toolbar { position: sticky; top: 0; z-index: 10; gap: 8px; background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); }
    .toolbar a, .toolbar button { color: inherit; }
    .brand { display: flex; align-items: center; gap: 6px; text-decoration: none; font-weight: 500; margin-right: 16px; }
    nav a.active { background: rgba(255, 255, 255, 0.18); }
    .spacer { flex: 1; }
    .avatar { width: 28px; height: 28px; border-radius: 50%; vertical-align: middle; margin-right: 8px; }
    .menu-upload { cursor: pointer; }
    main.with-toolbar { max-width: 1200px; margin: 0 auto; padding: 24px 16px 48px; }
    @media (max-width: 720px) { nav a { min-width: 0; padding: 0 8px; } nav a mat-icon { margin: 0; } }
  `,
})
export class App {
  protected readonly auth = inject(AuthService);
  private readonly notifications = inject(TeacherNotificationsService);
  private readonly userApi = inject(UserApi);
  private readonly snackBar = inject(MatSnackBar);

  constructor() {
    // Les enseignants reçoivent les notifications SSE de fin de génération tant qu'ils sont connectés.
    effect(() => (this.auth.isTeacher() ? this.notifications.start() : this.notifications.stop()));
  }

  protected changeAvatar(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) return;
    this.userApi.uploadAvatar(file).subscribe({
      next: (user) => this.auth.updateUser(user),
      error: (e) => this.snackBar.open(errorMessage(e), 'OK', { duration: 5000 }),
    });
  }
}
