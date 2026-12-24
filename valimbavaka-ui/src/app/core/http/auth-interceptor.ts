import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { isSessionUrl } from '../auth/auth-service';
import { AuthStore } from '../auth/auth-store';

const API_PREFIX = '/api/';

/**
 * Ajoute le jeton d'accès aux appels de notre API uniquement, jamais vers un domaine tiers. Connexion, renouvellement
 * et déconnexion n'en ont pas besoin : un jeton expiré y ferait refuser l'appel avant la lecture du cookie.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = inject(AuthStore).accessToken();
  const isApiCall = req.url.startsWith(API_PREFIX) && !isSessionUrl(req.url);

  return next(
    token && isApiCall ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req,
  );
};
