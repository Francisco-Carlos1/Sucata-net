import { Component, OnInit } from '@angular/core';
import { MaterialService, MovimentacaoService, NotificationService } from '../../../core/services';
import { Material, MovimentacaoRequest, calcularCustoMedio } from '../../../core/models';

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

  // Sheet
  showSheet = false;
  sheetMaterial: Material | null = null;
  sheetType: 'ENTRADA' | 'SAIDA' = 'ENTRADA';
  sheetQuantity = '';
  sheetPrice = '';
  sheetObs = '';
  sheetLoading = false;

  constructor(
    private materialService: MaterialService,
    private movService: MovimentacaoService,
    private notify: NotificationService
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

  openSheet(m: Material, tipo: 'ENTRADA' | 'SAIDA'): void {
    this.sheetMaterial = m;
    this.sheetType = tipo;
    this.sheetQuantity = '';
    // Na compra, o preço vem preenchido com o preço de referência e pode ser negociado
    this.sheetPrice = tipo === 'ENTRADA' ? String(m.preco ?? 0) : '';
    this.sheetObs = '';
    this.showSheet = true;
  }

  get sheetPriceInvalid(): boolean {
    return this.sheetType === 'ENTRADA' && (this.sheetPrice === '' || this.sheetPrice === null || +this.sheetPrice < 0);
  }

  get sheetTotal(): number {
    return (+this.sheetQuantity || 0) * (+this.sheetPrice || 0);
  }

  get sheetNovoCusto(): number {
    if (!this.sheetMaterial) return 0;
    return calcularCustoMedio(this.sheetMaterial, +this.sheetQuantity || 0, +this.sheetPrice || 0);
  }

  closeSheet(): void { this.showSheet = false; }

  submitMovement(): void {
    if (!this.sheetMaterial || !this.sheetQuantity || this.sheetPriceInvalid || this.sheetLoading) return;
    this.sheetLoading = true;
    const req: MovimentacaoRequest = {
      materialId: this.sheetMaterial.id,
      tipo: this.sheetType,
      quantidade: parseFloat(this.sheetQuantity),
      precoUnitario: this.sheetType === 'ENTRADA' ? parseFloat(this.sheetPrice) : undefined,
      observacao: this.sheetObs || undefined
    };
    this.movService.registrar(req).subscribe({
      next: (mov) => {
        const label = this.sheetType === 'ENTRADA' ? 'Entrada' : 'Saída';
        this.notify.success(`✓ ${label} de ${mov.quantidade} ${mov.materialUnidade} de ${mov.materialNome}`);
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
