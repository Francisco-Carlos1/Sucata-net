import { Component, OnInit } from '@angular/core';
import { ReportService, MaterialService, NotificationService } from '../../core/services';
import { Material, PosicaoEstoque, RelatorioFiltro, RelatorioMovimentacoes, TipoRelatorio } from '../../core/models';

type Aba = TipoRelatorio | 'ESTOQUE';
type Preset = 'HOJE' | 'ONTEM' | '7D' | '30D' | 'PERSONALIZADO';

@Component({
  selector: 'app-reports',
  templateUrl: './reports.component.html',
  styleUrls: ['./reports.component.css']
})
export class ReportsComponent implements OnInit {
  aba: Aba = 'ENTRADA';
  preset: Preset = 'HOJE';
  inicio = '';
  fim = '';
  materialId: number | null = null;
  materiais: Material[] = [];

  relatorio: RelatorioMovimentacoes | null = null;
  estoque: PosicaoEstoque | null = null;
  loading = false;
  exportando = false;

  readonly presets: { valor: Preset; rotulo: string }[] = [
    { valor: 'HOJE', rotulo: 'Hoje' },
    { valor: 'ONTEM', rotulo: 'Ontem' },
    { valor: '7D', rotulo: '7 dias' },
    { valor: '30D', rotulo: '30 dias' },
    { valor: 'PERSONALIZADO', rotulo: 'Escolher datas' }
  ];

  constructor(
    private reportService: ReportService,
    private materialService: MaterialService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    this.materialService.listar().subscribe({ next: m => this.materiais = m });
    this.aplicarPreset('HOJE');
  }

  get compras(): boolean {
    return this.aba === 'ENTRADA';
  }

  get titulo(): string {
    return this.aba === 'ENTRADA' ? 'Relatório de Compras'
      : this.aba === 'SAIDA' ? 'Relatório de Saídas' : 'Posição do Estoque';
  }

  get descricaoPeriodo(): string {
    return this.inicio === this.fim
      ? this.dataBr(this.inicio)
      : `${this.dataBr(this.inicio)} a ${this.dataBr(this.fim)}`;
  }

  get nomeMaterialFiltro(): string {
    return this.materiais.find(m => m.id === this.materialId)?.nome || 'Todos os materiais';
  }

  get datasInvalidas(): boolean {
    return !this.inicio || !this.fim || this.fim < this.inicio;
  }

  mudarAba(aba: Aba): void {
    if (this.aba === aba) return;
    this.aba = aba;
    this.carregar();
  }

  aplicarPreset(preset: Preset): void {
    this.preset = preset;
    const hoje = new Date();
    const dias = (n: number) => { const d = new Date(hoje); d.setDate(d.getDate() - n); return d; };
    switch (preset) {
      case 'HOJE': this.inicio = this.fim = this.iso(hoje); break;
      case 'ONTEM': this.inicio = this.fim = this.iso(dias(1)); break;
      case '7D': this.inicio = this.iso(dias(6)); this.fim = this.iso(hoje); break;
      case '30D': this.inicio = this.iso(dias(29)); this.fim = this.iso(hoje); break;
      case 'PERSONALIZADO': if (!this.inicio) { this.inicio = this.fim = this.iso(hoje); } return; // espera o usuário escolher
    }
    this.carregar();
  }

  carregar(): void {
    if (this.aba === 'ESTOQUE') {
      this.loading = true;
      this.reportService.estoque().subscribe({
        next: e => { this.estoque = e; this.loading = false; },
        error: err => this.falhou(err)
      });
      return;
    }
    if (this.datasInvalidas) {
      this.notify.error('Verifique as datas: a data final não pode ser anterior à inicial.');
      return;
    }
    this.loading = true;
    this.reportService.movimentacoes(this.filtro()).subscribe({
      next: r => { this.relatorio = r; this.loading = false; },
      error: err => this.falhou(err)
    });
  }

  exportarExcel(): void {
    if (this.exportando) return;
    this.exportando = true;
    const download = this.aba === 'ESTOQUE'
      ? this.reportService.baixarExcelEstoque()
      : this.reportService.baixarExcelMovimentacoes(this.filtro());
    download.subscribe({
      next: () => { this.exportando = false; },
      error: () => { this.exportando = false; this.notify.error('Não foi possível gerar o Excel.'); }
    });
  }

  imprimir(): void {
    window.print();
  }

  unidade(u: string): string {
    return u === 'KG' ? 'kg' : 'un';
  }

  dataHora(iso: string): string {
    return new Date(iso).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
  }

  private filtro(): RelatorioFiltro {
    return { tipo: this.aba as TipoRelatorio, inicio: this.inicio, fim: this.fim, materialId: this.materialId };
  }

  private falhou(err: any): void {
    this.loading = false;
    this.notify.error(err?.error?.mensagem || 'Erro ao carregar o relatório.');
  }

  /** Data local (horário do navegador, Brasília) no formato yyyy-MM-dd. */
  private iso(d: Date): string {
    const p = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
  }

  private dataBr(iso: string): string {
    const [a, m, d] = iso.split('-');
    return `${d}/${m}/${a}`;
  }
}
