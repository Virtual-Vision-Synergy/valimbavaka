import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { OutboxEntry, RecoveredEntry } from '../../../../core/offline/outbox-models';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { PosRecovered } from './pos-recovered';

const ENTRY: OutboxEntry = {
  id: 'vente',
  method: 'POST',
  url: '/api/v1/sales',
  body: {},
  createdAt: 1,
  attempts: 0,
  status: 'PENDING',
  summary: { amount: 36000 },
};

/** VTE-16 : page rechargée pendant l'envoi d'une vente. */
describe('PosRecovered', () => {
  const pending = signal<readonly OutboxEntry[]>([]);
  const recovered = signal<RecoveredEntry | null>(null);
  const recorded = vi.fn();
  let fixture: ComponentFixture<PosRecovered>;

  /** Texte affiché, espaces insécables des montants ramenées à des espaces simples. */
  const text = async (): Promise<string> => {
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).textContent.replace(/\s+/g, ' ').trim();
  };

  beforeEach(async () => {
    pending.set([]);
    recovered.set(null);
    recorded.mockReset();
    await TestBed.configureTestingModule({
      imports: [PosRecovered],
      providers: [
        provideTestTranslations(),
        {
          provide: OutboxService,
          useValue: { pending, recovered, forgetRecovered: () => recovered.set(null) },
        },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(PosRecovered);
    fixture.componentInstance.recorded.subscribe(recorded);
  });

  it('dit que la vente interrompue part toute seule', async () => {
    pending.set([{ ...ENTRY, sending: true }]);

    expect(await text()).toBe(
      "Votre vente de 36 000 Ar est en cours d'envoi. Ne la ressaisissez pas.",
    );
    expect(recorded).not.toHaveBeenCalled();
  });

  it('donne le numéro de la vente retrouvée, fait relire le stock, puis se ferme', async () => {
    recovered.set({ url: ENTRY.url, body: { number: 'VTE-0037', total: 36000 } });

    expect(await text()).toContain('Votre vente de 36 000 Ar est bien enregistrée : VTE-0037.');
    expect(recorded).toHaveBeenCalledTimes(1);

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.close')?.click();
    expect(await text()).toBe('');
  });

  it('ne dit rien d’une vente hors ligne ordinaire ni d’une autre saisie', async () => {
    pending.set([ENTRY]);
    recovered.set({ url: '/api/v1/expenses', body: { id: 'depense' } });

    expect(await text()).toBe('');
    expect(recorded).not.toHaveBeenCalled();
  });
});
