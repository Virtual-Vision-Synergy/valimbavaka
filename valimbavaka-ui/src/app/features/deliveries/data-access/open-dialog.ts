/** Ouvre un `<dialog>` en modal ; jsdom ne connaît pas `showModal`, la boîte y est seulement affichée. */
export function openDialog(dialog: HTMLDialogElement): void {
  if (typeof dialog.showModal === 'function') {
    dialog.showModal();
  } else {
    dialog.setAttribute('open', '');
  }
}
