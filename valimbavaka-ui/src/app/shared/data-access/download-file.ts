import { HttpResponse } from '@angular/common/http';

const FILENAME = /filename\*?=(?:UTF-8'')?"?([^";]+)"?/i;

/** Nom du fichier annoncé par `Content-Disposition`, ou `fallback` s'il est absent. */
export function filenameOf(response: HttpResponse<Blob>, fallback: string): string {
  const match = FILENAME.exec(response.headers.get('Content-Disposition') ?? '');
  return match ? decodeURIComponent(match[1]) : fallback;
}

/** Fait télécharger au navigateur le corps d'une réponse `blob`. */
export function downloadFile(response: HttpResponse<Blob>, fallbackName: string): void {
  if (response.body) {
    downloadBlob(response.body, filenameOf(response, fallbackName));
  }
}

/** Fait télécharger au navigateur un contenu préparé à l'écran. */
export function downloadBlob(content: Blob, filename: string): void {
  const url = URL.createObjectURL(content);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.click();
  URL.revokeObjectURL(url);
}
