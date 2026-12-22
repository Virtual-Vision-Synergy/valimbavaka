import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Printer, Receipt } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { Icon } from '../../../../shared/components/icon/icon';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { InvoiceDocument } from '../../../sales/components/invoice-document/invoice-document';
import { InvoiceService } from '../../../sales/data-access/invoice-service';
import { toInvoiceView } from '../../../sales/data-access/sales-mapping';
import { SaleRDto } from '../../data-access/pos-models';

/**
 * Vente qui vient d'être encaissée (VTE-02) : ouvrir la vente ou imprimer tout de suite le reçu du client. Le reçu est
 * la facture émise (FAC-01), chargée d'avance et visible seulement à l'impression (`.print-area`, `base.css`).
 */
@Component({
  selector: 'vvs-pos-last-sale',
  imports: [RouterLink, TranslatePipe, AriaryPipe, Icon, InvoiceDocument],
  templateUrl: './pos-last-sale.html',
  styleUrl: './pos-last-sale.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosLastSale {
  private readonly invoiceService = inject(InvoiceService);
  private readonly toast = inject(ToastService);

  readonly sale = input.required<SaleRDto>();

  protected readonly icons = { Printer, Receipt };
  protected readonly issued = rxResource({
    params: () => this.sale().id,
    stream: ({ params }) => this.invoiceService.getBySale(params),
  });
  protected readonly receipt = computed(() =>
    this.issued.hasValue() ? toInvoiceView(this.issued.value()) : null,
  );

  /** Ouvre l'impression du navigateur ; si le reçu n'a pas pu être chargé, le redemande. */
  protected print(): void {
    if (this.receipt()) {
      window.print();
      return;
    }
    this.toast.show('pos.lastSale.printFailed', {}, 'danger');
    this.issued.reload();
  }
}
