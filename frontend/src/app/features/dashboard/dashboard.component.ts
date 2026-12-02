import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { DashboardService, AuthService, NotificationService, MovimentacaoService, MaterialService } from '../../core/services';
import { DashboardData, Material, MovimentacaoRequest, calcularCustoMedio } from '../../core/models';

@Component({
  selector: 'app-dashboard',
  templateUrl: './dashboard.component.html',
  styleUrls: ['./dashboard.component.css']
})
export class DashboardComponent implements OnInit {
  data: DashboardData | null = null;
  materiais: Material[] = [];
  loading = true;
  error = false;

  // Movement sheet
  showSheet = false;
  sheetMaterial: Material | null = null;
  sheetType: 'ENTRADA' | 'SAIDA' = 'ENTRADA';
  sheetQuantity = '';
  sheetPrice = '';
  sheetObs = '';
  sheetLoading = false;

  constructor(
    public auth: AuthService,
    private dashboardService: DashboardService,
    private materialService: MaterialService,
    private movService: MovimentacaoService,
    private notify: NotificationService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    this.loading = true;
    this.error = false;
    this.dashboardService.obter().subscribe({
      next: (data) => {
        this.data = data;
        this.materialService.listar().subscribe({
          next: (mats) => {
            this.materiais = mats;
            this.loading = false;
          },
          error: () => { this.error = true; this.loading = false; }
        });
      },
      error: () => { this.error = true; this.loading = false; }
    });
  }

  openSheet(material: Material, type: 'ENTRADA' | 'SAIDA'): void {
    this.sheetMaterial = material;
    this.sheetType = type;
    this.sheetQuantity = '';
    // Na compra, o preço vem preenchido com o preço de referência e pode ser negociado
    this.sheetPrice = type === 'ENTRADA' ? String(material.preco ?? 0) : '';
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

  closeSheet(): void {
    this.showSheet = false;
    this.sheetMaterial = null;
  }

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
        const un = this.sheetMaterial!.unidadeMedida === 'KG' ? 'kg' : 'un';
        this.notify.success(`✓ ${label} de ${mov.quantidade} ${un} de ${mov.materialNome} registrada`);
        this.sheetLoading = false;
        this.closeSheet();
        this.loadData();
      },
      error: (err) => {
        this.sheetLoading = false;
        this.notify.error(err.error?.mensagem || 'Erro ao registrar movimentação');
      }
    });
  }



  formatQty(n: number): string {
    return n % 1 === 0 ? n.toString() : n.toFixed(2);
  }

  getMovIcon(tipo: string): string {
    return tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO' ? '↗' : '↙';
  }

  getMovClass(tipo: string): string {
    return tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO' ? 'mov-in' : 'mov-out';
  }

  getMovLabel(tipo: string): string {
    const labels: Record<string, string> = {
      'ENTRADA': 'Entrada', 'SAIDA': 'Saída',
      'AJUSTE_POSITIVO': 'Ajuste +', 'AJUSTE_NEGATIVO': 'Ajuste −'
    };
    return labels[tipo] || tipo;
  }

  timeAgo(dateStr: string): string {
    const now = new Date();
    const d = new Date(dateStr);
    const diffMs = now.getTime() - d.getTime();
    const mins = Math.floor(diffMs / 60000);
    if (mins < 1) return 'agora';
    if (mins < 60) return `${mins}min atrás`;
    const hours = Math.floor(mins / 60);
    if (hours < 24) return `${hours}h atrás`;
    const days = Math.floor(hours / 24);
    if (days === 1) return 'ontem';
    return `${days} dias atrás`;
  }
}
