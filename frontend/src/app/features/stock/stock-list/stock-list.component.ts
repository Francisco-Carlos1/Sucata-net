import { Component, OnInit } from '@angular/core';
import { MaterialService, MovimentacaoService, NotificationService } from '../../../core/services';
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

  // Sheet
  showSheet = false;
  sheetMaterial: Material | null = null;
  sheetQuantity = '';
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

  /** Saída de material. Entradas são registradas na tela Compras. */
  openSheet(m: Material): void {
    this.sheetMaterial = m;
    this.sheetQuantity = '';
    this.sheetObs = '';
    this.showSheet = true;
  }

  closeSheet(): void { this.showSheet = false; }

  submitMovement(): void {
    if (!this.sheetMaterial || !this.sheetQuantity || this.sheetLoading) return;
    this.sheetLoading = true;
    const req: MovimentacaoRequest = {
      materialId: this.sheetMaterial.id,
      tipo: 'SAIDA',
      quantidade: parseFloat(this.sheetQuantity),
      observacao: this.sheetObs || undefined
    };
    this.movService.registrar(req).subscribe({
      next: (mov) => {
        this.notify.success(`✓ Saída de ${mov.quantidade} ${mov.materialUnidade} de ${mov.materialNome}`);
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
