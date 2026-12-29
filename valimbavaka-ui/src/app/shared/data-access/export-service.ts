import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, tap, throwError } from 'rxjs';
import { ApiError, statusOf } from '../../core/http/problem-detail';
import { Toast, ToastService } from '../components/toast/toast-service';
import { downloadFile, filenameOf } from './download-file';

/** Formats des routes jumelles générées par `@ExcelExport` côté serveur (SYS-01). */
export type ExportFormat = 'xlsx' | 'pdf';

const ROUTE_SUFFIX: Readonly<Record<ExportFormat, string>> = {
  xlsx: '/export',
  pdf: '/export/pdf',
};

/**
 * Export générique d'une liste : `<url de la liste>/export` (xlsx) ou `<url de la liste>/export/pdf`, avec les
 * critères de la liste affichée. Confirme la génération du fichier par un toast (ou signale l'échec) : l'écran
 * n'a qu'à appeler `download` et, s'il le souhaite, suivre l'état « en cours ». Le serveur décide des droits.
 */
@Injectable({ providedIn: 'root' })
export class ExportService {
  private readonly http = inject(HttpClient);
  private readonly toast = inject(ToastService);

  /** Émet le nom du fichier téléchargé ; l'erreur est relayée après le toast d'échec. */
  download(
    listUrl: string,
    format: ExportFormat,
    params: HttpParams = new HttpParams(),
  ): Observable<string> {
    const fallbackName = `export.${format}`;
    const url = listUrl.replace(/\/+$/, '') + ROUTE_SUFFIX[format];
    return this.http.get(url, { params, observe: 'response', responseType: 'blob' }).pipe(
      map((response) => {
        downloadFile(response, fallbackName);
        return filenameOf(response, fallbackName);
      }),
      tap((filename) => this.toast.show('export.done', { filename })),
      catchError((error: unknown) => {
        const failure = exportFailure(error);
        this.toast.show(failure.messageKey, failure.params, 'danger');
        return throwError(() => error);
      }),
    );
  }
}

/**
 * Message d'un export en échec : la raison donnée par le serveur quand il l'a refusé (trop de lignes, journée pas
 * encore close…), sinon un message générique.
 */
export function exportFailure(error: unknown): Pick<Toast, 'messageKey' | 'params'> {
  if (statusOf(error) === 403) {
    return { messageKey: 'export.forbidden', params: {} };
  }
  if (error instanceof ApiError && error.code && error.status < 500) {
    const message = error.fieldErrors[0]?.message ?? error.message;
    return { messageKey: 'export.refused', params: { message } };
  }
  return { messageKey: 'export.failed', params: {} };
}
