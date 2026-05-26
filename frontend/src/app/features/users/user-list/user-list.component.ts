import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { UserService, NotificationService } from '../../../core/services';
import { UserResponse } from '../../../core/models';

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
      next: () => {
        this.notify.success('Usuário criado! Link de ativação enviado por e-mail.');
        this.closeSheet();
        this.loadUsers();
        this.formLoading = false;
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

  reenviarAtivacao(user: UserResponse): void {
    this.userService.reenviarAtivacao(user.id).subscribe({
      next: (res) => {
        this.notify.success(res.mensagem);
      },
      error: (err) => {
        this.notify.error(err.error?.mensagem || 'Erro ao reenviar ativação.');
      }
    });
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
