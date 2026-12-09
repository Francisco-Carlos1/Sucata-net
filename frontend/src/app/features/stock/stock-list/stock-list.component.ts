import { Component, OnInit } from '@angular/core';
import { AuthService, MaterialService, MovimentacaoService, NotificationService } from '../../../core/services';
import { lerNumero } from '../../purchases/compras-util';
import { Material, MovimentacaoRequest } from '../../../core/models';

@Component({
  selector: 'app-stock-list',
  templateUrl: './stock-list.component.html',
  styleUrls: ['./stock-list.component.css']
})
export class StockListComponent implements OnInit {
  materiais: Material[] = [];
  filtered: Material[] = [];
  loading = true;
  error = false;
  busca = '';
  sortBy = 'nome';

  // Sheet: saída (todos) ou acerto do estoque pela contagem (só administrador)
  modo: 'SAIDA' | 'ACERTO' = 'SAIDA';
  showSheet = false;
  sheetMaterial: Material | null = null;
  sheetQuantity = '';
  sheetObs = '';
  sheetLoading = false;

  constructor(
    private materialService: MaterialService,
    private movService: MovimentacaoService,
    private notify: NotificationService,
    public auth: AuthService
  ) {}

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading = true;
    this.materialService.listar().subscribe({
      next: (data) => {
        this.materiais = data;
        this.applyFilter();
        this.loading = false;
      },
      error: () => { this.error = true; this.loading = false; }
    });
  }

  applyFilter(): void {
    let list = [...this.materiais];
    if (this.busca.trim()) {
      const q = this.busca.toLowerCase();
      list = list.filter(m => m.nome.toLowerCase().includes(q));
    }
    if (this.sortBy === 'nome') {
      list.sort((a, b) => a.nome.localeCompare(b.nome));
    } else if (this.sortBy === 'menor') {
      list.sort((a, b) => a.quantidadeAtual - b.quantidadeAtual);
    } else if (this.sortBy === 'maior') {
      list.sort((a, b) => b.quantidadeAtual - a.quantidadeAtual);
    }
    this.filtered = list;
  }

  /** Saída de material. Entradas são registradas na tela Compras. */
  openSheet(m: Material, modo: 'SAIDA' | 'ACERTO' = 'SAIDA'): void {
    this.modo = modo;
    this.sheetMaterial = m;
    this.sheetQuantity = '';
    this.sheetObs = '';
    this.showSheet = true;
  }

  closeSheet(): void { this.showSheet = false; }

  /** Quantidade digitada (aceita "12,5" e "1.250,5"). */
  get qtdDigitada(): number {
    return lerNumero(this.sheetQuantity);
  }

  /** No acerto: diferença entre o contado e o que o sistema tem. */
  get diferencaAcerto(): number {
    const m = this.sheetMaterial, q = this.qtdDigitada;
    return m && q >= 0 ? Math.round((q - m.quantidadeAtual) * 100) / 100 : NaN;
  }

  get podeConfirmar(): boolean {
    const q = this.qtdDigitada;
    if (this.sheetLoading || isNaN(q)) return false;
    if (this.modo === 'SAIDA') return q > 0;
    return q >= 0 && this.diferencaAcerto !== 0 && this.sheetObs.trim().length >= 3;
  }

  submitMovement(): void {
    const m = this.sheetMaterial;
    if (!m || !this.podeConfirmar) return;
    const q = this.qtdDigitada;
    if (Math.abs(q * 100 - Math.round(q * 100)) > 1e-6) {
      this.notify.error('Use no máximo 2 casas decimais.');
      return;
    }
    let req: MovimentacaoRequest;
    if (this.modo === 'ACERTO') {
      const dif = this.diferencaAcerto;
      req = {
        materialId: m.id,
        tipo: dif > 0 ? 'AJUSTE_POSITIVO' : 'AJUSTE_NEGATIVO',
        quantidade: Math.abs(dif),
        observacao: `Acerto de estoque: contado ${this.formatQty(q)} ${this.unidade(m)} (sistema tinha ${this.formatQty(m.quantidadeAtual)}). Motivo: ${this.sheetObs.trim()}`.slice(0, 500)
      };
    } else {
      req = { materialId: m.id, tipo: 'SAIDA', quantidade: q, observacao: this.sheetObs || undefined };
    }
    this.sheetLoading = true;
    this.movService.registrar(req).subscribe({
      next: (mov) => {
        this.notify.success(this.modo === 'ACERTO'
          ? `✓ Estoque de ${mov.materialNome} acertado para ${this.formatQty(mov.quantidadePosterior)} ${mov.materialUnidade}`
          : `✓ Saída de ${this.formatQty(mov.quantidade)} ${mov.materialUnidade} de ${mov.materialNome}`);
        this.sheetLoading = false;
        this.closeSheet();
        this.load();
      },
      error: (err) => {
        this.sheetLoading = false;
        this.notify.error(err.error?.mensagem || 'Erro ao registrar');
      }
    });
  }



  formatQty(n: number): string {
    return n % 1 === 0 ? n.toString() : n.toFixed(2).replace('.', ',');
  }

  unidade(m: Material): string {
    return m.unidadeMedida === 'KG' ? 'kg' : 'un';
  }
}
