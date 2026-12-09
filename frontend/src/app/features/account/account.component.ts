import { Component } from '@angular/core';
import { AuthService, NotificationService } from '../../core/services';

/** Minha conta: dados do usuário logado e troca da própria senha. */
@Component({
  selector: 'app-account',
  templateUrl: './account.component.html',
  styleUrls: ['./account.component.css']
})
export class AccountComponent {
  readonly minimo = 12;
  senhaAtual = '';
  novaSenha = '';
  confirmar = '';
  mostrar = false;
  salvando = false;
  erro = '';

  constructor(public auth: AuthService, private notify: NotificationService) {}

  get perfil(): string {
    return this.auth.user?.role === 'ADMIN' ? 'Administrador' : 'Operador';
  }

  salvar(): void {
    if (this.salvando) return;
    this.erro = '';
    if (!this.senhaAtual) { this.erro = 'Informe a senha atual.'; return; }
    if (this.novaSenha.length < this.minimo) { this.erro = `A nova senha precisa ter pelo menos ${this.minimo} caracteres.`; return; }
    if (this.novaSenha !== this.confirmar) { this.erro = 'A confirmação não é igual à nova senha.'; return; }
    if (this.novaSenha === this.senhaAtual) { this.erro = 'A nova senha precisa ser diferente da atual.'; return; }
    this.salvando = true;
    this.auth.alterarSenha(this.senhaAtual, this.novaSenha).subscribe({
      next: () => {
        this.salvando = false;
        this.senhaAtual = this.novaSenha = this.confirmar = '';
        this.notify.success('✓ Senha alterada. Os outros aparelhos vão pedir login de novo.');
      },
      error: err => {
        this.salvando = false;
        this.erro = err?.error?.campos?.[0]?.mensagem || err?.error?.mensagem || 'Não foi possível alterar a senha. Tente de novo.';
      }
    });
  }
}
