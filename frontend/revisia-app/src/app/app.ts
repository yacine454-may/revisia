import { Component, computed, effect, inject } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth';
import { ROLE_LABELS } from './core/models';
import { TeacherNotifications } from './core/notifications';

// [EXPLICATION] Le MENU DE GAUCHE : une liste de liens pour chaque rôle (enseignant, admin, étudiant).
// Chaque lien = path (adresse, déclarée dans app.routes.ts), icon (nom d'icône Material) et label (texte
// affiché).
// Pour ajouter / renommer un lien du menu : c'est ici.
const LINKS = {
  TEACHER: [
    { path: '/teacher/courses', icon: 'menu_book', label: 'Mes cours' },
    { path: '/teacher/quizzes', icon: 'quiz', label: 'Mes quiz' },
    { path: '/teacher/dashboard', icon: 'insights', label: 'Tableau de bord' },
    { path: '/teacher/bulletins', icon: 'assignment', label: 'Bulletins' },
  ],
  ADMIN: [
    { path: '/admin', icon: 'admin_panel_settings', label: 'Administration' },
  ],
  STUDENT: [
    { path: '/student/quizzes', icon: 'quiz', label: 'Quiz' },
    { path: '/student/courses', icon: 'menu_book', label: 'Mes cours' },
    { path: '/student/results', icon: 'emoji_events', label: 'Mes résultats' },
    { path: '/student/bulletin', icon: 'assignment', label: 'Mon bulletin' },
  ],
};

/** [FRONTEND] Coquille de l'application : barre latérale (menu selon le rôle) + page courante. */
// [EXPLICATION] Composant RACINE <app-root> : le cadre commun à toutes les pages. Il n'y a pas de fichier
// app.html : le HTML est écrit ci-dessous dans template, et le CSS dans styles.
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatIconModule, MatMenuModule],
  template: `
    <!-- [EXPLICATION] Si quelqu'un est connecté : on affiche le cadre (menu + page). Sinon (bloc @else en bas) : seulement la page, par exemple la connexion. -->
    @if (auth.user(); as user) {
      <div class="shell">
        <aside class="sidebar">
          <a routerLink="/" class="brand"><span class="logo"><mat-icon>auto_awesome</mat-icon></span>RévisIA</a>
          <span class="chip primary role">Espace {{ roleLabels[user.role].toLowerCase() }}</span>
          <nav>
            <!-- [EXPLICATION] Une ligne de menu pour chaque lien du rôle de l'utilisateur (voir LINKS en haut du fichier). -->
            @for (link of links(); track link.path) {
              <a [routerLink]="link.path" routerLinkActive="active"><mat-icon>{{ link.icon }}</mat-icon><span>{{ link.label }}</span></a>
            }
          </nav>
          <!-- [EXPLICATION] Bas du menu : photo, nom et e-mail de l'utilisateur ; un clic ouvre le petit menu Profil / Déconnexion. -->
          <button class="user" [matMenuTriggerFor]="menu" aria-label="Menu du compte">
            @if (user.avatarUrl) { <img [src]="user.avatarUrl" alt="" /> }
            <span class="who"><strong>{{ user.name }}</strong><small>{{ user.email }}</small></span>
            <mat-icon>unfold_more</mat-icon>
          </button>
          <mat-menu #menu="matMenu">
            <a mat-menu-item routerLink="/profile"><mat-icon>account_circle</mat-icon> Mon profil</a>
            <button mat-menu-item (click)="auth.logout()"><mat-icon>logout</mat-icon> Se déconnecter</button>
          </mat-menu>
        </aside>
        <!-- [EXPLICATION] <router-outlet> = l'emplacement où Angular affiche la page choisie par l'adresse (voir app.routes.ts). -->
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
// [EXPLICATION] La partie LOGIQUE du composant : les données utilisées dans le template ci-dessus.
export class App {
  protected readonly auth = inject(AuthService);
  private readonly notifications = inject(TeacherNotifications);

  // [EXPLICATION] Les liens du menu pour le rôle de l'utilisateur connecté. computed = recalculé tout seul si
  // l'utilisateur change.
  protected readonly links = computed(() => LINKS[this.auth.user()?.role ?? 'STUDENT']);
  protected readonly roleLabels = ROLE_LABELS;

  constructor() {
    // Les enseignants reçoivent les notifications de fin de génération tant qu'ils sont connectés.
    // [EXPLICATION] effect = s'exécute à chaque changement : si un enseignant est connecté, on écoute les
    // notifications « Brouillon prêt ».
    effect(() => (this.auth.isTeacher() ? this.notifications.start() : this.notifications.stop()));
  }
}
