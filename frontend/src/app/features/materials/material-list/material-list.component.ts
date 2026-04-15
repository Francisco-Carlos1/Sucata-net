import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { MaterialService, NotificationService, AuthService } from '../../../core/services';
import { Material } from '../../../core/models';

@Component({
  selector: 'app-material-list',
  templateUrl: './material-list.component.html',
  styleUrls: ['./material-list.component.css']
})
export class MaterialListComponent implements OnInit {
  materiais: Material[] = [];
  loading = true;
  error = false;
  confirmDelete: Material | null = null;

  constructor(
    public auth: AuthService,
    private materialService: MaterialService,
    private notify: NotificationService,
    private router: Router
  ) {}

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading = true;
    this.materialService.listar().subscribe({
      next: (data) => { this.materiais = data; this.loading = false; },
      error: () => { this.error = true; this.loading = false; }
    });
  }

  novo(): void { this.router.navigate(['/materiais/novo']); }
  editar(id: number): void { this.router.navigate(['/materiais/editar', id]); }

  askDelete(m: Material): void { this.confirmDelete = m; }
  cancelDelete(): void { this.confirmDelete = null; }

  doDelete(): void {
    if (!this.confirmDelete) return;
    const nome = this.confirmDelete.nome;
    this.materialService.desativar(this.confirmDelete.id).subscribe({
      next: () => {
        this.notify.success(`Material "${nome}" removido`);
        this.confirmDelete = null;
        this.load();
      },
      error: (err) => {
        this.notify.error(err.error?.mensagem || 'Erro ao remover');
        this.confirmDelete = null;
      }
    });
  }
}
