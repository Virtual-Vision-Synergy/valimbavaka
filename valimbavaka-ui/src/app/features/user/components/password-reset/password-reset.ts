import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { UserService } from '../../data-access/user-service';

/** 15 caractères minimum sans MFA (convention §9.2), comme le serveur. */
const MIN_PASSWORD_LENGTH = 15;

/**
 * Mot de passe oublié : l'administrateur en donne un provisoire, que la personne change à sa connexion. Le champ est
 * en clair pour pouvoir le dicter ou le recopier ; il est vidé dès l'enregistrement.
 */
@Component({
  selector: 'vvs-password-reset',
  imports: [ReactiveFormsModule, TranslatePipe],
  templateUrl: './password-reset.html',
  styleUrl: './password-reset.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PasswordReset {
  private readonly userService = inject(UserService);
  private readonly toast = inject(ToastService);

  readonly userId = input.required<string>();

  protected readonly minLength = MIN_PASSWORD_LENGTH;
  protected readonly saving = signal(false);
  protected readonly failure = signal<string | null>(null);
  protected readonly password = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.minLength(MIN_PASSWORD_LENGTH)],
  });

  /** Groupe nécessaire à `ngSubmit` : sans lui, le navigateur recharge la page à l'envoi. */
  protected readonly form = new FormGroup({ password: this.password });

  protected save(): void {
    if (this.password.invalid || this.saving()) {
      this.password.markAsTouched();
      return;
    }
    this.saving.set(true);
    this.failure.set(null);
    this.userService
      .resetPassword(this.userId(), this.password.value)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => {
          this.password.reset();
          this.toast.show('user.passwordReset.done');
        },
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}
