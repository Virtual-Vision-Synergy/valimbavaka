import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { businessToday, driverLabel } from '../../data-access/delivery-mapping';
import {
  DeliveryDriverRDto,
  DeliveryOrderRDto,
  DeliveryOrderUpdateWDto,
  DeliveryRDto,
} from '../../data-access/delivery-models';
import { PHONE_PATTERN } from '../../data-access/delivery-rules';
import { DeliveryService } from '../../data-access/delivery-service';
import { openDialog } from '../../data-access/open-dialog';

/**
 * Modification d'une commande à préparer (LIV-09, administrateur) : livreur, jour, téléphone et adresse. Une commande
 * en retard peut garder son jour ; un nouveau jour ne peut pas être passé. Les refus du serveur (commande partie ou
 * modifiée entre-temps) restent affichés dans la boîte.
 */
@Component({
  selector: 'vvs-delivery-edit-dialog',
  imports: [ReactiveFormsModule, TranslatePipe, DateInput],
  templateUrl: './delivery-edit-dialog.html',
  styleUrl: './delivery-edit-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeliveryEditDialog implements OnInit {
  private readonly deliveryService = inject(DeliveryService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly activeDrivers = signal<readonly DeliveryDriverRDto[]>([]);

  readonly delivery = input.required<DeliveryRDto>();
  readonly saved = output<DeliveryOrderRDto>();
  readonly dismissed = output();

  protected readonly today = businessToday();
  protected readonly earliest = computed(() =>
    this.delivery().scheduledDate < this.today ? this.delivery().scheduledDate : this.today,
  );
  /** Livreurs actifs ; celui de la commande y reste même désactivé depuis, tant qu'il n'est pas remplacé. */
  protected readonly drivers = computed(() => {
    const options = this.activeDrivers().map((driver) => ({
      id: driver.id,
      label: driverLabel(driver),
    }));
    const current = this.delivery().roundId;
    return !current || options.some((option) => option.id === current)
      ? options
      : [{ id: current, label: '—' }, ...options];
  });
  protected readonly form = inject(FormBuilder).nonNullable.group({
    driverId: ['', Validators.required],
    scheduledDate: ['', [Validators.required, (date: AbstractControl) => this.checkDay(date)]],
    customerPhone: ['', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
    address: ['', [Validators.pattern(/\S/), Validators.required, Validators.maxLength(255)]],
    district: ['', Validators.maxLength(80)],
  });
  protected readonly submitting = signal(false);
  protected readonly failure = signal<string | null>(null);

  constructor() {
    afterNextRender(() => openDialog(this.dialog().nativeElement));
    this.deliveryService
      .drivers()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (drivers) => this.activeDrivers.set(drivers),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }

  ngOnInit(): void {
    const delivery = this.delivery();
    this.form.setValue({
      driverId: delivery.roundId ?? '',
      scheduledDate: delivery.scheduledDate,
      customerPhone: delivery.phone,
      address: delivery.street,
      district: delivery.district,
    });
  }

  protected close(): void {
    if (!this.submitting()) {
      this.dismissed.emit();
    }
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.submitting()) {
      return;
    }
    this.failure.set(null);
    this.submitting.set(true);
    this.deliveryService
      .updateOrder(this.delivery().id, this.body())
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: (order) => this.saved.emit(order),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }

  private body(): DeliveryOrderUpdateWDto {
    const value = this.form.getRawValue();
    return {
      driverId: value.driverId,
      scheduledDate: value.scheduledDate,
      customerPhone: value.customerPhone.trim(),
      address: value.address.trim(),
      district: value.district.trim() || null,
      version: this.delivery().version,
    };
  }

  /** Le jour inchangé d'une commande en retard est accepté ; le format ISO se compare comme une chaîne. */
  private checkDay(control: AbstractControl): ValidationErrors | null {
    const day = control.value as string;
    return day && day < this.today && day !== this.delivery().scheduledDate ? { past: true } : null;
  }
}
