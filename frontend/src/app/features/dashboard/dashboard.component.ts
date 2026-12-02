import { Component, OnInit } from '@angular/core';
import { DashboardService, AuthService } from '../../core/services';
import { DashboardData, Movimentacao } from '../../core/models';

/** Início: resumo do dia. O registro de entradas e saídas fica na tela de Estoque. */
@Component({
  selector: 'app-dashboard',
  templateUrl: './dashboard.component.html',
  styleUrls: ['./dashboard.component.css']
})
export class DashboardComponent implements OnInit {
  data: DashboardData | null = null;
  loading = true;
  error = false;

  /** Ex.: "Quarta-feira, 2 de dezembro" (só a primeira letra maiúscula) */
  readonly hoje = (() => {
    const s = new Date().toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric', month: 'long' });
    return s.charAt(0).toUpperCase() + s.slice(1);
  })();

  constructor(
    public auth: AuthService,
    private dashboardService: DashboardService
  ) {}

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    this.loading = true;
    this.error = false;
    this.dashboardService.obter().subscribe({
      next: (data) => { this.data = data; this.loading = false; },
      error: () => { this.error = true; this.loading = false; }
    });
  }

  entrou(mov: Movimentacao): boolean {
    return mov.tipo === 'ENTRADA' || mov.tipo === 'AJUSTE_POSITIVO';
  }

  formatQty(n: number): string {
    return n % 1 === 0 ? n.toString() : n.toFixed(2).replace('.', ',');
  }

  getMovLabel(tipo: string): string {
    const labels: Record<string, string> = {
      'ENTRADA': 'Entrada', 'SAIDA': 'Saída',
      'AJUSTE_POSITIVO': 'Ajuste +', 'AJUSTE_NEGATIVO': 'Ajuste −'
    };
    return labels[tipo] || tipo;
  }

  timeAgo(dateStr: string): string {
    const diffMs = Date.now() - new Date(dateStr).getTime();
    const mins = Math.floor(diffMs / 60000);
    if (mins < 1) return 'agora';
    if (mins < 60) return `há ${mins} min`;
    const hours = Math.floor(mins / 60);
    if (hours < 24) return `há ${hours} h`;
    const days = Math.floor(hours / 24);
    return days === 1 ? 'ontem' : `há ${days} dias`;
  }
}
