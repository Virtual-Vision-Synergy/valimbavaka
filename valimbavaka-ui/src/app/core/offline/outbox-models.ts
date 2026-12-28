import { ProblemCode } from '../http/problem-detail';

export type OutboxMethod = 'POST' | 'PUT' | 'PATCH' | 'DELETE';

/**
 * PENDING : à envoyer, y compris après une coupure réseau, aussi longue soit-elle (SYS-17) ; FAILED : le serveur a
 * répondu sans enregistrer, la saisie est conservée jusqu'à la décision de l'utilisateur.
 */
export type OutboxStatus = 'PENDING' | 'FAILED';

/** Contenu lisible d'une saisie, fourni par l'écran qui la fait : le corps envoyé n'a que des identifiants. */
export interface EntrySummary {
  readonly lines?: readonly { readonly name: string; readonly quantity: number }[];
  /** Montant affiché à la personne, en ariary. */
  readonly amount?: number;
}

/** Saisie mise en file hors connexion ; `id` sert aussi de clé d'idempotence côté serveur. */
export interface OutboxEntry {
  readonly id: string;
  /** Identifiant du compte créateur ; absent uniquement sur les anciennes entrées non attribuables. */
  readonly ownerId?: string;
  /** Nom du compte créateur, pour dire à qui est la saisie quand un autre compte est connecté (SYS-17). */
  readonly ownerName?: string;
  readonly method: OutboxMethod;
  readonly url: string;
  readonly body: unknown;
  readonly createdAt: number;
  readonly attempts: number;
  readonly status: OutboxStatus;
  readonly errorMessage?: string;
  readonly errorCode?: ProblemCode;
  /** Nombre de fois où le serveur a répondu par une erreur interne ; les coupures n'y comptent pas. */
  readonly serverErrors?: number;
  readonly summary?: EntrySummary;
  /** Saisie d'un autre jour que la personne accepte de compter sur la journée d'aujourd'hui (SYS-17). */
  readonly lateAccepted?: boolean;
  /**
   * Partie en direct, réponse pas encore reçue (VTE-16). Encore vrai après un rechargement de la page : l'envoi a été
   * interrompu, la même saisie repart avec la même clé et le serveur ne l'enregistre qu'une fois.
   */
  readonly sending?: boolean;
  /** Ancien format (avant SYS-17) : saisie FAILED après une coupure, remise en attente au chargement. */
  readonly networkFailure?: boolean;
}

/** Saisie interrompue par un rechargement, que le serveur a bien enregistrée (VTE-16) ; `body` : sa réponse. */
export interface RecoveredEntry {
  readonly url: string;
  readonly body: unknown;
}

/** Vente partie après une coupure et enregistrée à un autre montant que celui payé (VTE-18), en ariary. */
export interface AmountGap {
  readonly displayed: number;
  readonly recorded: number;
}

/**
 * Résultat d'une saisie : `queued` si elle est en file (réseau coupé ou saisies plus anciennes en attente),
 * sinon elle est partie et `body` porte la réponse du serveur (l'entité créée ou modifiée).
 */
export interface SubmitResult<T = unknown> {
  /** true si la saisie est en file d'attente et sera synchronisée au retour du réseau. */
  readonly queued: boolean;
  /** Réponse du serveur ; absente quand la saisie est en file (l'entité n'existe pas encore). */
  readonly body?: T;
}
