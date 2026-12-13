import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { AuthService, roleGuard } from './core/auth';

/** [FRONTEND] Routes. Chaque page n'est téléchargée que lorsqu'on y va (loadComponent). */
// [EXPLICATION] TABLE DES ADRESSES du site : pour chaque adresse (path), quelle page afficher
// (loadComponent).
// canActivate: [roleGuard('...')] = page réservée à un rôle. Pour ajouter une page : ajouter une ligne ici,
// et son lien dans LINKS (app.ts).
export const routes: Routes = [
  // Accueil : page de connexion, ou page d'accueil du rôle si on est déjà connecté.
  { path: '', pathMatch: 'full', redirectTo: () => inject(AuthService).user() ? inject(AuthService).homeUrl() : '/login' },
  { path: 'login', loadComponent: () => import('./pages/login.page').then((m) => m.LoginPage) },
  // Mon profil : tout utilisateur connecté (étudiant ou enseignant).
  { path: 'profile', canActivate: [roleGuard()], loadComponent: () => import('./pages/profile.page').then((m) => m.ProfilePage) },
  {
    // [EXPLICATION] Pages de l'étudiant : leurs adresses commencent par /student/... (par exemple
    // /student/quizzes).
    path: 'student',
    canActivate: [roleGuard('STUDENT')],
    children: [
      { path: 'quizzes', loadComponent: () => import('./pages/student/catalogue.page').then((m) => m.CataloguePage) },
      // [EXPLICATION] :id = partie variable de l'adresse (l'id du quiz). La page la reçoit dans son input
      // id().
      { path: 'quizzes/:id/play', loadComponent: () => import('./pages/student/play.page').then((m) => m.PlayPage) },
      { path: 'quizzes/:id/result', loadComponent: () => import('./pages/student/result.page').then((m) => m.ResultPage) },
      { path: 'courses', loadComponent: () => import('./pages/student/my-courses.page').then((m) => m.MyCoursesPage) },
      { path: 'results', loadComponent: () => import('./pages/student/my-results.page').then((m) => m.MyResultsPage) },
      { path: 'bulletin', loadComponent: () => import('./pages/student/bulletin.page').then((m) => m.BulletinPage) },
    ],
  },
  {
    // [EXPLICATION] Pages de l'enseignant : adresses /teacher/...
    path: 'teacher',
    canActivate: [roleGuard('TEACHER')],
    children: [
      { path: 'courses', loadComponent: () => import('./pages/teacher/courses.page').then((m) => m.CoursesPage) },
      { path: 'quizzes', loadComponent: () => import('./pages/teacher/quizzes.page').then((m) => m.QuizzesPage) },
      { path: 'quizzes/:id/review', loadComponent: () => import('./pages/teacher/review.page').then((m) => m.ReviewPage) },
      { path: 'dashboard', loadComponent: () => import('./pages/teacher/dashboard.page').then((m) => m.DashboardPage) },
      { path: 'bulletins', loadComponent: () => import('./pages/teacher/bulletins.page').then((m) => m.BulletinsPage) },
    ],
  },
  // Administration : validation des comptes enseignants, gestion des comptes.
  { path: 'admin', canActivate: [roleGuard('ADMIN')], loadComponent: () => import('./pages/admin.page').then((m) => m.AdminPage) },
  // [EXPLICATION] Adresse inconnue : retour à l'accueil.
  { path: '**', redirectTo: '' },
];
