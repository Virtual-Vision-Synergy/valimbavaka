import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { SalePaymentRDto } from '../../../../shared/models/commerce';
import { PaymentLabel } from './payment-label';

const CASH: SalePaymentRDto = { paymentMethod: 'CASH', amount: 20000 };
const MVOLA: SalePaymentRDto = { paymentMethod: 'MVOLA', amount: 15500 };

describe('PaymentLabel', () => {
  let fixture: ComponentFixture<PaymentLabel>;

  async function render(payments: readonly SalePaymentRDto[], inputs: string[]): Promise<string> {
    await TestBed.configureTestingModule({
      imports: [PaymentLabel],
      providers: [provideTestTranslations()],
    }).compileComponents();
    fixture = TestBed.createComponent(PaymentLabel);
    fixture.componentRef.setInput('payments', payments);
    for (const name of inputs) {
      fixture.componentRef.setInput(name, true);
    }
    await fixture.whenStable();
    const host = fixture.nativeElement as HTMLElement;
    return host.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  }

  it('nomme seulement les moyens quand le détail n’est pas demandé', async () => {
    expect(await render([CASH, MVOLA], [])).toBe('Espèces + MVola');
  });

  it('donne le montant de chaque moyen, même quand il n’y en a qu’un', async () => {
    expect(await render([CASH], ['detailed'])).toBe('Espèces 20 000 Ar');
  });

  it('met un moyen par ligne, sans « + »', async () => {
    expect(await render([CASH, MVOLA], ['detailed', 'stacked'])).toBe(
      'Espèces 20 000 Ar MVola 15 500 Ar',
    );
  });
});
