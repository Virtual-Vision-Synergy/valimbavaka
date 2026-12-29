import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, from, of, switchMap, throwError } from 'rxjs';
import { ApiError } from './problem-detail';

/** Convertit toute erreur HTTP en ApiError typée (ProblemDetail du backend). */
export const errorInterceptor: HttpInterceptorFn = (req, next) =>
  next(req).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse)) {
        return throwError(() => error);
      }
      const body: unknown = error.error;
      return (body instanceof Blob ? from(readJson(body)) : of(body)).pipe(
        switchMap((problem) => throwError(() => ApiError.fromProblem(error.status, problem))),
      );
    }),
  );

/** Un téléchargement attend un fichier : son refus arrive aussi en Blob. `null` si ce n'est pas du JSON. */
async function readJson(blob: Blob): Promise<unknown> {
  try {
    return JSON.parse(await blob.text()) as unknown;
  } catch {
    return null;
  }
}
