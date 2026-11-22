import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { Role } from './models';

/** Bloque une route si l'utilisateur n'est pas connecté ou n'a pas le bon rôle (le backend vérifie aussi). */
export function roleGuard(role: Role): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    const router = inject(Router);
    const user = auth.user();
    if (!user) return router.parseUrl('/login');
    return user.role === role ? true : router.parseUrl(auth.homeUrl());
  };
}

export const homeRedirectGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return inject(Router).parseUrl(auth.user() ? auth.homeUrl() : '/login');
};
