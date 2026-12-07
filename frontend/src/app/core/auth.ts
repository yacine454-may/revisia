import { HttpClient, HttpInterceptorFn } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, Observable, tap, throwError } from 'rxjs';
import { AuthResponse, Role, User } from './models';

const STORAGE_KEY = 'revisia.auth';

/**
 * [FRONTEND] Session de l'utilisateur. Le JWT (émis par user-service) est gardé dans un signal
 * et dans le localStorage (pour rester connecté après un rechargement). La gateway le vérifie.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<AuthResponse | null>(restoreSession());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly token = computed(() => this.session()?.token ?? null);
  readonly isTeacher = computed(() => this.user()?.role === 'TEACHER');
  /** Page d'accueil selon le rôle. */
  readonly homeUrl = computed(() => (this.isTeacher() ? '/teacher/quizzes' : '/student/quizzes'));

  login(email: string, password: string): Observable<AuthResponse> {
    return this.authenticate('login', { email, password });
  }

  /** L'inscription crée toujours un compte étudiant. */
  register(name: string, email: string, password: string): Observable<AuthResponse> {
    return this.authenticate('register', { name, email, password });
  }

  logout(): void {
    localStorage.removeItem(STORAGE_KEY);
    this.session.set(null);
    this.router.navigateByUrl('/login');
  }

  updateUser(user: User): void {
    const session = this.session();
    if (session) this.save({ ...session, user });
  }

  private authenticate(action: 'login' | 'register', body: object): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`/api/auth/${action}`, body).pipe(tap((response) => this.save(response)));
  }

  private save(response: AuthResponse): void {
    const expiresAt = Date.now() + response.expiresInSeconds * 1000;
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...response, expiresAt }));
    this.session.set(response);
  }
}

/** Session enregistrée, si elle n'a pas expiré. */
function restoreSession(): AuthResponse | null {
  try {
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null');
    return saved?.expiresAt > Date.now() ? saved : null;
  } catch {
    return null;
  }
}

/** Ajoute "Authorization: Bearer <jwt>" à chaque requête ; déconnecte si la session a expiré (401). */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.token();
  const request = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
  return next(request).pipe(
    catchError((error) => {
      if (error.status === 401 && token) auth.logout();
      return throwError(() => error);
    }),
  );
};

/** Route réservée à un rôle. Confort d'affichage seulement : le backend vérifie aussi. */
export const roleGuard = (role: Role): CanActivateFn => () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.user()) return router.parseUrl('/login');
  return auth.user()!.role === role || router.parseUrl(auth.homeUrl());
};
