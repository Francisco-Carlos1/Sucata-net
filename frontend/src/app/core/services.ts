import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { BehaviorSubject, Observable, tap, catchError, throwError, map } from 'rxjs';
import { Router } from '@angular/router';
import {
  LoginRequest, LoginResponse, Usuario, Material, MaterialRequest,
  MovimentacaoRequest, Movimentacao, DashboardData, Page, TipoMovimentacao,
  UserResponse, CreateUserRequest, RelatorioFiltro, RelatorioMovimentacoes, PosicaoEstoque,
  Compra, CompraRequest, CompraFiltro, ComprasPendentes, VendedorSugestao, StatusPagamento,
  PendenciaVendedor, UltimoPreco, CorrecaoItem, LinkAcesso,
  Coleta, ColetaRequest, StatusColeta
} from './models';

import { environment } from '../../environments/environment';

const API = environment.apiUrl;

@Injectable({ providedIn: 'root' })
export class AuthService {
  private userSubject = new BehaviorSubject<Usuario | null>(null);
  user$ = this.userSubject.asObservable();

  constructor(private http: HttpClient, private router: Router) {
    const stored = localStorage.getItem('usuario');
    if (stored) this.userSubject.next(JSON.parse(stored));
  }

  get token(): string | null { return localStorage.getItem('accessToken'); }
  get refreshToken(): string | null { return localStorage.getItem('refreshToken'); }
  get isLoggedIn(): boolean { return !!this.token; }
  get user(): Usuario | null { return this.userSubject.value; }
  get isAdmin(): boolean { return this.user?.role === 'ADMIN'; }

