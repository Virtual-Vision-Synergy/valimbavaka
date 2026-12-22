export type SavePart = 'stock' | 'cash';

/** Issue de l'enregistrement d'une des deux parties du comptage (stock, caisse). */
export interface SaveOutcome {
  readonly part: SavePart;
  readonly status: 'saved' | 'queued' | 'failed';
  readonly message: string;
}
