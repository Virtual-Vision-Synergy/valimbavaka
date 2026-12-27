import {
  booleanAttribute,
  ChangeDetectionStrategy,
  Component,
  computed,
  forwardRef,
  input,
  linkedSignal,
  output,
  signal,
} from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { Calendar } from 'lucide';
import { maskTypedDate, parseTypedDate, toTypedDate } from '../../utils/typed-date';
import { Icon } from '../icon/icon';

/**
 * Champ date `JJ/MM/AAAA`, le même sur tous les postes : le champ natif du navigateur suit la langue du navigateur
 * (`MM/JJ/AAAA` en anglais). La valeur échangée reste ISO (`AAAA-MM-JJ`, ou `AAAA-MM-JJTHH:MM` avec `withTime`).
 * Le champ natif, transparent, est posé sur l'icône : il ouvre le calendrier du navigateur.
 */
@Component({
  selector: 'vvs-date-input',
  imports: [TranslatePipe, Icon],
  templateUrl: './date-input.html',
  styleUrl: './date-input.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [
    { provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => DateInput), multi: true },
  ],
})
export class DateInput implements ControlValueAccessor {
  readonly value = input('');
  /** Date choisie, ou chaîne vide quand le champ est vidé ; jamais une date incomplète. */
  readonly valueChange = output<string>();
  readonly inputId = input<string>();
  readonly min = input<string>();
  readonly max = input<string>();
  readonly describedBy = input<string>();
  readonly invalid = input(false);
  readonly withTime = input(false, { transform: booleanAttribute });
  readonly disabled = input(false, { transform: booleanAttribute });
  /** La page montre toujours un jour : vidé, le champ reprend la date affichée et ne transmet rien (VTE-17). */
  readonly keepDate = input(false, { transform: booleanAttribute });

  protected readonly calendarIcon = Calendar;
  protected readonly current = linkedSignal(() => this.value());
  protected readonly text = linkedSignal(() => toTypedDate(this.current()));
  /** Saisie quittée alors qu'elle est incomplète ou que la date n'existe pas. */
  protected readonly unreadable = signal(false);
  protected readonly isDisabled = computed(() => this.disabled() || this.formDisabled());
  protected readonly length = computed(() => (this.withTime() ? 16 : 10));
  protected readonly placeholder = computed(() =>
    this.withTime() ? 'dateInput.placeholderWithTime' : 'dateInput.placeholder',
  );

  private readonly formDisabled = signal(false);
  /** Le formulaire a reçu une valeur vide à la place d'une saisie illisible. */
  private withdrawn = false;
  private onChange: (value: string) => void = () => undefined;
  private onTouched: () => void = () => undefined;

  writeValue(value: string | null): void {
    this.current.set(value ?? '');
    this.text.set(toTypedDate(value ?? ''));
    this.unreadable.set(false);
    this.withdrawn = false;
  }

  registerOnChange(onChange: (value: string) => void): void {
    this.onChange = onChange;
  }

  registerOnTouched(onTouched: () => void): void {
    this.onTouched = onTouched;
  }

  setDisabledState(disabled: boolean): void {
    this.formDisabled.set(disabled);
  }

  /** Frappe : une date complète est prise tout de suite, une date en cours de frappe attend la sortie du champ. */
  protected onType(field: HTMLInputElement): void {
    const text = maskTypedDate(field.value).slice(0, this.length());
    if (text !== field.value) {
      field.value = text;
    }
    this.text.set(text);
    this.unreadable.set(false);
    const typed = text.length === this.length() ? parseTypedDate(text, this.withTime()) : null;
    if (typed) {
      this.choose(typed);
    }
  }

  /** Sortie du champ ou Entrée : une saisie illisible reste affichée, avec le format attendu. */
  protected commit(): void {
    const text = this.text().trim();
    const typed = parseTypedDate(text, this.withTime());
    this.unreadable.set(text !== '' && !typed);
    if (this.unreadable()) {
      this.withdrawn = true;
      this.onChange('');
      return;
    }
    this.choose(typed ?? '');
  }

  protected leave(): void {
    this.commit();
    this.onTouched();
  }

  protected choose(chosen: string): void {
    const value = chosen || (this.keepDate() ? this.current() : '');
    this.text.set(toTypedDate(value));
    this.unreadable.set(false);
    const changed = value !== this.current();
    if (!changed && !this.withdrawn) {
      return;
    }
    this.withdrawn = false;
    this.current.set(value);
    this.onChange(value);
    if (changed) {
      this.valueChange.emit(value);
    }
  }
}
