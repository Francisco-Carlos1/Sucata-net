import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators, AbstractControl, ValidationErrors } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService, NotificationService } from '../../../core/services';

@Component({
  selector: 'app-reset-password',
  templateUrl: './reset-password.component.html',
  styleUrls: ['./reset-password.component.css']
})
export class ResetPasswordComponent implements OnInit {
  form: FormGroup;
  loading = false;
  token: string | null = null;
  error = '';
  showPassword = false;
  showConfirmPassword = false;
  passwordStrength: 'fraca' | 'media' | 'forte' | '' = '';
  passwordStrengthLabel = '';
  passwordStrengthPercent = 0;

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private auth: AuthService,
    private notify: NotificationService,
    private router: Router
  ) {
    this.form = this.fb.group({
      novaSenha: ['', [Validators.required, Validators.minLength(12)]],
      confirmarSenha: ['', [Validators.required]]
    }, { validators: this.passwordMatchValidator });

    // Listen to password changes to calculate strength
    this.form.get('novaSenha')?.valueChanges.subscribe(value => {
      this.calculateStrength(value);
    });
  }

  togglePasswordVisibility(): void {
    this.showPassword = !this.showPassword;
  }

  toggleConfirmPasswordVisibility(): void {
    this.showConfirmPassword = !this.showConfirmPassword;
  }

  calculateStrength(password: string): void {
    if (!password) {
      this.passwordStrength = '';
      this.passwordStrengthLabel = '';
      this.passwordStrengthPercent = 0;
      return;
    }

    let score = 0;
    if (password.length >= 12) score += 1;
    if (password.length >= 16) score += 1;
    if (/[A-Z]/.test(password)) score += 1;
    if (/[a-z]/.test(password)) score += 1;
    if (/[0-9]/.test(password)) score += 1;
    if (/[^A-Za-z0-9]/.test(password)) score += 1;

    // Reject common passwords
    const commonPasswords = ['123456', '12345678', '123456789', 'senha123', 'admin123', 'qwerty', 'password'];
    const isCommon = commonPasswords.some(p => password.toLowerCase().includes(p));

    if (password.length < 12 || isCommon || score < 3) {
      this.passwordStrength = 'fraca';
      this.passwordStrengthLabel = isCommon ? 'Senha muito comum' : 'Fraca';
      this.passwordStrengthPercent = 33;
    } else if (score >= 3 && score < 5) {
      this.passwordStrength = 'media';
      this.passwordStrengthLabel = 'Média';
      this.passwordStrengthPercent = 66;
    } else {
      this.passwordStrength = 'forte';
      this.passwordStrengthLabel = 'Forte';
      this.passwordStrengthPercent = 100;
    }
  }

  ngOnInit(): void {
    this.token = this.route.snapshot.queryParamMap.get('token');
    if (!this.token) {
      this.error = 'Token de recuperação inválido ou não fornecido.';
    }
  }

  passwordMatchValidator(control: AbstractControl): ValidationErrors | null {
    const password = control.get('novaSenha');
    const confirm = control.get('confirmarSenha');
    if (password && confirm && password.value !== confirm.value) {
      return { mismatch: true };
    }
    return null;
  }

  onSubmit(): void {
    if (this.form.invalid || this.loading || !this.token) return;
    this.loading = true;
    this.error = '';

    const { novaSenha } = this.form.value;

    this.auth.resetPassword(this.token, novaSenha).subscribe({
      next: (res) => {
        this.notify.success(res.mensagem);
        this.router.navigate(['/login']);
      },
      error: (err) => {
        this.loading = false;
        this.error = err.error?.mensagem || 'Ocorreu um erro ao redefinir a senha.';
        this.notify.error(this.error);
      }
    });
  }

  voltar(): void {
    this.router.navigate(['/login']);
  }
}
