import { Component, OnInit } from '@angular/core';
import { ReportService, NotificationService } from '../../core/services';
import { ReportResponse } from '../../core/models';

@Component({
  selector: 'app-reports',
  templateUrl: './reports.component.html',
  styleUrls: ['./reports.component.css']
})
export class ReportsComponent implements OnInit {
  report: ReportResponse | null = null;
  loading = true;
  periodo: 'SEMANA' | 'MES' = 'SEMANA';

  constructor(
    private reportService: ReportService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    this.loadReport();
  }

  loadReport(): void {
    this.loading = true;
    this.reportService.obterRelatorioCompras(this.periodo).subscribe({
      next: (report) => {
        this.report = report;
        this.loading = false;
      },
      error: () => {
        this.notify.error('Erro ao carregar o relatório de compras.');
        this.loading = false;
      }
    });
  }

  setPeriodo(periodo: 'SEMANA' | 'MES'): void {
    if (this.periodo === periodo) return;
    this.periodo = periodo;
    this.loadReport();
  }

  getUnidadeLabel(unidade: string): string {
    return unidade === 'KG' ? 'kg' : 'un';
  }
}
