import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Ajoute "Authorization: Bearer <jwt>" à chaque requête ; déconnecte si la session a expiré (401). */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.token();
  const request = token && !req.url.startsWith('/api/auth/')
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;
  return next(request).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && token) auth.logout();
      return throwError(() => error);
    }),
  );
};

/** Message lisible à partir d'une erreur HTTP (ProblemDetail du backend). */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) return 'Serveur injoignable. Les services sont-ils démarrés ?';
    return error.error?.detail ?? error.error?.message ?? `Erreur ${error.status}`;
  }
  return error instanceof Error ? error.message : 'Erreur inattendue';
}