  login(req: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${API}/auth/login`, req).pipe(
      tap(res => {
        localStorage.setItem('accessToken', res.accessToken);
        localStorage.setItem('refreshToken', res.refreshToken);
        localStorage.setItem('usuario', JSON.stringify(res.usuario));
        this.userSubject.next(res.usuario);
      })
    );
  }

  /** Troca a própria senha; este aparelho recebe tokens novos e continua conectado. */
  alterarSenha(senhaAtual: string, novaSenha: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${API}/auth/alterar-senha`, { senhaAtual, novaSenha }).pipe(
      tap(res => {
        localStorage.setItem('accessToken', res.accessToken);
        localStorage.setItem('refreshToken', res.refreshToken);
        localStorage.setItem('usuario', JSON.stringify(res.usuario));
        this.userSubject.next(res.usuario);
      })
    );
  }

  refresh(): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${API}/auth/refresh`, {
      refreshToken: this.refreshToken
    }).pipe(
      tap(res => {
        localStorage.setItem('accessToken', res.accessToken);
        this.userSubject.next(res.usuario);
      })
    );
  }

  logout(): void {
    localStorage.removeItem('accessToken');
    localStorage.removeItem('refreshToken');
    localStorage.removeItem('usuario');
    this.userSubject.next(null);
    this.router.navigate(['/login']);
  }

  forgotPassword(email: string): Observable<{ mensagem: string }> {
    return this.http.post<{ mensagem: string }>(`${API}/auth/forgot-password`, { email });
  }

  resetPassword(token: string, novaSenha: string): Observable<{ mensagem: string }> {
    return this.http.post<{ mensagem: string }>(`${API}/auth/reset-password`, { token, novaSenha });
  }
}

@Injectable({ providedIn: 'root' })
export class MaterialService {
  constructor(private http: HttpClient) {}

  listar(busca?: string): Observable<Material[]> {
    let params = new HttpParams();
    if (busca) params = params.set('busca', busca);
    return this.http.get<Material[]>(`${API}/materiais`, { params });
  }

  buscar(id: number): Observable<Material> {
    return this.http.get<Material>(`${API}/materiais/${id}`);
  }

  criar(req: MaterialRequest): Observable<Material> {
    return this.http.post<Material>(`${API}/materiais`, req);
  }

  atualizar(id: number, req: MaterialRequest): Observable<Material> {
    return this.http.put<Material>(`${API}/materiais/${id}`, req);
  }

  desativar(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/materiais/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class MovimentacaoService {
  constructor(private http: HttpClient) {}

  registrar(req: MovimentacaoRequest): Observable<Movimentacao> {
    return this.http.post<Movimentacao>(`${API}/movimentacoes`, req);
  }

  listar(filtros: {
    materialId?: number;
    tipo?: TipoMovimentacao;
    dataInicio?: string;
    dataFim?: string;
    page?: number;
    size?: number;
  } = {}): Observable<Page<Movimentacao>> {
    let params = new HttpParams();
    if (filtros.materialId) params = params.set('materialId', filtros.materialId);
    if (filtros.tipo) params = params.set('tipo', filtros.tipo);
    if (filtros.dataInicio) params = params.set('dataInicio', filtros.dataInicio);
    if (filtros.dataFim) params = params.set('dataFim', filtros.dataFim);
    params = params.set('page', filtros.page ?? 0);
    params = params.set('size', filtros.size ?? 20);
    return this.http.get<Page<Movimentacao>>(`${API}/movimentacoes`, { params });
  }
}

@Injectable({ providedIn: 'root' })
export class CompraService {
  constructor(private http: HttpClient) {}

  registrar(req: CompraRequest): Observable<Compra> {
    return this.http.post<Compra>(`${API}/compras`, req);
  }

  listar(f: CompraFiltro = {}): Observable<Compra[]> {
    let p = new HttpParams();
    if (f.busca?.trim()) p = p.set('busca', f.busca.trim());
    if (f.inicio) p = p.set('inicio', f.inicio);
    if (f.fim) p = p.set('fim', f.fim);
    if (f.materialId) p = p.set('materialId', f.materialId);
    if (f.formaPagamento) p = p.set('formaPagamento', f.formaPagamento);
    if (f.statusPagamento) p = p.set('statusPagamento', f.statusPagamento);
    if (f.canceladas) p = p.set('canceladas', true);
    return this.http.get<Compra[]>(`${API}/compras`, { params: p });
  }

  buscar(id: number): Observable<Compra> {
    return this.http.get<Compra>(`${API}/compras/${id}`);
  }

  pendentes(): Observable<ComprasPendentes> {
    return this.http.get<ComprasPendentes>(`${API}/compras/pendentes`);
  }

  pendentesPorVendedor(): Observable<PendenciaVendedor[]> {
    return this.http.get<PendenciaVendedor[]>(`${API}/compras/pendentes/vendedores`);
  }

  pagarVarias(compraIds: number[]): Observable<Compra[]> {
    return this.http.post<Compra[]>(`${API}/compras/pagar`, { compraIds });
  }

  ultimosPrecos(vendedor?: string): Observable<UltimoPreco[]> {
    let p = new HttpParams();
    if (vendedor?.trim()) p = p.set('vendedor', vendedor.trim());
    return this.http.get<UltimoPreco[]>(`${API}/compras/ultimos-precos`, { params: p });
  }

  vendedores(): Observable<VendedorSugestao[]> {
    return this.http.get<VendedorSugestao[]>(`${API}/compras/vendedores`);
  }

  alterarPagamento(id: number, statusPagamento: StatusPagamento): Observable<Compra> {
    return this.http.patch<Compra>(`${API}/compras/${id}/pagamento`, { statusPagamento });
  }

  corrigirItem(id: number, movimentacaoId: number, correcao: CorrecaoItem): Observable<Compra> {
    return this.http.put<Compra>(`${API}/compras/${id}/itens/${movimentacaoId}`, correcao);
  }

  cancelar(id: number, motivo?: string): Observable<Compra> {
    return this.http.post<Compra>(`${API}/compras/${id}/cancelar`, { motivo: motivo || null });
  }
}

@Injectable({ providedIn: 'root' })
export class DashboardService {
  constructor(private http: HttpClient) {}

  obter(): Observable<DashboardData> {
    return this.http.get<DashboardData>(`${API}/dashboard`);
  }
}

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private toasts: { message: string; type: string; id: number }[] = [];
  private nextId = 0;

  get activeToasts() { return this.toasts; }

  success(message: string): void { this.show(message, 'success'); }
  error(message: string): void { this.show(message, 'error'); }

  private show(message: string, type: string): void {
    const id = this.nextId++;
    this.toasts.push({ message, type, id });
    setTimeout(() => this.dismiss(id), 3500);
  }

  dismiss(id: number): void {
    this.toasts = this.toasts.filter(t => t.id !== id);
  }
}

@Injectable({ providedIn: 'root' })
export class UserService {
  constructor(private http: HttpClient) {}

  listar(): Observable<UserResponse[]> {
    return this.http.get<UserResponse[]>(`${API}/usuarios`);
  }

  criar(req: CreateUserRequest): Observable<LinkAcesso> {
    return this.http.post<LinkAcesso>(`${API}/usuarios`, req);
  }

  toggleAtivo(id: number): Observable<UserResponse> {
    return this.http.patch<UserResponse>(`${API}/usuarios/${id}/toggle-ativo`, {});
  }

  linkAcesso(id: number): Observable<LinkAcesso> {
    return this.http.post<LinkAcesso>(`${API}/usuarios/${id}/link-acesso`, {});
  }
}

@Injectable({ providedIn: 'root' })
export class ReportService {
  constructor(private http: HttpClient) {}

  movimentacoes(filtro: RelatorioFiltro): Observable<RelatorioMovimentacoes> {
    return this.http.get<RelatorioMovimentacoes>(`${API}/relatorios/movimentacoes`, { params: this.params(filtro) });
  }

  estoque(): Observable<PosicaoEstoque> {
    return this.http.get<PosicaoEstoque>(`${API}/relatorios/estoque`);
  }

  /** Baixa o Excel com os mesmos filtros do relatório na tela. */
  baixarExcelMovimentacoes(filtro: RelatorioFiltro): Observable<void> {
    return this.baixar(`${API}/relatorios/movimentacoes/excel`, this.params(filtro), 'relatorio.xlsx');
  }

  baixarExcelEstoque(): Observable<void> {
    return this.baixar(`${API}/relatorios/estoque/excel`, new HttpParams(), 'estoque.xlsx');
  }

  private params(f: RelatorioFiltro): HttpParams {
    let p = new HttpParams().set('tipo', f.tipo).set('inicio', f.inicio).set('fim', f.fim);
    if (f.materialId) p = p.set('materialId', f.materialId);
    return p;
  }

  private baixar(url: string, params: HttpParams, nomePadrao: string): Observable<void> {
    return this.http.get(url, { params, responseType: 'blob', observe: 'response' }).pipe(
      map(res => {
        const disposition = res.headers.get('Content-Disposition') || '';
        const nome = /filename="?([^";]+)"?/.exec(disposition)?.[1] || nomePadrao;
        const link = document.createElement('a');
        link.href = URL.createObjectURL(res.body as Blob);
        link.download = nome;
        link.click();
        setTimeout(() => URL.revokeObjectURL(link.href), 1000);
      })
    );
  }
}

@Injectable({ providedIn: 'root' })
export class ColetaService {
  constructor(private http: HttpClient) {}

  cadastrar(req: ColetaRequest): Observable<Coleta> {
    return this.http.post<Coleta>(`${API}/coletas`, req);
  }

  atualizar(id: number, req: ColetaRequest): Observable<Coleta> {
    return this.http.put<Coleta>(`${API}/coletas/${id}`, req);
  }

  listar(busca?: string, status?: StatusColeta | null): Observable<Coleta[]> {
    let p = new HttpParams();
    if (busca?.trim()) p = p.set('busca', busca.trim());
    if (status) p = p.set('status', status);
    return this.http.get<Coleta[]>(`${API}/coletas`, { params: p });
  }

  buscar(id: number): Observable<Coleta> {
    return this.http.get<Coleta>(`${API}/coletas/${id}`);
  }

  alterarStatus(id: number, status: StatusColeta): Observable<Coleta> {
    return this.http.patch<Coleta>(`${API}/coletas/${id}/status`, { status });
  }

  excluir(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/coletas/${id}`);
  }
}
