import { Routes } from '@angular/router';
import { homeRedirectGuard, roleGuard } from './core/guards';

/** [FRONTEND] Routes. Les pages sont chargées à la demande (loadComponent). */
export const routes: Routes = [
  { path: '', pathMatch: 'full', canActivate: [homeRedirectGuard], children: [] },
  { path: 'login', loadComponent: () => import('./pages/auth/login.page').then((m) => m.LoginPage) },

  // ----- Étudiant -----
  {
    path: 'student',
    canActivate: [roleGuard('STUDENT')],
    children: [
      { path: 'quizzes', loadComponent: () => import('./pages/student/catalogue.page').then((m) => m.CataloguePage) },
      { path: 'quizzes/:id/play', loadComponent: () => import('./pages/student/play.page').then((m) => m.PlayPage) },
      { path: 'quizzes/:id/result', loadComponent: () => import('./pages/student/result.page').then((m) => m.ResultPage) },
      { path: 'results', loadComponent: () => import('./pages/student/my-results.page').then((m) => m.MyResultsPage) },
    ],
  },

  // ----- Enseignant -----
  {
    path: 'teacher',
    canActivate: [roleGuard('TEACHER')],
    children: [
      { path: 'courses', loadComponent: () => import('./pages/teacher/courses.page').then((m) => m.CoursesPage) },
      { path: 'quizzes', loadComponent: () => import('./pages/teacher/quizzes.page').then((m) => m.QuizzesPage) },
      { path: 'quizzes/:id/review', loadComponent: () => import('./pages/teacher/review.page').then((m) => m.ReviewPage) },
      { path: 'dashboard', loadComponent: () => import('./pages/teacher/dashboard.page').then((m) => m.DashboardPage) },
    ],
  },
  { path: '**', redirectTo: '' },
];
