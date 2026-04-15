import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { MaterialService, NotificationService } from '../../../core/services';

@Component({
  selector: 'app-material-form',
  templateUrl: './material-form.component.html',
  styleUrls: ['./material-form.component.css']
})
export class MaterialFormComponent implements OnInit {
  form: FormGroup;
  editId: number | null = null;
  loading = false;
  loadingData = false;
  isEdit = false;

  constructor(
    private fb: FormBuilder,
    private materialService: MaterialService,
    private notify: NotificationService,
    private router: Router,
    private route: ActivatedRoute
  ) {
    this.form = this.fb.group({
      nome: ['', [Validators.required, Validators.maxLength(100)]],
      unidadeMedida: ['KG', Validators.required],
      preco: [0, [Validators.required, Validators.min(0)]]
    });
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.editId = +id;
      this.isEdit = true;
      this.loadingData = true;
      this.materialService.buscar(this.editId).subscribe({
        next: (m) => {
          this.form.patchValue({
            nome: m.nome,
            unidadeMedida: m.unidadeMedida,
            preco: m.preco || 0
          });
          this.loadingData = false;
        },
        error: () => {
          this.notify.error('Material não encontrado');
          this.router.navigate(['/materiais']);
        }
      });
    }
  }

  onSubmit(): void {
    if (this.form.invalid || this.loading) return;
    this.loading = true;

    const req = { ...this.form.value, estoqueMinimo: 0 };
    const op = this.isEdit
      ? this.materialService.atualizar(this.editId!, req)
      : this.materialService.criar(req);

    op.subscribe({
      next: (m) => {
        this.notify.success(`Material "${m.nome}" ${this.isEdit ? 'atualizado' : 'cadastrado'}!`);
        this.router.navigate(['/materiais']);
      },
      error: (err) => {
        this.loading = false;
        this.notify.error(err.error?.mensagem || 'Erro ao salvar material');
      }
    });
  }

  voltar(): void { this.router.navigate(['/materiais']); }
}
