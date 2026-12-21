import { Resource } from '@angular/core';

/**
 * Valeur d'une ressource, ou `undefined` tant qu'elle charge ou si sa lecture a échoué. `value()` lève une
 * exception quand la lecture a échoué : la page se figerait au lieu de montrer l'erreur et « Réessayer ».
 */
export function loadedValue<T>(resource: Resource<T>): T | undefined {
  return resource.hasValue() ? resource.value() : undefined;
}
