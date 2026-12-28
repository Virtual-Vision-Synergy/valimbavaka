import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import axe from 'axe-core';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { LotCostRDto } from '../../data-access/production-models';
import { ProductionService } from '../../data-access/production-service';
import { ProductionLotPage } from './production-lot-page';

/** 30 savons pour 2 kg d'huile (2 400 Ar) et 0,5 kg de base (6 000 Ar) : 280 Ar l'unité, vendus 8 500 Ar. */
const LOT: LotCostRDto = {
  id: 'b1',
  number: 'LOT-00003',
  articleId: 'pf-1',
  articleName: 'Savon noir 100 g',
  quantity: 30,
  status: 'VALIDATED',
  completedOn: '2026-11-08',
  estimated: false,
  lines: [
    {
      articleId: 'mp-1',
      code: 'ART-0008',
      name: 'Huile de coco',
      unit: 'kg',
      quantity: 2,
      unitCost: 1200,
      lineCost: 2400,
    },
    {
      articleId: 'mp-2',
      code: 'ART-0009',
      name: 'Base savonneuse',
      unit: 'kg',
      quantity: 0.5,
      unitCost: 12000,
      lineCost: 6000,
    },
  ],
  materialCost: 8400,
  unitCost: 280,
  uncosted: 0,
  salePrice: 8500,
  margin: 97,
  articleCost: 280,
  latest: true,
};

const lot = (overrides: Partial<LotCostRDto>): LotCostRDto => ({ ...LOT, ...overrides });

/** PRD-05 : le détail d'un lot affiche ses entrants et le coût de revient unitaire calculé à partir d'eux. */
describe('ProductionLotPage', () => {
  const cancelLot = vi.fn();
  let fixture: ComponentFixture<ProductionLotPage>;

  const open = async (
    cost: ProductionService['cost'],
    role: 'ADMIN' | 'SELLER' = 'ADMIN',
  ): Promise<HTMLElement> => {
    await TestBed.configureTestingModule({
      imports: [ProductionLotPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: ProductionService, useValue: { cost, cancelLot } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    fixture = TestBed.createComponent(ProductionLotPage);
    fixture.componentRef.setInput('id', 'b1');
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  };

  const text = (element: Element | null): string =>
    element?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  const cost = (element: HTMLElement, label: string): string =>
    text(
      Array.from(element.querySelectorAll('.costs > div'))
        .find((item) => text(item.querySelector('dt')) === label)
        ?.querySelector('dd') ?? null,
    );

  it('affiche les entrants et le coût de revient unitaire calculé à partir des entrants', async () => {
    const element = await open(() => of(LOT));

    expect(text(element.querySelector('h1'))).toContain('Lot LOT-00003');
    const rows = Array.from(element.querySelectorAll('tbody tr')).map((row) => text(row));
    expect(rows[0]).toContain('Huile de coco');
    expect(rows[0]).toContain('2 kg');
    expect(rows[0]).toContain('1 200 Ar / kg');
    expect(rows[0]).toContain('2 400 Ar');
    expect(rows[1]).toContain('6 000 Ar');
    expect(cost(element, 'Coût matières')).toBe('8 400 Ar');
    expect(cost(element, 'Coût de revient / u.')).toBe('280 Ar');
    expect(cost(element, 'Prix de vente')).toBe('8 500 Ar');
    expect(cost(element, 'Marge sur prix de vente')).toBe('97 %');
    expect(text(element.querySelector('.alert'))).toContain('Coûts figés à la validation');
  });

  it('signale un lot non terminé : coût estimé avec les prix d’achat actuels', async () => {
    const element = await open(() =>
      of(lot({ status: 'DRAFT', completedOn: null, estimated: true })),
    );

    expect(text(element.querySelector('.alert-warning'))).toContain('coût estimé');
    expect(text(element.querySelector('.sub'))).not.toContain('terminé le');
  });

  it('affiche « — » et un avertissement quand un entrant n’a pas de coût', async () => {
    const element = await open(() =>
      of(
        lot({
          lines: [LOT.lines[0], { ...LOT.lines[1], unitCost: null, lineCost: null }],
          materialCost: null,
          unitCost: null,
          uncosted: 1,
          margin: null,
        }),
      ),
    );

    expect(text(element.querySelectorAll('tbody tr')[1])).toContain('—');
    expect(cost(element, 'Coût de revient / u.')).toBe('—');
    expect(cost(element, 'Marge sur prix de vente')).toBe('—');
    expect(text(element.querySelector('.uncosted'))).toContain("1 entrant sans coût d'achat");
  });

  it('propose de réessayer si le lot ne se charge pas', async () => {
    const element = await open(() => throwError(() => new Error('404')));

    expect(element.querySelector('vvs-list-state')).not.toBeNull();
    expect(element.querySelector('table')).toBeNull();
  });

  it('ne présente aucune violation d’accessibilité détectable', async () => {
    const element = await open(() => of(LOT));
    document.body.appendChild(element);

    const results = await axe.run(element, {
      runOnly: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'],
      rules: { 'color-contrast': { enabled: false }, region: { enabled: false } },
    });

    expect(results.violations.map((violation) => violation.id)).toEqual([]);
    element.remove();
  });

  it('cache tous les coûts à la vendeuse et ne lui propose pas d’annuler', async () => {
    const lines = LOT.lines.map((line) => ({ ...line, unitCost: null, lineCost: null }));
    const element = await open(
      () => of(lot({ lines, materialCost: null, unitCost: null, margin: null })),
      'SELLER',
    );

    expect(text(element.querySelector('tbody'))).toContain('Huile de coco');
    expect(element.querySelector('.costs')).toBeNull();
    expect(element.textContent).not.toContain('Coût');
    expect(element.querySelector('.cancel')).toBeNull();
  });

  it('annule un lot terminé avec un motif, puis relit le lot', async () => {
    cancelLot.mockReset().mockReturnValue(of({ queued: false, body: {} }));
    const cost = vi.fn(() => of(LOT));
    const element = await open(cost);
    element.querySelector<HTMLButtonElement>('.cancel button')?.click();
    await fixture.whenStable();
    const submit = async (): Promise<void> => {
      element.querySelector('form')?.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    };

    await submit();
    expect(cancelLot).not.toHaveBeenCalled();

    const reason = element.querySelector('#cancel-reason') as HTMLInputElement;
    reason.value = ' Mauvais produit ';
    reason.dispatchEvent(new Event('input'));
    await submit();

    expect(cancelLot).toHaveBeenCalledWith('b1', 'Mauvais produit');
    expect(cost).toHaveBeenCalledTimes(2);
  });

  it('propose à l’administrateur seul de reporter le coût du lot sur la fiche (PRD-06)', async () => {
    const admin = await open(() => of(lot({ articleCost: 250 })));
    expect(text(admin.querySelector('vvs-lot-cost-offer'))).toContain('Mettre à jour la fiche');

    TestBed.resetTestingModule();
    const seller = await open(() => of(lot({ articleCost: null })), 'SELLER');
    expect(seller.querySelector('vvs-lot-cost-offer')).toBeNull();
  });

  it.each(['DRAFT', 'CURING', 'CANCELLED'] as const)(
    'ne propose pas d’annuler un lot %s',
    async (status) => {
      const element = await open(() => of(lot({ status })));

      expect(element.querySelector('.cancel')).toBeNull();
    },
  );
});
