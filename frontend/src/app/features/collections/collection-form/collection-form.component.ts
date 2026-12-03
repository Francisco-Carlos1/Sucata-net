import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { ColetaService, NotificationService } from '../../../core/services';
import { ColetaRequest } from '../../../core/models';
import { digitos, formatarTelefone } from '../coletas-util';

@Component({
  selector: 'app-collection-form',
  templateUrl: './collection-form.component.html',
  styleUrls: ['./collection-form.component.css']
})
export class CollectionFormComponent implements OnInit {
  id: number | null = null;

  nome = '';
  rua = '';
  numero = '';
  bairro = '';
  telefone = '';
  observacao = '';

  erros: Partial<Record<keyof ColetaRequest, string>> = {};
  carregando = false;
  salvando = false;
  excluindo = false;

  constructor(
    private coletaService: ColetaService,
    private notify: NotificationService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!id) return;
    this.id = id;
    this.carregando = true;
    this.coletaService.buscar(id).subscribe({
      next: c => {
        this.nome = c.nome;
        this.rua = c.rua;
        this.numero = c.numero;
        this.bairro = c.bairro;
        this.telefone = c.telefone;
        this.observacao = c.observacao || '';
        this.carregando = false;
      },
      error: () => {
        this.notify.error('Coleta não encontrada.');
        this.router.navigate(['/coletas']);
      }
    });
  }

  aoDigitarTelefone(valor: string): void {
    this.telefone = formatarTelefone(valor);
    this.erros.telefone = undefined;
  }

  private validar(): boolean {
    this.erros = {};
    if (!this.nome.trim()) this.erros.nome = 'Informe o nome.';
    if (!this.rua.trim()) this.erros.rua = 'Informe a rua.';
    if (!this.numero.trim()) this.erros.numero = 'Informe o número (ou "s/n").';
    if (!this.bairro.trim()) this.erros.bairro = 'Informe o bairro.';
    const d = digitos(this.telefone).length;
    if (d === 0) this.erros.telefone = 'Informe o telefone para contato.';
    else if (d < 10) this.erros.telefone = 'Telefone incompleto: coloque o DDD e o número.';
    return Object.keys(this.erros).length === 0;
  }

  salvar(): void {
    if (this.salvando || !this.validar()) return;
    const req: ColetaRequest = {
      nome: this.nome.trim(),
      rua: this.rua.trim(),
      numero: this.numero.trim(),
      bairro: this.bairro.trim(),
      telefone: this.telefone.trim(),
      observacao: this.observacao.trim() || undefined
    };
    this.salvando = true;
    const pedido = this.id ? this.coletaService.atualizar(this.id, req) : this.coletaService.cadastrar(req);
    pedido.subscribe({
      next: () => {
        this.notify.success(this.id ? '✓ Coleta atualizada' : '✓ Coleta cadastrada');
        this.router.navigate(['/coletas']);
      },
      error: err => {
        this.salvando = false;
        this.notify.error(err.error?.mensagem || 'Não foi possível salvar a coleta.');
      }
    });
  }

  excluir(): void {
    if (!this.id || this.excluindo || !confirm(`Excluir a coleta de ${this.nome}? Isso não pode ser desfeito.`)) return;
    this.excluindo = true;
    this.coletaService.excluir(this.id).subscribe({
      next: () => {
        this.notify.success('Coleta excluída');
        this.router.navigate(['/coletas']);
      },
      error: err => {
        this.excluindo = false;
        this.notify.error(err.error?.mensagem || 'Não foi possível excluir a coleta.');
      }
    });
  }
}
