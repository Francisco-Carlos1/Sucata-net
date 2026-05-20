import { Component } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService, NotificationService } from '../../../core/services';

@Component({
  selector: 'app-forgot-password',
  templateUrl: './forgot-password.component.html',
  styleUrls: ['./forgot-password.component.css']
})
export class ForgotPasswordComponent {
  form: FormGroup;
  loading = false;
  successMessage = '';

  constructor(
    private fb: FormBuilder,
    private auth: AuthService,
    private notify: NotificationService,
    private router: Router
  ) {
    this.form = this.fb.group({
      email: ['', [Validators.required]]
    });
  }

  onSubmit(): void {
    if (this.form.invalid || this.loading) return;
    this.loading = true;
    this.successMessage = '';

    this.auth.forgotPassword(this.form.value.email).subscribe({
      next: (res) => {
        this.loading = false;
        this.successMessage = res.mensagem;
        this.notify.success(res.mensagem);
      },
      error: (err) => {
        this.loading = false;
        // Even on error (like user not found), we should ideally show the same message for security, 
        // but backend already does this. If 500, show generic error.
        this.notify.error(err.error?.mensagem || 'Ocorreu um erro ao processar sua solicitação.');
      }
    });
  }

  voltar(): void {
    this.router.navigate(['/login']);
  }
}
