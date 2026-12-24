/** Largeur sous laquelle les tableaux passent en fiches (`styles/components.css`). */
const PHONE = '(max-width: 640px)';

/** Vrai sur un écran de téléphone au moment de l'appel : pour choisir un état de départ, jamais la mise en page. */
export function isPhone(): boolean {
  return typeof matchMedia === 'function' && matchMedia(PHONE).matches;
}
