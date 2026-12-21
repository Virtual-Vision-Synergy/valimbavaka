import { Injectable, signal } from '@angular/core';

/**
 * Fichier CSV choisi depuis le formulaire d'article, à importer par la liste (ART-07) : le parcours d'import
 * (compte rendu, conflits) n'existe qu'à un endroit.
 */
@Injectable({ providedIn: 'root' })
export class ArticleImportStore {
  private readonly pending = signal<File | null>(null);

  put(file: File): void {
    this.pending.set(file);
  }

  /** Rend le fichier en attente une seule fois. */
  take(): File | null {
    const file = this.pending();
    this.pending.set(null);
    return file;
  }
}
