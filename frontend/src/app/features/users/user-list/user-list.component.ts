import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { UserService, NotificationService } from '../../../core/services';
import { LinkAcesso, UserResponse } from '../../../core/models';
import { copiarTexto } from '../../purchases/compras-util';

@Component({
  selector: 'app-user-list',
  templateUrl: './user-list.component.html',
  styleUrls: ['./user-list.component.css']
})
export class UserListComponent implements OnInit {
  users: UserResponse[] = [];
  loading = true;
  showSheet = false;
  formLoading = false;
  form: FormGroup;
  /** Link gerado para o administrador enviar ao usuário */
  link: { nome: string; url: string; primeiroAcesso: boolean; horas: number } | null = null;
  gerandoId: number | null = null;

  constructor(
    private userService: UserService,
    private notify: NotificationService,
    private fb: FormBuilder
  ) {
    this.form = this.fb.group({
      nome: ['', [Validators.required, Validators.maxLength(100)]],
      login: ['', [Validators.required, Validators.maxLength(50)]],
      email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
      role: ['OPERADOR', [Validators.required]]
    });
  }

  ngOnInit(): void {
    this.loadUsers();
  }

  loadUsers(): void {
    this.loading = true;
    this.userService.listar().subscribe({
      next: (users) => {
        this.users = users;
        this.loading = false;
      },
      error: () => {
        this.notify.error('Erro ao carregar usuários.');
        this.loading = false;
      }
    });
  }

  openSheet(): void {
    this.form.reset({ role: 'OPERADOR' });
    this.showSheet = true;
  }

  closeSheet(): void {
    this.showSheet = false;
  }

  onSubmit(): void {
    if (this.form.invalid || this.formLoading) return;
    this.formLoading = true;

    this.userService.criar(this.form.value).subscribe({
      next: (res) => {
        this.notify.success('Usuário criado! Envie o link de primeiro acesso para ele.');
        this.closeSheet();
        this.loadUsers();
        this.formLoading = false;
        this.mostrarLink(res);
      },
      error: (err) => {
        this.notify.error(err.error?.mensagem || 'Erro ao criar usuário.');
        this.formLoading = false;
      }
    });
  }

  toggleAtivo(user: UserResponse): void {
    const action = user.ativo ? 'desativar' : 'ativar';
    this.userService.toggleAtivo(user.id).subscribe({
      next: (updated) => {
        const idx = this.users.findIndex(u => u.id === updated.id);
        if (idx >= 0) this.users[idx] = updated;
        this.notify.success(`Usuário ${updated.ativo ? 'ativado' : 'desativado'} com sucesso.`);
      },
      error: (err) => {
        this.notify.error(err.error?.mensagem || `Erro ao ${action} usuário.`);
      }
    });
  }

  gerarLink(user: UserResponse): void {
    const aviso = user.pendente
      ? `Gerar um novo link de primeiro acesso para ${user.nome}? O link anterior deixa de valer.`
      : `Gerar um link para ${user.nome} criar uma senha nova? A senha atual continua valendo até ele usar o link.`;
    if (this.gerandoId || !confirm(aviso)) return;
    this.gerandoId = user.id;
    this.userService.linkAcesso(user.id).subscribe({
      next: (res) => { this.gerandoId = null; this.mostrarLink(res); },
      error: (err) => {
        this.gerandoId = null;
        this.notify.error(err.error?.mensagem || 'Erro ao gerar o link.');
      }
    });
  }

  private mostrarLink(res: LinkAcesso): void {
    this.link = {
      nome: res.usuario.nome,
      url: `${window.location.origin}${res.caminho}?token=${encodeURIComponent(res.token)}`,
      primeiroAcesso: res.caminho === '/login/set-password',
      horas: res.validadeHoras
    };
  }

  get textoMensagem(): string {
    if (!this.link) return '';
    const acao = this.link.primeiroAcesso ? 'criar sua senha no SUCATA.net' : 'criar uma senha nova no SUCATA.net';
    return `Olá, ${this.link.nome}! Use este link para ${acao} (vale por ${this.link.horas} horas):
${this.link.url}`;
  }

  async copiarLink(): Promise<void> {
    if (this.link && await copiarTexto(this.link.url)) this.notify.success('✓ Link copiado');
    else this.notify.error('Não foi possível copiar. Selecione o link e copie.');
  }

  whatsappLink(): void {
    window.open('https://wa.me/?text=' + encodeURIComponent(this.textoMensagem), '_blank', 'noopener');
  }

  getStatusLabel(user: UserResponse): string {
    if (user.pendente) return 'Pendente';
    return user.ativo ? 'Ativo' : 'Inativo';
  }

  getStatusClass(user: UserResponse): string {
    if (user.pendente) return 'status-pendente';
    return user.ativo ? 'status-ativo' : 'status-inativo';
  }

  getRoleLabel(role: string): string {
    return role === 'ADMIN' ? 'Administrador' : 'Operador';
  }
}
