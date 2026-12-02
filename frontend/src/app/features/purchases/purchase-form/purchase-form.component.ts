import { Component, ElementRef, OnInit, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { CompraService, MaterialService, NotificationService } from '../../../core/services';
import {
  CompraRequest, FORMAS_PAGAMENTO, FormaPagamento, Material, StatusPagamento, VendedorSugestao
} from '../../../core/models';
import { centavos, lerNumero, paraCampo, qtdBr, unidade } from '../compras-util';

interface ItemNaTela {
  material: Material;
  quantidade: number;
  preco: number;
  total: number;
}

@Component({
  selector: 'app-purchase-form',
  templateUrl: './purchase-form.component.html',
  styleUrls: ['./purchase-form.component.css']
})
export class PurchaseFormComponent implements OnInit {
  @ViewChild('campoMaterial') campoMaterial?: ElementRef<HTMLSelectElement>;

  readonly formas = FORMAS_PAGAMENTO;
  readonly unidade = unidade;
  readonly qtdBr = qtdBr;

  // Dados da compra
  vendedorNome = '';
  chavePix = '';
  formaPagamento: FormaPagamento = 'PIX';
  statusPagamento: StatusPagamento = 'PENDENTE';
  observacao = '';

  // Material sendo adicionado
  materialId: number | null = null;
  quantidade = '';
  preco = '';
  erroItem = '';

  itens: ItemNaTela[] = [];
  materiais: Material[] = [];
  vendedores: VendedorSugestao[] = [];
  carregando = true;
  salvando = false;

  constructor(
    private compraService: CompraService,
    private materialService: MaterialService,
    private notify: NotificationService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.materialService.listar().subscribe({
      next: m => { this.materiais = m.filter(x => x.ativo); this.carregando = false; },
      error: () => { this.carregando = false; this.notify.error('Não foi possível carregar os materiais.'); }
    });
    this.compraService.vendedores().subscribe({ next: v => this.vendedores = v, error: () => {} });
  }

  get material(): Material | undefined {
    return this.materiais.find(m => m.id === this.materialId);
  }

  get valorItem(): number {
    const q = lerNumero(this.quantidade), p = lerNumero(this.preco);
    return q > 0 && p >= 0 ? centavos(q * p) : 0;
  }

  get total(): number {
    return centavos(this.itens.reduce((s, i) => s + i.total, 0));
  }

  get pesoTotal(): string {
    const kg = this.itens.filter(i => i.material.unidadeMedida === 'KG').reduce((s, i) => s + i.quantidade, 0);
    const un = this.itens.filter(i => i.material.unidadeMedida === 'UN').reduce((s, i) => s + i.quantidade, 0);
    return [kg > 0 ? `${qtdBr(kg)} kg` : '', un > 0 ? `${qtdBr(un)} un` : ''].filter(Boolean).join(' + ') || '0 kg';
  }

  /** O item está parcialmente preenchido (para não perder o que foi digitado ao registrar). */
  get itemPendente(): boolean {
    return !!(this.materialId || this.quantidade.trim());
  }

  aoEscolherMaterial(): void {
    this.erroItem = '';
    // O preço vem com o preço de referência e pode ser negociado
    this.preco = this.material ? paraCampo(this.material.preco) : '';
  }

  aoMudarVendedor(): void {
    const v = this.vendedores.find(x => x.nome.toLowerCase() === this.vendedorNome.trim().toLowerCase());
    if (v?.chavePix && !this.chavePix.trim()) this.chavePix = v.chavePix;
  }

  adicionar(): boolean {
    const q = lerNumero(this.quantidade), p = lerNumero(this.preco);
    const m = this.material;
    if (!m) { this.erroItem = 'Escolha o material.'; return false; }
    if (!(q > 0)) { this.erroItem = 'Informe o peso (maior que zero).'; return false; }
    if (Math.abs(q * 100 - Math.round(q * 100)) > 1e-6) {
      this.erroItem = 'Use no máximo 2 casas decimais no peso.'; return false;
    }
    if (!(p >= 0) || this.preco.trim() === '') { this.erroItem = 'Informe o preço por ' + unidade(m.unidadeMedida) + '.'; return false; }
    this.itens.push({ material: m, quantidade: q, preco: centavos(p), total: centavos(q * centavos(p)) });
    this.materialId = null;
    this.quantidade = '';
    this.preco = '';
    this.erroItem = '';
    setTimeout(() => this.campoMaterial?.nativeElement.focus());
    return true;
  }

  remover(i: number): void {
    this.itens.splice(i, 1);
  }

  registrar(): void {
    if (this.salvando) return;
    if (this.itemPendente && !this.adicionar()) return;
    if (this.itens.length === 0) {
      this.erroItem = 'Adicione pelo menos um material.';
      return;
    }
    const req: CompraRequest = {
      vendedorNome: this.vendedorNome.trim() || undefined,
      chavePix: this.chavePix.trim() || undefined,
      formaPagamento: this.formaPagamento,
      statusPagamento: this.statusPagamento,
      observacao: this.observacao.trim() || undefined,
      itens: this.itens.map(i => ({ materialId: i.material.id, quantidade: i.quantidade, precoUnitario: i.preco }))
    };
    this.salvando = true;
    this.compraService.registrar(req).subscribe({
      next: c => {
        this.notify.success(`✓ Compra nº ${c.id} registrada`);
        this.router.navigate(['/compras', c.id], { queryParams: { nova: 1 } });
      },
      error: err => {
        this.salvando = false;
        this.notify.error(err.error?.mensagem || 'Não foi possível registrar a compra. Ela continua na tela.');
      }
    });
  }
}
