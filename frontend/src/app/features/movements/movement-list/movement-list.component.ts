import { Component, OnInit } from '@angular/core';
import { MovimentacaoService, MaterialService } from '../../../core/services';
import { Movimentacao, Material, TipoMovimentacao } from '../../../core/models';

@Component({
  selector: 'app-movement-list',
  templateUrl: './movement-list.component.html',
  styleUrls: ['./movement-list.component.css']
})
export class MovementListComponent implements OnInit {
  movimentacoes: Movimentacao[] = [];
  materiais: Material[] = [];
  loading = true;
  loadingMore = false;
  error = false;

  filterMaterial: number | null = null;
  filterTipo: TipoMovimentacao | null = null;

  page = 0;
  totalPages = 0;

  constructor(
    private movService: MovimentacaoService,
    private materialService: MaterialService
  ) {}

  ngOnInit(): void {
    this.materialService.listar().subscribe(m => this.materiais = m);
    this.load();
  }

  load(): void {
    this.loading = true;
    this.page = 0;
    this.movService.listar({
      materialId: this.filterMaterial ?? undefined,
      tipo: this.filterTipo ?? undefined,
      page: 0, size: 20
    }).subscribe({
      next: (res) => {
        this.movimentacoes = res.content;
        this.totalPages = res.totalPages;
        this.loading = false;
      },
      error: () => { this.error = true; this.loading = false; }
    });
  }

  loadMore(): void {
    if (this.loadingMore || this.page + 1 >= this.totalPages) return;
    this.loadingMore = true;
    this.page++;
    this.movService.listar({
      materialId: this.filterMaterial ?? undefined,
      tipo: this.filterTipo ?? undefined,
      page: this.page, size: 20
    }).subscribe({
      next: (res) => {
        this.movimentacoes = [...this.movimentacoes, ...res.content];
        this.loadingMore = false;
      },
      error: () => { this.loadingMore = false; }
    });
  }

  getIcon(tipo: string): string {
    return tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO' ? '↗' : '↙';
  }

  getClass(tipo: string): string {
    return tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO' ? 'mov-in' : 'mov-out';
  }

  getLabel(tipo: string): string {
    const map: any = { ENTRADA: 'Entrada', SAIDA: 'Saída', AJUSTE_POSITIVO: 'Ajuste +', AJUSTE_NEGATIVO: 'Ajuste −' };
    return map[tipo] || tipo;
  }

  formatQty(n: number): string {
    return n % 1 === 0 ? n.toString() : n.toFixed(2);
  }

  formatDate(dateStr: string): string {
    const d = new Date(dateStr);
    const now = new Date();
    const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    const dateDay = new Date(d.getFullYear(), d.getMonth(), d.getDate());
    const diffDays = Math.floor((today.getTime() - dateDay.getTime()) / 86400000);

    const time = d.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
    if (diffDays === 0) return `Hoje, ${time}`;
    if (diffDays === 1) return `Ontem, ${time}`;
    return `${d.toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' })}, ${time}`;
  }

  groupLabel(dateStr: string): string {
    const d = new Date(dateStr);
    const now = new Date();
    const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    const dateDay = new Date(d.getFullYear(), d.getMonth(), d.getDate());
    const diffDays = Math.floor((today.getTime() - dateDay.getTime()) / 86400000);
    if (diffDays === 0) return 'HOJE';
    if (diffDays === 1) return 'ONTEM';
    return d.toLocaleDateString('pt-BR', { day: '2-digit', month: 'long' }).toUpperCase();
  }

  shouldShowGroup(index: number): boolean {
    if (index === 0) return true;
    return this.groupLabel(this.movimentacoes[index].createdAt) !==
           this.groupLabel(this.movimentacoes[index - 1].createdAt);
  }
}
