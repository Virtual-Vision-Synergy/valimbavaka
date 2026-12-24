import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpParams } from '@angular/common/http';
import { FileSpreadsheet, FileText } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { Icon } from '../../../../shared/components/icon/icon';
import { ExportFormat, ExportService } from '../../../../shared/data-access/export-service';
import { businessToday } from '../../../../shared/models/iso-day';

/**
 * Choix du jour de la clôture, puis export de la journée une fois verrouillée (JR-06) : PDF à imprimer et signer, ou
 * Excel. Le serveur refuse (409) d'exporter une journée encore ouverte.
 */
@Component({
  selector: 'vvs-closing-day-tools',
  imports: [TranslatePipe, Icon, DateInput],
  templateUrl: './closing-day-tools.html',
  styleUrl: './closing-day-tools.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingDayTools {
  private readonly exportService = inject(ExportService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly icons = { FileText, FileSpreadsheet };
  protected readonly today = businessToday();
  protected readonly exporting = signal(false);
  /** Journée affichée ; `null` pour aujourd'hui. */
  readonly day = input.required<string | null>();
  /** Journée verrouillée : la seule qui s'exporte. */
  readonly locked = input(false);
  readonly disabled = input(false);
  /** Journée à afficher ; `null` pour aujourd'hui. */
  readonly dayChange = output<string | null>();

  protected choose(date: string): void {
    this.dayChange.emit(!date || date >= this.today ? null : date);
  }

  protected exportAs(format: ExportFormat): void {
    this.exporting.set(true);
    const date = this.day() ?? this.today;
    this.exportService
      .download('/api/v1/days/closing', format, new HttpParams().set('date', date))
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.exporting.set(false)),
      )
      .subscribe({ error: () => undefined });
  }
}
