import { HttpClient, HttpInterceptorFn } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, Observable, tap, throwError } from 'rxjs';
import { AuthResponse, Role, User } from './models';

// [EXPLICATION] Nom sous lequel la session (le jeton JWT + l'utilisateur) est rangée dans le navigateur
// (localStorage).
const STORAGE_KEY = 'revisia.auth';

/**
 * [FRONTEND] Session de l'utilisateur. Le JWT (émis par user-service) est gardé dans un signal
 * et dans le localStorage (pour rester connecté après un rechargement). La gateway le vérifie.
 */
@Injectable({ providedIn: 'root' })
// [EXPLICATION] Service de CONNEXION, partagé par toutes les pages (providedIn: 'root' = une seule instance).
// Il garde le jeton reçu de user-service et sait qui est connecté et avec quel rôle.
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<AuthResponse | null>(restoreSession());

  // [EXPLICATION] L'utilisateur connecté (ou null). Les pages l'utilisent pour afficher son nom, son rôle...
  readonly user = computed(() => this.session()?.user ?? null);
  readonly token = computed(() => this.session()?.token ?? null);
  readonly isTeacher = computed(() => this.user()?.role === 'TEACHER');
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');
  /** Page d'accueil selon le rôle. */
  readonly homeUrl = computed(() => (this.isAdmin() ? '/admin' : this.isTeacher() ? '/teacher/quizzes' : '/student/quizzes'));

  // [EXPLICATION] Connexion : envoie POST /api/auth/login au backend (user-service), puis enregistre le jeton
  // reçu.
  login(email: string, password: string): Observable<AuthResponse> {
    return this.authenticate('login', { email, password });
  }

  /** Inscription : l'utilisateur choisit son rôle. Un enseignant n'est pas connecté : il attend l'accord de l'admin. */
  register(name: string, email: string, password: string, role: Role): Observable<AuthResponse> {
    return this.authenticate('register', { name, email, password, role });
  }

  // [EXPLICATION] Déconnexion : efface le jeton du navigateur et revient à la page de connexion.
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
    return this.http.post<AuthResponse>(`/api/auth/${action}`, body).pipe(tap((response) => response.token && this.save(response)));
  }

  /** Enregistre une nouvelle session (connexion, ou nouveau JWT après une modification du profil). */
  // [EXPLICATION] Range le jeton et l'utilisateur dans le localStorage, pour rester connecté après un
  // rechargement de la page.
  save(response: AuthResponse): void {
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
// [EXPLICATION] INTERCEPTEUR : passe sur CHAQUE requête HTTP envoyée au backend. Il ajoute l'en-tête
// Authorization: Bearer <jeton>.
// Si le backend répond 401 (jeton expiré ou invalide), l'utilisateur est déconnecté.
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

/** Route réservée aux utilisateurs connectés, et à un rôle s'il est donné. Le backend vérifie aussi. */
// [EXPLICATION] GARDE de route (utilisé dans app.routes.ts) : refuse une page si on n'est pas connecté ou pas
// du bon rôle.
// C'est seulement du confort : la vraie sécurité est dans le backend, qui revérifie le jeton.
export const roleGuard = (role?: Role): CanActivateFn => () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.user()) return router.parseUrl('/login');
  return !role || auth.user()!.role === role || router.parseUrl(auth.homeUrl());
};
