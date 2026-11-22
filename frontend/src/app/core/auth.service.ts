import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { AuthResponse, User } from './models';

const STORAGE_KEY = 'revisia.auth';

/**
 * [FRONTEND] Session de l'utilisateur. Le JWT (émis par user-service) est gardé dans le localStorage
 * et ajouté à chaque requête par authInterceptor. La gateway le vérifie.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly session = signal<AuthResponse | null>(this.restore());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly token = computed(() => this.session()?.token ?? null);
  readonly isTeacher = computed(() => this.user()?.role === 'TEACHER');
  readonly isStudent = computed(() => this.user()?.role === 'STUDENT');

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/login', { email, password }).pipe(tap((r) => this.save(r)));
  }

  register(name: string, email: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/register', { name, email, password }).pipe(tap((r) => this.save(r)));
  }

  logout(): void {
    localStorage.removeItem(STORAGE_KEY);
    this.session.set(null);
    this.router.navigateByUrl('/login');
  }

  updateUser(user: User): void {
    const s = this.session();
    if (s) this.save({ ...s, user });
  }

  /** Page d'accueil selon le rôle. */
  homeUrl(): string {
    return this.isTeacher() ? '/teacher/quizzes' : '/student/quizzes';
  }

  private save(response: AuthResponse): void {
    const expiresAt = Date.now() + response.expiresInSeconds * 1000;
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...response, expiresAt }));
    this.session.set(response);
  }

  private restore(): AuthResponse | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return null;
      const saved = JSON.parse(raw) as AuthResponse & { expiresAt: number };
      return saved.expiresAt > Date.now() ? saved : null;
    } catch {
      return null;
    }
  }
}
