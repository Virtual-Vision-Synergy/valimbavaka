import { ChangeDetectionStrategy, Component, computed, input, model, output } from '@angular/core';
import { ChevronLeft, ChevronRight } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { PAGE_SIZES } from '../../utils/page-size';
import { Icon } from '../icon/icon';

/**
 * Pagination base 1 (convention API : page ≥ 1, size ≤ 100) : « 1–10 sur 142 », nombre de lignes par page (SYS-15),
 * précédent/suivant. Changer le nombre de lignes ouvre la page qui contient la première ligne affichée.
 */
@Component({
  selector: 'vvs-pagination',
  imports: [TranslatePipe, Icon],
  templateUrl: './pagination.html',
  styleUrl: './pagination.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Pagination {
  protected readonly icons = { ChevronLeft, ChevronRight };
  readonly page = model.required<number>();
  readonly size = model.required<number>();
  readonly total = input.required<number>();
  readonly sizes = input(PAGE_SIZES);
  /** Émis une seule fois par action, `page` et `size` déjà à jour : pour les écrans qui chargent à la demande. */
  readonly changed = output();

  /** La taille en cours est toujours dans la liste, même si l'écran en a fixé une autre. */
  protected readonly options = computed(() =>
    this.sizes().includes(this.size())
      ? this.sizes()
      : [...this.sizes(), this.size()].sort((a, b) => a - b),
  );
  protected readonly pageCount = computed(() => Math.max(1, Math.ceil(this.total() / this.size())));
  protected readonly from = computed(() =>
    this.total() === 0 ? 0 : (this.page() - 1) * this.size() + 1,
  );
  protected readonly to = computed(() => Math.min(this.total(), this.page() * this.size()));

  protected goTo(page: number): void {
    this.page.set(page);
    this.changed.emit();
  }

  protected resize(value: string): void {
    const size = Number(value);
    const firstRow = (this.page() - 1) * this.size();
    this.page.set(Math.floor(firstRow / size) + 1);
    this.size.set(size);
    this.changed.emit();
  }
}
